import http from 'node:http';
import { fileURLToPath } from 'node:url';
import { loadConfig } from './config.js';
import { ADMIN_USER_ID, HookBellDb } from './db.js';
import { WsHub } from './wsHub.js';
import { createRequestHandler } from './router.js';

export function createHookBellServer(overrides = {}) {
  const config = loadConfig(overrides);
  const db = new HookBellDb(config.dbPath, { adminToken: config.adminToken });
  const wsHub = new WsHub({
    adminToken: config.adminToken,
    resolveUser: (token) => db.getUserByToken(token)
  });
  const handler = createRequestHandler({ config, db, wsHub });

  const server = http.createServer((req, res) => {
    handler(req, res).catch((err) => {
      console.error('[HookBell] Request error:', err);
      if (!res.headersSent) {
        res.writeHead(500, { 'Content-Type': 'application/json; charset=utf-8' });
        res.end(JSON.stringify({ ok: false, error: 'Internal server error' }));
      }
    });
  });

  server.on('upgrade', (req, socket, head) => {
    wsHub.handleUpgrade(req, socket, head);
  });

  return {
    config,
    db,
    wsHub,
    server,
    start() {
      return new Promise((resolve) => {
        server.listen(config.port, config.host, () => {
          resolve(server.address());
        });
      });
    },
    stop() {
      wsHub.closeAll();
      return new Promise((resolve) => {
        server.close(() => {
          db.close();
          resolve();
        });
      });
    }
  };
}

const isDirectRun = process.argv[1] && fileURLToPath(import.meta.url) === process.argv[1];

if (isDirectRun) {
  const instance = createHookBellServer();
  instance.start().then((addr) => {
    const port = typeof addr === 'object' && addr ? addr.port : instance.config.port;
    const channels = instance.db.listChannels(ADMIN_USER_ID);
    const defaultCh = channels[0];

    console.log('====================================================');
    console.log('🔔 瑞通知 (HookBell) 多用户中继服务器已启动');
    console.log(`🌐 控制台地址:  http://localhost:${port}`);
    console.log(`🔑 AdminToken: ${instance.config.adminToken}`);
    if (defaultCh) {
      console.log(`📨 默认 Webhook: http://localhost:${port}/hook/${defaultCh.channel_key}`);
    }
    console.log(`💾 SQLite 路径: ${instance.config.dbPath}`);
    console.log('====================================================');
  });

  for (const sig of ['SIGINT', 'SIGTERM']) {
    process.on(sig, async () => {
      await instance.stop();
      process.exit(0);
    });
  }
}
