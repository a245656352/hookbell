import crypto from 'node:crypto';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const DEFAULT_DATA_DIR = path.resolve(__dirname, '..', 'data');

function ensureDir(dirPath) {
  if (!fs.existsSync(dirPath)) {
    fs.mkdirSync(dirPath, { recursive: true });
  }
}

function loadOrCreateToken(dataDir, envToken) {
  if (envToken && envToken.trim()) {
    return envToken.trim();
  }
  ensureDir(dataDir);
  const tokenFile = path.join(dataDir, '.admin_token');
  if (fs.existsSync(tokenFile)) {
    const existing = fs.readFileSync(tokenFile, 'utf8').trim();
    if (existing) return existing;
  }
  const generated = 'hb_' + crypto.randomBytes(18).toString('hex');
  fs.writeFileSync(tokenFile, generated + '\n', { mode: 0o600 });
  return generated;
}

export function loadConfig(overrides = {}) {
  const dataDir = overrides.dataDir || process.env.HOOKBELL_DATA_DIR || DEFAULT_DATA_DIR;
  ensureDir(dataDir);

  const port = Number(overrides.port ?? process.env.PORT ?? 8787);
  const host = overrides.host || process.env.HOST || '0.0.0.0';
  const dbPath = overrides.dbPath || process.env.HOOKBELL_DB_PATH || path.join(dataDir, 'hookbell.db');
  const adminToken = overrides.adminToken || loadOrCreateToken(dataDir, process.env.HOOKBELL_TOKEN);
  const publicBaseUrl = (overrides.publicBaseUrl ?? process.env.PUBLIC_BASE_URL ?? '').replace(/\/+$/, '');
  const maxBodyBytes = Number(overrides.maxBodyBytes ?? process.env.MAX_BODY_BYTES ?? 1024 * 1024);

  return {
    dataDir,
    port,
    host,
    dbPath,
    adminToken,
    publicBaseUrl,
    maxBodyBytes
  };
}
