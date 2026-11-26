import test from 'node:test';
import assert from 'node:assert/strict';
import crypto from 'node:crypto';
import fs from 'node:fs';
import net from 'node:net';
import os from 'node:os';
import path from 'node:path';
import { createHookBellServer } from '../src/index.js';

function openTestWsClient(port, token) {
  return new Promise((resolve, reject) => {
    const socket = net.createConnection({ host: '127.0.0.1', port }, () => {
      const key = crypto.randomBytes(16).toString('base64');
      const req = [
        `GET /ws?token=${encodeURIComponent(token)}&device=TestAndroid HTTP/1.1`,
        `Host: 127.0.0.1:${port}`,
        'Upgrade: websocket',
        'Connection: Upgrade',
        `Sec-WebSocket-Key: ${key}`,
        'Sec-WebSocket-Version: 13',
        '\r\n'
      ].join('\r\n');
      socket.write(req);
    });

    let handshakeDone = false;
    let buf = Buffer.alloc(0);
    const messages = [];
    const waiters = [];

    function parseFrames() {
      while (buf.length >= 2) {
        const opcode = buf[0] & 0x0f;
        let len = buf[1] & 0x7f;
        let offset = 2;
        if (len === 126) {
          if (buf.length < 4) return;
          len = buf.readUInt16BE(2);
          offset = 4;
        } else if (len === 127) {
          if (buf.length < 10) return;
          len = Number(buf.readBigUInt64BE(2));
          offset = 10;
        }
        if (buf.length < offset + len) return;
        const payload = buf.subarray(offset, offset + len);
        buf = buf.subarray(offset + len);
        if (opcode === 0x1) {
          const parsed = JSON.parse(payload.toString('utf8'));
          if (waiters.length > 0) {
            waiters.shift()(parsed);
          } else {
            messages.push(parsed);
          }
        }
      }
    }

    socket.on('data', (chunk) => {
      buf = Buffer.concat([buf, chunk]);
      if (!handshakeDone) {
        const idx = buf.indexOf('\r\n\r\n');
        if (idx === -1) return;
        const headerStr = buf.subarray(0, idx).toString('utf8');
        if (!headerStr.includes('101 Switching Protocols')) {
          reject(new Error('Handshake failed: ' + headerStr));
          return;
        }
        handshakeDone = true;
        buf = buf.subarray(idx + 4);
        parseFrames();
        resolve({
          nextMessage(timeoutMs = 3000) {
            if (messages.length > 0) return Promise.resolve(messages.shift());
            return new Promise((res, rej) => {
              const t = setTimeout(() => rej(new Error('WS message timeout')), timeoutMs);
              waiters.push((msg) => {
                clearTimeout(t);
                res(msg);
              });
            });
          },
          close() {
            socket.destroy();
          }
        });
      } else {
        parseFrames();
      }
    });

    socket.on('error', reject);
  });
}

test('HookBell end-to-end relay, templates, secret auth, history, and WebSocket push', async () => {
  const tmpDir = fs.mkdtempSync(path.join(os.tmpdir(), 'hookbell-test-'));
  const token = 'hb_test_secret_token_123';
  const instance = createHookBellServer({
    port: 0,
    host: '127.0.0.1',
    dataDir: tmpDir,
    adminToken: token
  });

  const addr = await instance.start();
  const baseUrl = `http://127.0.0.1:${addr.port}`;
  const authHeaders = {
    Authorization: `Bearer ${token}`,
    'Content-Type': 'application/json'
  };

  let wsClient;
  try {
    // 1. Health check
    const healthRes = await fetch(`${baseUrl}/health`);
    assert.equal(healthRes.status, 200);
    const health = await healthRes.json();
    assert.equal(health.ok, true);

    // 2. Unauthorized API request is rejected
    const unauthRes = await fetch(`${baseUrl}/api/channels`);
    assert.equal(unauthRes.status, 401);

    // 3. Connect WebSocket client (simulating Android phone background service)
    wsClient = await openTestWsClient(addr.port, token);
    const welcome = await wsClient.nextMessage();
    assert.equal(welcome.type, 'connected');

    // 4. Create an OTP channel with signing secret
    const createChRes = await fetch(`${baseUrl}/api/channels`, {
      method: 'POST',
      headers: authHeaders,
      body: JSON.stringify({
        name: '短信验证码通道',
        default_priority: 'high',
        template_id: 'tpl_otp_code',
        secret: 'my_hook_secret'
      })
    });
    assert.equal(createChRes.status, 201);
    const chData = (await createChRes.json()).data;
    assert.ok(chData.channel_key.startsWith('hk_'));

    // 5. Missing secret rejected with 401
    const badHook = await fetch(`${baseUrl}/hook/${chData.channel_key}`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ sender: '银行通知', content: '验证码 492817' })
    });
    assert.equal(badHook.status, 401);

    // 6. Valid webhook triggers OTP regex extraction + real-time WebSocket push
    const validHook = await fetch(`${baseUrl}/hook/${chData.channel_key}`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        'X-HookBell-Token': 'my_hook_secret'
      },
      body: JSON.stringify({
        sender: '云服务登录',
        content: '【HookBell】您正在登录控制台，验证码为 492817，请勿泄露。',
        url: 'https://console.example.com/login'
      })
    });
    assert.equal(validHook.status, 200);
    const hookResp = await validHook.json();
    assert.equal(hookResp.ok, true);
    assert.equal(hookResp.delivered_clients, 1);

    // Verify Android WS client received the pushed message immediately
    const pushed = await wsClient.nextMessage();
    assert.equal(pushed.type, 'webhook');
    assert.equal(pushed.data.parsed_title, '云服务登录');
    assert.equal(pushed.data.copy_text, '492817');
    assert.equal(pushed.data.action_url, 'https://console.example.com/login');
    assert.equal(pushed.data.priority, 'high');
    assert.equal(pushed.data.headers['x-hookbell-token'], '[REDACTED]');

    // 7. Create Alertmanager channel and test nested JSON template + priority escalation
    const alertChRes = await fetch(`${baseUrl}/api/channels`, {
      method: 'POST',
      headers: authHeaders,
      body: JSON.stringify({
        name: '生产告警',
        default_priority: 'normal',
        template_id: 'tpl_alertmanager'
      })
    });
    const alertCh = (await alertChRes.json()).data;

    const alertHookRes = await fetch(`${baseUrl}/hook/${alertCh.channel_key}`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        status: 'firing',
        externalURL: 'https://alert.example.com/alerts',
        alerts: [
          {
            labels: { alertname: 'HighCPU', severity: 'critical', instance: 'web-01' },
            annotations: { summary: 'CPU usage above 95% for 5m' }
          }
        ]
      })
    });
    assert.equal(alertHookRes.status, 200);
    const alertPushed = await wsClient.nextMessage();
    assert.equal(alertPushed.data.parsed_title, '[firing] HighCPU');
    assert.equal(alertPushed.data.parsed_body, 'CPU usage above 95% for 5m');
    assert.equal(alertPushed.data.priority, 'urgent');
    assert.equal(alertPushed.data.copy_text, 'web-01');
    assert.equal(alertPushed.data.action_url, 'https://alert.example.com/alerts');

    // 8. Verify offline catch-up via sinceId
    const catchupRes = await fetch(`${baseUrl}/api/messages?sinceId=${pushed.data.id}`, {
      headers: authHeaders
    });
    const catchup = await catchupRes.json();
    assert.equal(catchup.items.length, 1);
    assert.equal(catchup.items[0].id, alertPushed.data.id);

    // 9. Mark message read & verify unread_count
    await fetch(`${baseUrl}/api/messages/${pushed.data.id}/read`, {
      method: 'POST',
      headers: authHeaders,
      body: JSON.stringify({ is_read: true })
    });
    const listRes = await fetch(`${baseUrl}/api/messages`, { headers: authHeaders });
    const listData = await listRes.json();
    assert.equal(listData.unread_count, 1);
  } finally {
    if (wsClient) wsClient.close();
    await instance.stop();
    fs.rmSync(tmpDir, { recursive: true, force: true });
  }
});
