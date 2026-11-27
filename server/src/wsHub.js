import crypto from 'node:crypto';
import { ADMIN_USER_ID } from './db.js';

const WS_GUID = '258EAFA5-E914-47DA-95CA-C5AB0DC85B11';

function encodeFrame(opcode, payloadBuffer) {
  const payload = Buffer.isBuffer(payloadBuffer) ? payloadBuffer : Buffer.from(payloadBuffer || '');
  const len = payload.length;
  let header;

  if (len < 126) {
    header = Buffer.alloc(2);
    header[0] = 0x80 | opcode;
    header[1] = len;
  } else if (len < 65536) {
    header = Buffer.alloc(4);
    header[0] = 0x80 | opcode;
    header[1] = 126;
    header.writeUInt16BE(len, 2);
  } else {
    header = Buffer.alloc(10);
    header[0] = 0x80 | opcode;
    header[1] = 127;
    header.writeBigUInt64BE(BigInt(len), 2);
  }

  return Buffer.concat([header, payload]);
}

function tryDecodeFrame(buffer) {
  if (buffer.length < 2) return null;

  const firstByte = buffer[0];
  const secondByte = buffer[1];
  const opcode = firstByte & 0x0f;
  const masked = (secondByte & 0x80) !== 0;
  let payloadLen = secondByte & 0x7f;
  let offset = 2;

  if (payloadLen === 126) {
    if (buffer.length < offset + 2) return null;
    payloadLen = buffer.readUInt16BE(offset);
    offset += 2;
  } else if (payloadLen === 127) {
    if (buffer.length < offset + 8) return null;
    const bigLen = buffer.readBigUInt64BE(offset);
    if (bigLen > BigInt(16 * 1024 * 1024)) {
      throw new Error('Frame too large');
    }
    payloadLen = Number(bigLen);
    offset += 8;
  }

  const maskLen = masked ? 4 : 0;
  if (buffer.length < offset + maskLen + payloadLen) return null;

  let maskKey = null;
  if (masked) {
    maskKey = buffer.subarray(offset, offset + 4);
    offset += 4;
  }

  const rawPayload = Buffer.from(buffer.subarray(offset, offset + payloadLen));
  if (masked && maskKey) {
    for (let i = 0; i < rawPayload.length; i++) {
      rawPayload[i] ^= maskKey[i % 4];
    }
  }

  return {
    opcode,
    payload: rawPayload,
    bytesConsumed: offset + payloadLen
  };
}

export class WsHub {
  constructor({ adminToken, resolveUser = null, heartbeatIntervalMs = 25000 }) {
    this.adminToken = adminToken;
    this.resolveUser = resolveUser;
    this.clients = new Set();
    this.heartbeatTimer = setInterval(() => this.heartbeat(), heartbeatIntervalMs);
    if (typeof this.heartbeatTimer.unref === 'function') {
      this.heartbeatTimer.unref();
    }
  }

  authenticateToken(token) {
    if (!token) return null;
    if (typeof this.resolveUser === 'function') {
      const user = this.resolveUser(token);
      if (user) return user;
    }
    if (this.adminToken && token === this.adminToken) {
      return { id: ADMIN_USER_ID, username: 'admin', role: 'admin' };
    }
    return null;
  }

  handleUpgrade(req, socket, head) {
    const url = new URL(req.url || '/', `http://${req.headers.host || 'localhost'}`);
    if (url.pathname !== '/ws') {
      socket.write('HTTP/1.1 404 Not Found\r\nConnection: close\r\n\r\n');
      socket.destroy();
      return;
    }

    const authHeader = req.headers.authorization || '';
    const bearer = authHeader.startsWith('Bearer ') ? authHeader.slice(7).trim() : '';
    const token = url.searchParams.get('token') || bearer || req.headers['x-api-token'] || '';

    const user = this.authenticateToken(token);
    if (!user) {
      socket.write('HTTP/1.1 401 Unauthorized\r\nConnection: close\r\n\r\n');
      socket.destroy();
      return;
    }

    const wsKey = req.headers['sec-websocket-key'];
    if (!wsKey) {
      socket.write('HTTP/1.1 400 Bad Request\r\nConnection: close\r\n\r\n');
      socket.destroy();
      return;
    }

    const acceptKey = crypto
      .createHash('sha1')
      .update(wsKey + WS_GUID)
      .digest('base64');

    const responseHeaders = [
      'HTTP/1.1 101 Switching Protocols',
      'Upgrade: websocket',
      'Connection: Upgrade',
      `Sec-WebSocket-Accept: ${acceptKey}`,
      '\r\n'
    ].join('\r\n');

    socket.write(responseHeaders);
    socket.setNoDelay(true);

    const client = {
      id: crypto.randomBytes(6).toString('hex'),
      userId: user.id,
      username: user.username || 'user',
      device: url.searchParams.get('device') || 'unknown',
      socket,
      alive: true,
      connectedAt: Date.now(),
      buffer: head && head.length > 0 ? Buffer.from(head) : Buffer.alloc(0)
    };

    this.clients.add(client);

    const cleanup = () => {
      this.clients.delete(client);
    };

    socket.on('data', (chunk) => {
      client.alive = true;
      client.buffer = Buffer.concat([client.buffer, chunk]);
      try {
        while (true) {
          const frame = tryDecodeFrame(client.buffer);
          if (!frame) break;
          client.buffer = client.buffer.subarray(frame.bytesConsumed);

          if (frame.opcode === 0x8) {
            try {
              socket.write(encodeFrame(0x8, Buffer.alloc(0)));
            } catch {}
            socket.end();
            cleanup();
            return;
          } else if (frame.opcode === 0x9) {
            try {
              socket.write(encodeFrame(0xA, frame.payload));
            } catch {}
          } else if (frame.opcode === 0xA) {
            client.alive = true;
          } else if (frame.opcode === 0x1) {
            const text = frame.payload.toString('utf8').trim();
            if (text === 'ping' || text === '{"type":"ping"}') {
              this.sendToClient(client, { type: 'pong', ts: Date.now() });
            }
          }
        }
      } catch {
        socket.destroy();
        cleanup();
      }
    });

    socket.on('close', cleanup);
    socket.on('error', cleanup);

    this.sendToClient(client, {
      type: 'connected',
      client_id: client.id,
      user_id: client.userId,
      username: client.username,
      ts: Date.now()
    });
  }

  sendToClient(client, payloadObj) {
    if (!client.socket || client.socket.destroyed) return;
    try {
      const data = JSON.stringify(payloadObj);
      client.socket.write(encodeFrame(0x1, Buffer.from(data, 'utf8')));
    } catch {
      this.clients.delete(client);
      try { client.socket.destroy(); } catch {}
    }
  }

  sendToUser(userId, payloadObj) {
    const data = JSON.stringify(payloadObj);
    const frame = encodeFrame(0x1, Buffer.from(data, 'utf8'));
    let delivered = 0;
    for (const client of Array.from(this.clients)) {
      if (client.socket.destroyed) {
        this.clients.delete(client);
        continue;
      }
      if (client.userId !== userId) continue;
      try {
        client.socket.write(frame);
        delivered++;
      } catch {
        this.clients.delete(client);
        try { client.socket.destroy(); } catch {}
      }
    }
    return delivered;
  }

  broadcast(payloadObj) {
    const data = JSON.stringify(payloadObj);
    const frame = encodeFrame(0x1, Buffer.from(data, 'utf8'));
    for (const client of Array.from(this.clients)) {
      if (client.socket.destroyed) {
        this.clients.delete(client);
        continue;
      }
      try {
        client.socket.write(frame);
      } catch {
        this.clients.delete(client);
        try { client.socket.destroy(); } catch {}
      }
    }
  }

  heartbeat() {
    const pingFrame = encodeFrame(0x9, Buffer.from('hb'));
    for (const client of Array.from(this.clients)) {
      if (!client.alive || client.socket.destroyed) {
        this.clients.delete(client);
        try { client.socket.destroy(); } catch {}
        continue;
      }
      client.alive = false;
      try {
        client.socket.write(pingFrame);
      } catch {
        this.clients.delete(client);
        try { client.socket.destroy(); } catch {}
      }
    }
  }

  getClientCount(userId = null) {
    if (!userId) return this.clients.size;
    let count = 0;
    for (const c of this.clients) {
      if (c.userId === userId) count++;
    }
    return count;
  }

  listClients(userId = null) {
    const out = [];
    for (const c of this.clients) {
      if (userId && c.userId !== userId) continue;
      out.push({
        id: c.id,
        user_id: c.userId,
        username: c.username,
        device: c.device,
        connected_at: c.connectedAt
      });
    }
    return out;
  }

  closeAll() {
    clearInterval(this.heartbeatTimer);
    for (const client of Array.from(this.clients)) {
      try {
        client.socket.write(encodeFrame(0x8, Buffer.alloc(0)));
        client.socket.destroy();
      } catch {}
    }
    this.clients.clear();
  }
}
