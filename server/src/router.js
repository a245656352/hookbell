import crypto from 'node:crypto';
import { applyWebhookTemplate } from './templateEngine.js';
import { renderWebUiHtml } from './webUi.js';

function sendJson(res, status, data) {
  const body = JSON.stringify(data);
  res.writeHead(status, {
    'Content-Type': 'application/json; charset=utf-8',
    'Content-Length': Buffer.byteLength(body),
    'Access-Control-Allow-Origin': '*',
    'Access-Control-Allow-Headers': 'Content-Type, Authorization, X-API-Token, X-HookBell-Token, X-HookBell-Priority',
    'Access-Control-Allow-Methods': 'GET, POST, PUT, PATCH, DELETE, OPTIONS'
  });
  res.end(body);
}

function readBody(req, maxBytes) {
  return new Promise((resolve, reject) => {
    const chunks = [];
    let total = 0;
    req.on('data', (chunk) => {
      total += chunk.length;
      if (total > maxBytes) {
        reject(new Error('PAYLOAD_TOO_LARGE'));
        req.destroy();
        return;
      }
      chunks.push(chunk);
    });
    req.on('end', () => resolve(Buffer.concat(chunks).toString('utf8')));
    req.on('error', reject);
  });
}

function safeEqual(a, b) {
  const bufA = Buffer.from(String(a || ''), 'utf8');
  const bufB = Buffer.from(String(b || ''), 'utf8');
  if (bufA.length !== bufB.length) return false;
  return crypto.timingSafeEqual(bufA, bufB);
}

function verifyChannelSecret(channel, req, url, rawBody) {
  if (!channel.secret) return true;

  const directToken =
    req.headers['x-hookbell-token'] ||
    req.headers['x-webhook-secret'] ||
    url.searchParams.get('secret') ||
    url.searchParams.get('token') ||
    '';

  if (directToken && safeEqual(directToken, channel.secret)) {
    return true;
  }

  const sigHeader = req.headers['x-hookbell-signature-256'] || req.headers['x-hub-signature-256'] || '';
  if (sigHeader) {
    const expected = 'sha256=' + crypto.createHmac('sha256', channel.secret).update(rawBody).digest('hex');
    if (safeEqual(sigHeader, expected)) return true;
  }

  return false;
}

function getBaseUrl(req, config) {
  if (config.publicBaseUrl) return config.publicBaseUrl;
  const proto = req.headers['x-forwarded-proto'] || 'http';
  const host = req.headers['x-forwarded-host'] || req.headers.host || `localhost:${config.port}`;
  return `${proto}://${host}`;
}

function isAuthorized(req, url, config) {
  const auth = req.headers.authorization || '';
  const bearer = auth.startsWith('Bearer ') ? auth.slice(7).trim() : '';
  const token = bearer || req.headers['x-api-token'] || url.searchParams.get('token') || '';
  return Boolean(token) && safeEqual(token, config.adminToken);
}

function extractClientIp(req) {
  const xff = req.headers['x-forwarded-for'];
  if (xff) return String(xff).split(',')[0].trim();
  return req.socket?.remoteAddress || '';
}

function redactSensitiveHeaders(headers) {
  const out = {};
  for (const [k, v] of Object.entries(headers || {})) {
    const lower = k.toLowerCase();
    if (lower === 'authorization' || lower === 'x-hookbell-token' || lower === 'x-webhook-secret' || lower === 'cookie') {
      out[k] = '[REDACTED]';
    } else {
      out[k] = v;
    }
  }
  return out;
}

export function createRequestHandler({ config, db, wsHub }) {
  return async function handleRequest(req, res) {
    const url = new URL(req.url || '/', `http://${req.headers.host || 'localhost'}`);
    const pathname = url.pathname.replace(/\/+$/, '') || '/';
    const method = (req.method || 'GET').toUpperCase();

    if (method === 'OPTIONS') {
      res.writeHead(204, {
        'Access-Control-Allow-Origin': '*',
        'Access-Control-Allow-Headers': 'Content-Type, Authorization, X-API-Token, X-HookBell-Token, X-HookBell-Priority',
        'Access-Control-Allow-Methods': 'GET, POST, PUT, PATCH, DELETE, OPTIONS'
      });
      res.end();
      return;
    }

    // 1. Health check
    if (method === 'GET' && pathname === '/health') {
      return sendJson(res, 200, {
        ok: true,
        service: 'hookbell-server',
        ws_clients: wsHub.getClientCount(),
        ts: Date.now()
      });
    }

    // 2. Built-in Web Dashboard UI
    if (method === 'GET' && pathname === '/') {
      const html = renderWebUiHtml();
      res.writeHead(200, {
        'Content-Type': 'text/html; charset=utf-8',
        'Content-Length': Buffer.byteLength(html)
      });
      res.end(html);
      return;
    }

    // 3. Public Webhook Ingestion Endpoint: /hook/:channelKey
    const hookMatch = pathname.match(/^\/hook\/([A-Za-z0-9_-]+)$/);
    if (hookMatch) {
      const channelKey = hookMatch[1];
      const channel = db.getChannelByKey(channelKey);
      if (!channel) {
        return sendJson(res, 404, { ok: false, error: 'Channel not found' });
      }
      if (!channel.enabled) {
        return sendJson(res, 403, { ok: false, error: 'Channel is disabled' });
      }

      let rawBody = '';
      try {
        rawBody = await readBody(req, config.maxBodyBytes);
      } catch (err) {
        if (err.message === 'PAYLOAD_TOO_LARGE') {
          return sendJson(res, 413, { ok: false, error: 'Payload too large' });
        }
        return sendJson(res, 400, { ok: false, error: 'Failed to read request body' });
      }

      if (!verifyChannelSecret(channel, req, url, rawBody)) {
        return sendJson(res, 401, { ok: false, error: 'Invalid channel secret or signature' });
      }

      const queryObj = {};
      for (const [k, v] of url.searchParams.entries()) {
        if (k !== 'secret' && k !== 'token') {
          queryObj[k] = v;
        }
      }

      const template = channel.template_id ? db.getTemplate(channel.template_id) : null;
      const parsed = applyWebhookTemplate({
        channel,
        template,
        headers: req.headers,
        query: queryObj,
        rawBody
      });

      const saved = db.createMessage({
        channel_id: channel.id,
        channel_name: channel.name,
        method,
        source_ip: extractClientIp(req),
        headers: redactSensitiveHeaders(req.headers),
        query: queryObj,
        raw_body: rawBody,
        ...parsed
      });

      wsHub.broadcast({
        type: 'webhook',
        data: saved
      });

      return sendJson(res, 200, {
        ok: true,
        id: saved.id,
        channel: channel.name,
        parsed_title: saved.parsed_title,
        priority: saved.priority,
        delivered_clients: wsHub.getClientCount()
      });
    }

    // 4. Protected Management & Mobile App API (/api/*)
    if (pathname.startsWith('/api')) {
      if (!isAuthorized(req, url, config)) {
        return sendJson(res, 401, { ok: false, error: 'Unauthorized: invalid or missing API token' });
      }

      let bodyJson = {};
      if (['POST', 'PUT', 'PATCH'].includes(method)) {
        try {
          const raw = await readBody(req, config.maxBodyBytes);
          if (raw.trim()) {
            bodyJson = JSON.parse(raw);
          }
        } catch {
          return sendJson(res, 400, { ok: false, error: 'Invalid JSON request body' });
        }
      }

      const baseUrl = getBaseUrl(req, config);

      // GET /api/info
      if (method === 'GET' && pathname === '/api/info') {
        const { unread_count } = db.listMessages({ limit: 1 });
        return sendJson(res, 200, {
          ok: true,
          base_url: baseUrl,
          ws_clients: wsHub.getClientCount(),
          connected_devices: wsHub.listClients(),
          unread_count,
          server_time: Date.now()
        });
      }

      // ---- Channels ----
      if (method === 'GET' && pathname === '/api/channels') {
        const channels = db.listChannels().map((ch) => ({
          ...ch,
          webhook_url: `${baseUrl}/hook/${ch.channel_key}`
        }));
        return sendJson(res, 200, { ok: true, items: channels });
      }

      if (method === 'POST' && pathname === '/api/channels') {
        if (!bodyJson.name || !String(bodyJson.name).trim()) {
          return sendJson(res, 400, { ok: false, error: 'Channel name is required' });
        }
        const ch = db.createChannel(bodyJson);
        return sendJson(res, 201, {
          ok: true,
          data: { ...ch, webhook_url: `${baseUrl}/hook/${ch.channel_key}` }
        });
      }

      const channelRotateMatch = pathname.match(/^\/api\/channels\/([^/]+)\/rotate$/);
      if (method === 'POST' && channelRotateMatch) {
        const updated = db.rotateChannelKey(channelRotateMatch[1]);
        if (!updated) return sendJson(res, 404, { ok: false, error: 'Channel not found' });
        return sendJson(res, 200, {
          ok: true,
          data: { ...updated, webhook_url: `${baseUrl}/hook/${updated.channel_key}` }
        });
      }

      const channelTestMatch = pathname.match(/^\/api\/channels\/([^/]+)\/test$/);
      if (method === 'POST' && channelTestMatch) {
        const channel = db.getChannel(channelTestMatch[1]);
        if (!channel) return sendJson(res, 404, { ok: false, error: 'Channel not found' });

        const samplePayload = bodyJson.payload || {
          title: bodyJson.title || `测试推送 - ${channel.name}`,
          body: bodyJson.body || '这是一条来自 HookBell 的测试 Webhook，您的登录验证码为 849201，5分钟内有效。',
          priority: bodyJson.priority || channel.default_priority || 'high',
          url: bodyJson.url || baseUrl
        };
        const rawBody = typeof samplePayload === 'string' ? samplePayload : JSON.stringify(samplePayload, null, 2);
        const template = channel.template_id ? db.getTemplate(channel.template_id) : null;
        const parsed = applyWebhookTemplate({
          channel,
          template,
          headers: { 'content-type': 'application/json', 'x-hookbell-test': 'true' },
          query: {},
          rawBody
        });

        const saved = db.createMessage({
          channel_id: channel.id,
          channel_name: channel.name,
          method: 'POST',
          source_ip: extractClientIp(req),
          headers: { 'content-type': 'application/json', 'x-hookbell-test': 'true' },
          query: {},
          raw_body: rawBody,
          ...parsed
        });

        wsHub.broadcast({ type: 'webhook', data: saved });
        return sendJson(res, 200, { ok: true, data: saved });
      }

      const channelIdMatch = pathname.match(/^\/api\/channels\/([^/]+)$/);
      if (channelIdMatch) {
        const id = channelIdMatch[1];
        if (method === 'PATCH' || method === 'PUT') {
          const updated = db.updateChannel(id, bodyJson);
          if (!updated) return sendJson(res, 404, { ok: false, error: 'Channel not found' });
          return sendJson(res, 200, {
            ok: true,
            data: { ...updated, webhook_url: `${baseUrl}/hook/${updated.channel_key}` }
          });
        }
        if (method === 'DELETE') {
          const deleted = db.deleteChannel(id);
          if (!deleted) return sendJson(res, 404, { ok: false, error: 'Channel not found' });
          return sendJson(res, 200, { ok: true });
        }
      }

      // ---- Messages ----
      if (method === 'GET' && pathname === '/api/messages') {
        const result = db.listMessages({
          channelId: url.searchParams.get('channelId') || undefined,
          search: url.searchParams.get('search') || undefined,
          priority: url.searchParams.get('priority') || undefined,
          sinceId: url.searchParams.get('sinceId') || undefined,
          limit: url.searchParams.get('limit') || 50,
          offset: url.searchParams.get('offset') || 0
        });
        return sendJson(res, 200, { ok: true, ...result });
      }

      if (method === 'POST' && pathname === '/api/messages/read-all') {
        db.markAllRead(bodyJson.channel_id || null);
        return sendJson(res, 200, { ok: true });
      }

      if (method === 'DELETE' && pathname === '/api/messages') {
        db.clearMessages(url.searchParams.get('channelId') || null);
        return sendJson(res, 200, { ok: true });
      }

      const msgReadMatch = pathname.match(/^\/api\/messages\/(\d+)\/read$/);
      if (method === 'POST' && msgReadMatch) {
        const ok = db.markMessageRead(Number(msgReadMatch[1]), bodyJson.is_read !== false);
        if (!ok) return sendJson(res, 404, { ok: false, error: 'Message not found' });
        return sendJson(res, 200, { ok: true });
      }

      const msgIdMatch = pathname.match(/^\/api\/messages\/(\d+)$/);
      if (msgIdMatch) {
        const id = Number(msgIdMatch[1]);
        if (method === 'GET') {
          const msg = db.getMessage(id);
          if (!msg) return sendJson(res, 404, { ok: false, error: 'Message not found' });
          return sendJson(res, 200, { ok: true, data: msg });
        }
        if (method === 'DELETE') {
          const ok = db.deleteMessage(id);
          if (!ok) return sendJson(res, 404, { ok: false, error: 'Message not found' });
          return sendJson(res, 200, { ok: true });
        }
      }

      // ---- Templates ----
      if (method === 'GET' && pathname === '/api/templates') {
        return sendJson(res, 200, { ok: true, items: db.listTemplates() });
      }

      if (method === 'POST' && pathname === '/api/templates/preview') {
        const sampleBody =
          typeof bodyJson.raw_body === 'string'
            ? bodyJson.raw_body
            : JSON.stringify(bodyJson.payload || {}, null, 2);
        const result = applyWebhookTemplate({
          channel: { id: 'preview', name: bodyJson.channel_name || '预览通道', default_priority: 'normal' },
          template: bodyJson.template,
          headers: bodyJson.headers || { 'content-type': 'application/json' },
          query: bodyJson.query || {},
          rawBody: sampleBody
        });
        return sendJson(res, 200, { ok: true, data: result });
      }

      if (method === 'POST' && pathname === '/api/templates') {
        if (!bodyJson.name || !String(bodyJson.name).trim()) {
          return sendJson(res, 400, { ok: false, error: 'Template name is required' });
        }
        const tpl = db.createTemplate(bodyJson);
        return sendJson(res, 201, { ok: true, data: tpl });
      }

      const tplIdMatch = pathname.match(/^\/api\/templates\/([^/]+)$/);
      if (tplIdMatch) {
        const id = tplIdMatch[1];
        if (method === 'PATCH' || method === 'PUT') {
          const updated = db.updateTemplate(id, bodyJson);
          if (!updated) return sendJson(res, 404, { ok: false, error: 'Template not found' });
          return sendJson(res, 200, { ok: true, data: updated });
        }
        if (method === 'DELETE') {
          const deleted = db.deleteTemplate(id);
          if (!deleted) {
            return sendJson(res, 400, { ok: false, error: 'Template not found or built-in template cannot be deleted' });
          }
          return sendJson(res, 200, { ok: true });
        }
      }

      return sendJson(res, 404, { ok: false, error: 'API endpoint not found' });
    }

    return sendJson(res, 404, { ok: false, error: 'Not found' });
  };
}
