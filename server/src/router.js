import crypto from 'node:crypto';
import fs from 'node:fs';
import path from 'node:path';
import { ADMIN_USER_ID } from './db.js';
import { applyWebhookTemplate } from './templateEngine.js';
import { getMobileUiBundle } from './mobileUi.js';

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

function extractToken(req, url) {
  const auth = req.headers.authorization || '';
  const bearer = auth.startsWith('Bearer ') ? auth.slice(7).trim() : '';
  return bearer || req.headers['x-api-token'] || url.searchParams.get('token') || '';
}

function resolveAuthUser(req, url, config, db) {
  const token = extractToken(req, url);
  if (!token) return null;
  const user = db.getUserByToken(token, { includeToken: true });
  if (user) return user;
  if (safeEqual(token, config.adminToken)) {
    return db.ensureAdminUser(config.adminToken) || db.getUserById(ADMIN_USER_ID, { includeToken: true });
  }
  return null;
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

function attachChannelUrls(ch, baseUrl) {
  if (!ch) return null;
  return {
    ...ch,
    webhook_url: `${baseUrl}/hook/${ch.channel_key}`,
    serverchan_url: `${baseUrl}/${ch.channel_key}.send`
  };
}

function loadAdminFallbackServices(config) {
  const svcPath = path.join(config.dataDir, 'services.json');
  if (!fs.existsSync(svcPath)) return {};
  try {
    return JSON.parse(fs.readFileSync(svcPath, 'utf8')) || {};
  } catch {
    return {};
  }
}

function resolveUserServices(user, config) {
  const saved = user?.settings || {};
  const fallback = user?.role === 'admin' ? loadAdminFallbackServices(config) : {};
  return {
    komari_url: String(saved.komari_url || fallback.komari_url || ''),
    openlist_url: String(saved.openlist_url || fallback.openlist_url || ''),
    openlist_username: String(saved.openlist_username || fallback.openlist_username || ''),
    openlist_password: String(saved.openlist_password || fallback.openlist_password || '')
  };
}

// Per-user cached OpenList tokens (in-memory only, refreshed automatically on 401)
const openListTokenCache = new Map();

async function fetchJsonWithTimeout(targetUrl, options = {}, timeoutMs = 10000) {
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), timeoutMs);
  try {
    const res = await fetch(targetUrl, { ...options, signal: controller.signal });
    const text = await res.text();
    let json = null;
    try { json = text ? JSON.parse(text) : null; } catch {}
    return { ok: res.ok, status: res.status, json, text };
  } finally {
    clearTimeout(timer);
  }
}

async function fetchKomariSummary(komariUrl) {
  const base = String(komariUrl || '').trim().replace(/\/+$/, '');
  if (!base) throw new Error('尚未配置 Komari 监控地址');
  const nodesRes = await fetchJsonWithTimeout(`${base}/api/nodes`, { headers: { Accept: 'application/json' } }, 8000);
  if (!nodesRes.ok || !nodesRes.json || !Array.isArray(nodesRes.json.data)) {
    throw new Error(`Komari 节点接口失败 (HTTP ${nodesRes.status})`);
  }
  const nodes = nodesRes.json.data.filter((n) => !n.hidden);
  const nowMs = Date.now();

  const servers = await Promise.all(
    nodes.map(async (node) => {
      let latest = null;
      try {
        const rec = await fetchJsonWithTimeout(`${base}/api/recent/${encodeURIComponent(node.uuid)}`, { headers: { Accept: 'application/json' } }, 6000);
        if (rec.ok && rec.json && Array.isArray(rec.json.data) && rec.json.data.length > 0) {
          latest = rec.json.data[rec.json.data.length - 1];
        }
      } catch {}

      const updatedMs = latest?.updated_at ? Date.parse(latest.updated_at) : 0;
      const online = Boolean(latest) && Number.isFinite(updatedMs) && (nowMs - updatedMs) <= 120000;
      return {
        uuid: node.uuid,
        name: node.name || node.uuid,
        region: node.region || '',
        os: node.os || '',
        arch: node.arch || '',
        cpu_cores: Number(node.cpu_cores || 0),
        weight: Number(node.weight || 0),
        online,
        cpu: Number(latest?.cpu?.usage || 0),
        mem_used: Number(latest?.ram?.used || 0),
        mem_total: Number(latest?.ram?.total || node.mem_total || 0),
        disk_used: Number(latest?.disk?.used || 0),
        disk_total: Number(latest?.disk?.total || node.disk_total || 0),
        load1: Number(latest?.load?.load1 || 0),
        net_up: Number(latest?.network?.up || 0),
        net_down: Number(latest?.network?.down || 0),
        total_up: Number(latest?.network?.totalUp || 0),
        total_down: Number(latest?.network?.totalDown || 0),
        uptime: Number(latest?.uptime || 0)
      };
    })
  );

  servers.sort((a, b) => (b.online - a.online) || (a.weight - b.weight) || a.name.localeCompare(b.name));
  return servers;
}

async function loginOpenList(base, username, password) {
  const res = await fetchJsonWithTimeout(`${base}/api/auth/login`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ username, password })
  }, 8000);
  const token = res.json?.data?.token || '';
  if (!res.ok || res.json?.code !== 200 || !token) {
    throw new Error(res.json?.message || `OpenList 登录失败 (HTTP ${res.status})`);
  }
  return token;
}

async function callOpenListProxy(userId, svc, payload) {
  const base = String(svc.openlist_url || '').trim().replace(/\/+$/, '');
  if (!base) throw new Error('尚未配置 OpenList 网盘地址');
  const cacheKey = `${userId}|${base}|${svc.openlist_username || ''}`;
  let token = openListTokenCache.get(cacheKey) || '';

  const ensureToken = async (forceRelogin) => {
    if (!svc.openlist_username || !svc.openlist_password) return '';
    if (!forceRelogin && token) return token;
    token = await loginOpenList(base, svc.openlist_username, svc.openlist_password);
    openListTokenCache.set(cacheKey, token);
    return token;
  };

  const action = String(payload.action || 'list');
  const endpoint = action === 'get' ? '/api/fs/get' : action === 'mkdir' ? '/api/fs/mkdir' : '/api/fs/list';
  const reqBody = action === 'list'
    ? { path: payload.path || '/', password: '', page: 1, per_page: 200, refresh: Boolean(payload.refresh) }
    : action === 'get'
      ? { path: payload.path || '/', password: '' }
      : { path: payload.path || '' };

  await ensureToken(false);

  const runOnce = async () => {
    const headers = { 'Content-Type': 'application/json' };
    if (token) headers.Authorization = token;
    return fetchJsonWithTimeout(`${base}${endpoint}`, {
      method: 'POST',
      headers,
      body: JSON.stringify(reqBody)
    }, 12000);
  };

  let res = await runOnce();
  if ((res.status === 401 || res.json?.code === 401) && svc.openlist_username && svc.openlist_password) {
    await ensureToken(true);
    res = await runOnce();
  }
  if (!res.ok || (res.json && res.json.code !== 200)) {
    throw new Error(res.json?.message || `OpenList 请求失败 (HTTP ${res.status})`);
  }
  if (action === 'list') {
    return { openlist_url: base, items: res.json?.data?.content || [] };
  }
  return { openlist_url: base, data: res.json?.data || null };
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

    // 2. Built-in iOS Responsive Web App & Hot-Update Frontend Bundle
    if ((method === 'GET' || method === 'HEAD') && (pathname === '/' || pathname === '/app')) {
      const bundle = getMobileUiBundle();
      res.writeHead(200, {
        'Content-Type': 'text/html; charset=utf-8',
        'Content-Length': bundle.size,
        'Cache-Control': 'no-cache'
      });
      if (method === 'HEAD') { res.end(); return; }
      res.end(bundle.html);
      return;
    }

    if ((method === 'GET' || method === 'HEAD') && pathname === '/api/app/ui-meta') {
      const baseUrl = getBaseUrl(req, config);
      const bundle = getMobileUiBundle();
      return sendJson(res, 200, {
        ok: true,
        data: {
          ui_version: bundle.ui_version,
          sha256: bundle.sha256,
          size: bundle.size,
          download_url: `${baseUrl}/api/app/ui-bundle`
        }
      });
    }

    if ((method === 'GET' || method === 'HEAD') && pathname === '/api/app/ui-bundle') {
      const bundle = getMobileUiBundle();
      res.writeHead(200, {
        'Content-Type': 'text/html; charset=utf-8',
        'Content-Length': bundle.size,
        'Cache-Control': 'no-store',
        'X-UI-Version': bundle.ui_version,
        'X-UI-Sha256': bundle.sha256
      });
      if (method === 'HEAD') { res.end(); return; }
      res.end(bundle.html);
      return;
    }

    // 2.5 Public App OTA Release Metadata & APK Download
    const releasesDir = path.join(config.dataDir, 'releases');
    const parsePublishedAt = (raw, fallbackMs) => {
      if (typeof raw === 'number' && Number.isFinite(raw) && raw > 0) return raw;
      if (typeof raw === 'string' && raw.trim()) {
        const asNum = Number(raw);
        if (Number.isFinite(asNum) && asNum > 0) return asNum;
        const parsed = Date.parse(raw);
        if (Number.isFinite(parsed) && parsed > 0) return parsed;
      }
      return Math.floor(fallbackMs);
    };
    const loadLatestRelease = (baseUrl) => {
      const metaPath = path.join(releasesDir, 'latest.json');
      if (!fs.existsSync(metaPath)) return null;
      const meta = JSON.parse(fs.readFileSync(metaPath, 'utf8'));
      const apkName = path.basename(String(meta.apk_name || meta.apkName || ''));
      if (!apkName || !/^[A-Za-z0-9._-]+\.apk$/.test(apkName)) return null;
      const apkPath = path.join(releasesDir, apkName);
      if (!fs.existsSync(apkPath)) return null;
      const stat = fs.statSync(apkPath);
      return {
        version_code: Number(meta.version_code ?? meta.versionCode ?? 0),
        version_name: String(meta.version_name ?? meta.versionName ?? ''),
        apk_name: apkName,
        changelog: String(meta.changelog ?? ''),
        size: Number(meta.size ?? stat.size),
        sha256: String(meta.sha256 ?? ''),
        download_url: `${baseUrl}/downloads/${encodeURIComponent(apkName)}`,
        latest_download_url: `${baseUrl}/downloads/latest.apk`,
        published_at: parsePublishedAt(meta.published_at ?? meta.publishedAt, stat.mtimeMs)
      };
    };

    if ((method === 'GET' || method === 'HEAD') && pathname === '/api/app/latest') {
      const baseUrl = getBaseUrl(req, config);
      const release = loadLatestRelease(baseUrl);
      if (!release) {
        return sendJson(res, 404, { ok: false, error: 'No app release published yet' });
      }
      return sendJson(res, 200, { ok: true, data: release });
    }

    if ((method === 'GET' || method === 'HEAD') && pathname === '/downloads/latest.apk') {
      const baseUrl = getBaseUrl(req, config);
      const release = loadLatestRelease(baseUrl);
      if (!release) {
        return sendJson(res, 404, { ok: false, error: 'No app release published yet' });
      }
      const apkPath = path.join(releasesDir, release.apk_name);
      const stat = fs.statSync(apkPath);
      res.writeHead(200, {
        'Content-Type': 'application/vnd.android.package-archive',
        'Content-Disposition': `attachment; filename="${release.apk_name}"`,
        'Content-Length': stat.size,
        'Cache-Control': 'no-store'
      });
      if (method === 'HEAD') {
        res.end();
        return;
      }
      fs.createReadStream(apkPath).pipe(res);
      return;
    }

    const downloadMatch = pathname.match(/^\/downloads\/([A-Za-z0-9._-]+\.apk)$/);
    if ((method === 'GET' || method === 'HEAD') && downloadMatch) {
      let apkName = path.basename(downloadMatch[1]);
      let apkPath = path.join(releasesDir, apkName);
      if (!fs.existsSync(apkPath)) {
        const latest = loadLatestRelease(getBaseUrl(req, config));
        if (latest) {
          apkName = latest.apk_name;
          apkPath = path.join(releasesDir, apkName);
        }
      }
      if (!fs.existsSync(apkPath)) {
        return sendJson(res, 404, { ok: false, error: 'APK file not found' });
      }
      const stat = fs.statSync(apkPath);
      res.writeHead(200, {
        'Content-Type': 'application/vnd.android.package-archive',
        'Content-Disposition': `attachment; filename="${apkName}"`,
        'Content-Length': stat.size,
        'Cache-Control': 'no-store'
      });
      if (method === 'HEAD') {
        res.end();
        return;
      }
      fs.createReadStream(apkPath).pipe(res);
      return;
    }

    // 2.6 Public Multi-User Auth Endpoints (/api/auth/register, /api/auth/login)
    if (method === 'POST' && (pathname === '/api/auth/register' || pathname === '/api/auth/login')) {
      let bodyJson = {};
      try {
        const raw = await readBody(req, config.maxBodyBytes);
        if (raw.trim()) bodyJson = JSON.parse(raw);
      } catch {
        return sendJson(res, 400, { ok: false, error: '请求体 JSON 格式无效' });
      }

      const baseUrl = getBaseUrl(req, config);

      if (pathname === '/api/auth/register') {
        try {
          const { user, defaultChannel } = db.createUser({
            username: bodyJson.username,
            password: bodyJson.password,
            displayName: bodyJson.display_name || bodyJson.displayName || ''
          });
          return sendJson(res, 201, {
            ok: true,
            token: user.api_token,
            user,
            default_channel: attachChannelUrls(defaultChannel, baseUrl)
          });
        } catch (err) {
          if (err.message === 'USERNAME_INVALID') {
            return sendJson(res, 400, { ok: false, error: '用户名需为 3~32 位字母、数字、下划线、点或短横线' });
          }
          if (err.message === 'PASSWORD_TOO_SHORT') {
            return sendJson(res, 400, { ok: false, error: '密码长度至少 6 位' });
          }
          if (err.message === 'USERNAME_EXISTS') {
            return sendJson(res, 409, { ok: false, error: '该用户名已被注册' });
          }
          return sendJson(res, 400, { ok: false, error: '注册失败' });
        }
      }

      // POST /api/auth/login
      const user = db.authenticateUser(bodyJson.username, bodyJson.password);
      if (!user) {
        return sendJson(res, 401, { ok: false, error: '用户名或密码错误' });
      }
      const userChannels = db.listChannels(user.id);
      const defaultCh = userChannels[0] ? attachChannelUrls(userChannels[0], baseUrl) : null;
      const mergedServices = resolveUserServices(user, config);
      return sendJson(res, 200, {
        ok: true,
        token: user.api_token,
        user: {
          ...user,
          settings: {
            ...user.settings,
            ...mergedServices
          }
        },
        default_channel: defaultCh
      });
    }

    // 3. Public Webhook Ingestion Endpoint: /hook/:channelKey and ServerChan-compatible /:channelKey.send
    const hookMatch = pathname.match(/^\/hook\/([A-Za-z0-9_-]+)$/);
    const serverChanMatch = !hookMatch ? pathname.match(/^\/([A-Za-z0-9_-]+)\.send$/) : null;
    if (hookMatch || serverChanMatch) {
      const isServerChan = Boolean(serverChanMatch);
      const channelKey = (hookMatch || serverChanMatch)[1];
      const channel = db.getChannelByKey(channelKey);
      if (!channel) {
        return sendJson(res, 404, isServerChan
          ? { code: 404, message: 'Channel not found', errno: 404, ok: false, error: 'Channel not found' }
          : { ok: false, error: 'Channel not found' });
      }
      if (!channel.enabled) {
        return sendJson(res, 403, isServerChan
          ? { code: 403, message: 'Channel is disabled', errno: 403, ok: false, error: 'Channel is disabled' }
          : { ok: false, error: 'Channel is disabled' });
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

      const ownerUserId = channel.user_id || ADMIN_USER_ID;
      const template = isServerChan
        ? (db.getTemplate('tpl_serverchan') || (channel.template_id ? db.getTemplate(channel.template_id, ownerUserId) : null))
        : (channel.template_id ? db.getTemplate(channel.template_id, ownerUserId) : null);
      const parsed = applyWebhookTemplate({
        channel,
        template,
        headers: req.headers,
        query: queryObj,
        rawBody
      });

      const saved = db.createMessage({
        user_id: ownerUserId,
        channel_id: channel.id,
        channel_name: channel.name,
        method,
        source_ip: extractClientIp(req),
        headers: redactSensitiveHeaders(req.headers),
        query: queryObj,
        raw_body: rawBody,
        ...parsed
      });

      const deliveredClients = wsHub.sendToUser(ownerUserId, {
        type: 'webhook',
        data: saved
      });

      if (isServerChan) {
        return sendJson(res, 200, {
          code: 0,
          message: '',
          data: {
            pushid: String(saved.id),
            readkey: channel.channel_key,
            error: 'SUCCESS',
            errno: 0
          },
          ok: true,
          id: saved.id,
          channel: channel.name,
          delivered_clients: deliveredClients
        });
      }

      return sendJson(res, 200, {
        ok: true,
        id: saved.id,
        channel: channel.name,
        parsed_title: saved.parsed_title,
        priority: saved.priority,
        delivered_clients: deliveredClients
      });
    }

    // 4. Protected Management & Mobile App API (/api/*)
    if (pathname.startsWith('/api')) {
      const authUser = resolveAuthUser(req, url, config, db);
      if (!authUser) {
        return sendJson(res, 401, { ok: false, error: 'Unauthorized: invalid or missing API token' });
      }
      const userId = authUser.id;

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
        const { unread_count } = db.listMessages({ userId, limit: 1 });
        return sendJson(res, 200, {
          ok: true,
          base_url: baseUrl,
          ws_clients: wsHub.getClientCount(userId),
          connected_devices: wsHub.listClients(userId),
          unread_count,
          user: {
            id: authUser.id,
            username: authUser.username,
            display_name: authUser.display_name,
            role: authUser.role
          },
          server_time: Date.now()
        });
      }

      // GET / PATCH /api/me — per-user profile and server-persisted settings
      if (pathname === '/api/me') {
        if (method === 'GET') {
          const mergedServices = resolveUserServices(authUser, config);
          const userChannels = db.listChannels(userId);
          return sendJson(res, 200, {
            ok: true,
            data: {
              ...authUser,
              settings: {
                ...authUser.settings,
                ...mergedServices
              },
              default_channel: userChannels[0] ? attachChannelUrls(userChannels[0], baseUrl) : null
            }
          });
        }
        if (method === 'PATCH' || method === 'PUT') {
          try {
            const settingsPatch = bodyJson.settings && typeof bodyJson.settings === 'object'
              ? { ...bodyJson.settings }
              : {};
            for (const key of ['komari_url', 'openlist_url', 'openlist_username', 'openlist_password', 'channel_prefs']) {
              if (bodyJson[key] !== undefined) settingsPatch[key] = bodyJson[key];
            }
            const updated = db.updateUserProfile(userId, {
              displayName: bodyJson.display_name ?? bodyJson.displayName,
              currentPassword: bodyJson.current_password ?? bodyJson.currentPassword,
              newPassword: bodyJson.new_password ?? bodyJson.newPassword,
              settings: Object.keys(settingsPatch).length > 0 ? settingsPatch : undefined
            });
            const mergedServices = resolveUserServices(updated, config);
            return sendJson(res, 200, {
              ok: true,
              data: {
                ...updated,
                settings: {
                  ...updated.settings,
                  ...mergedServices
                }
              }
            });
          } catch (err) {
            if (err.message === 'INVALID_CURRENT_PASSWORD') {
              return sendJson(res, 400, { ok: false, error: '当前密码不正确' });
            }
            if (err.message === 'PASSWORD_TOO_SHORT') {
              return sendJson(res, 400, { ok: false, error: '新密码长度至少 6 位' });
            }
            return sendJson(res, 400, { ok: false, error: '更新用户信息失败' });
          }
        }
      }

      if (method === 'POST' && pathname === '/api/me/rotate-token') {
        try {
          const updated = db.rotateUserToken(userId);
          return sendJson(res, 200, { ok: true, token: updated.api_token, data: updated });
        } catch (err) {
          if (err.message === 'ADMIN_TOKEN_MANAGED_BY_ENV') {
            return sendJson(res, 400, { ok: false, error: '管理员主 Token 由服务器配置管理，无法在此重置' });
          }
          return sendJson(res, 400, { ok: false, error: '重置 Token 失败' });
        }
      }

      // Admin user directory (admin only)
      if (method === 'GET' && pathname === '/api/admin/users') {
        if (authUser.role !== 'admin') {
          return sendJson(res, 403, { ok: false, error: 'Forbidden: admin access required' });
        }
        return sendJson(res, 200, { ok: true, items: db.listUsersSummary() });
      }

      // Server-side Komari & OpenList Proxies (per-user credentials, zero CORS issues in App/Web)
      if (method === 'GET' && pathname === '/api/proxy/komari') {
        const svc = resolveUserServices(authUser, config);
        if (!svc.komari_url) {
          return sendJson(res, 200, { ok: true, komari_url: '', servers: [] });
        }
        try {
          const servers = await fetchKomariSummary(svc.komari_url);
          return sendJson(res, 200, { ok: true, komari_url: svc.komari_url, servers });
        } catch (err) {
          return sendJson(res, 502, { ok: false, error: err.message || 'Komari 监控连接失败' });
        }
      }

      if (method === 'POST' && pathname === '/api/proxy/openlist') {
        const svc = resolveUserServices(authUser, config);
        if (!svc.openlist_url) {
          return sendJson(res, 400, { ok: false, error: '尚未配置 OpenList 网盘地址' });
        }
        try {
          const out = await callOpenListProxy(userId, svc, bodyJson);
          return sendJson(res, 200, { ok: true, ...out });
        } catch (err) {
          return sendJson(res, 502, { ok: false, error: err.message || 'OpenList 请求失败' });
        }
      }

      // GET / PUT /api/app/services — per-user Komari & OpenList settings saved on server
      if (pathname === '/api/app/services') {
        if (method === 'GET') {
          return sendJson(res, 200, {
            ok: true,
            data: resolveUserServices(authUser, config)
          });
        }
        if (method === 'PUT' || method === 'PATCH' || method === 'POST') {
          const updated = db.updateUserProfile(userId, {
            settings: {
              komari_url: bodyJson.komari_url,
              openlist_url: bodyJson.openlist_url,
              openlist_username: bodyJson.openlist_username,
              openlist_password: bodyJson.openlist_password
            }
          });
          return sendJson(res, 200, {
            ok: true,
            data: resolveUserServices(updated, config)
          });
        }
      }

      // POST /api/app/notify — admin-only OTA update push
      if (method === 'POST' && pathname === '/api/app/notify') {
        if (authUser.role !== 'admin') {
          return sendJson(res, 403, { ok: false, error: 'Forbidden: admin access required' });
        }
        const release = loadLatestRelease(baseUrl);
        if (!release) {
          return sendJson(res, 404, { ok: false, error: 'No app release published yet' });
        }
        wsHub.broadcast({
          type: 'app_update',
          update: release
        });

        let noticeId = null;
        if (bodyJson.push_webhook !== false) {
          const channels = db.listChannels(userId);
          const targetCh = (bodyJson.channel_id && db.getChannel(bodyJson.channel_id, userId)) || channels[0] || null;
          const title = bodyJson.title || `瑞通知有新版本 v${release.version_name}`;
          const sizeMb = (release.size / (1024 * 1024)).toFixed(2);
          const bodyText = [
            release.changelog || '新版本已就绪，支持应用内一键在线更新。',
            `安装包大小: ${sizeMb} MB`,
            '点击下方「打开链接」直接下载安装（升级后支持应用内自动检查与一键更新）。'
          ].join('\n');
          const saved = db.createMessage({
            user_id: userId,
            channel_id: targetCh ? targetCh.id : null,
            channel_name: targetCh ? targetCh.name : '瑞通知更新',
            method: 'POST',
            source_ip: extractClientIp(req),
            headers: { 'x-ruinotify-update': release.version_name },
            query: {},
            raw_body: JSON.stringify(release, null, 2),
            parsed_title: title,
            parsed_body: bodyText,
            priority: 'high',
            action_url: release.latest_download_url || release.download_url,
            copy_text: ''
          });
          noticeId = saved.id;
          wsHub.sendToUser(userId, { type: 'webhook', data: saved });
        }

        return sendJson(res, 200, {
          ok: true,
          delivered_clients: wsHub.getClientCount(),
          notice_id: noticeId,
          release
        });
      }

      // ---- Channels (strictly scoped to userId) ----
      if (method === 'GET' && pathname === '/api/channels') {
        const channels = db.listChannels(userId).map((ch) => attachChannelUrls(ch, baseUrl));
        return sendJson(res, 200, { ok: true, items: channels });
      }

      if (method === 'POST' && pathname === '/api/channels') {
        if (!bodyJson.name || !String(bodyJson.name).trim()) {
          return sendJson(res, 400, { ok: false, error: 'Channel name is required' });
        }
        const ch = db.createChannel(bodyJson, userId);
        return sendJson(res, 201, {
          ok: true,
          data: attachChannelUrls(ch, baseUrl)
        });
      }

      const channelRotateMatch = pathname.match(/^\/api\/channels\/([^/]+)\/rotate$/);
      if (method === 'POST' && channelRotateMatch) {
        const updated = db.rotateChannelKey(channelRotateMatch[1], userId);
        if (!updated) return sendJson(res, 404, { ok: false, error: 'Channel not found' });
        return sendJson(res, 200, {
          ok: true,
          data: attachChannelUrls(updated, baseUrl)
        });
      }

      const channelTestMatch = pathname.match(/^\/api\/channels\/([^/]+)\/test$/);
      if (method === 'POST' && channelTestMatch) {
        const channel = db.getChannel(channelTestMatch[1], userId);
        if (!channel) return sendJson(res, 404, { ok: false, error: 'Channel not found' });

        const samplePayload = bodyJson.payload || {
          title: bodyJson.title || `测试推送 - ${channel.name}`,
          body: bodyJson.body || '这是一条来自 瑞通知 的测试 Webhook，您的登录验证码为 849201，5分钟内有效。',
          priority: bodyJson.priority || channel.default_priority || 'high',
          url: bodyJson.url || baseUrl
        };
        const rawBody = typeof samplePayload === 'string' ? samplePayload : JSON.stringify(samplePayload, null, 2);
        const template = channel.template_id ? db.getTemplate(channel.template_id, userId) : null;
        const parsed = applyWebhookTemplate({
          channel,
          template,
          headers: { 'content-type': 'application/json', 'x-hookbell-test': 'true' },
          query: {},
          rawBody
        });

        const saved = db.createMessage({
          user_id: userId,
          channel_id: channel.id,
          channel_name: channel.name,
          method: 'POST',
          source_ip: extractClientIp(req),
          headers: { 'content-type': 'application/json', 'x-hookbell-test': 'true' },
          query: {},
          raw_body: rawBody,
          ...parsed
        });

        wsHub.sendToUser(userId, { type: 'webhook', data: saved });
        return sendJson(res, 200, { ok: true, data: saved });
      }

      const channelIdMatch = pathname.match(/^\/api\/channels\/([^/]+)$/);
      if (channelIdMatch) {
        const id = channelIdMatch[1];
        if (method === 'PATCH' || method === 'PUT') {
          const updated = db.updateChannel(id, bodyJson, userId);
          if (!updated) return sendJson(res, 404, { ok: false, error: 'Channel not found' });
          return sendJson(res, 200, {
            ok: true,
            data: attachChannelUrls(updated, baseUrl)
          });
        }
        if (method === 'DELETE') {
          const deleted = db.deleteChannel(id, userId);
          if (!deleted) return sendJson(res, 404, { ok: false, error: 'Channel not found' });
          return sendJson(res, 200, { ok: true });
        }
      }

      // ---- Messages (strictly scoped to userId) ----
      if (method === 'GET' && pathname === '/api/messages') {
        const result = db.listMessages({
          userId,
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
        db.markAllRead(bodyJson.channel_id || null, userId);
        return sendJson(res, 200, { ok: true });
      }

      if (method === 'DELETE' && pathname === '/api/messages') {
        db.clearMessages(url.searchParams.get('channelId') || null, userId);
        return sendJson(res, 200, { ok: true });
      }

      const msgReadMatch = pathname.match(/^\/api\/messages\/(\d+)\/read$/);
      if (method === 'POST' && msgReadMatch) {
        const ok = db.markMessageRead(Number(msgReadMatch[1]), bodyJson.is_read !== false, userId);
        if (!ok) return sendJson(res, 404, { ok: false, error: 'Message not found' });
        return sendJson(res, 200, { ok: true });
      }

      const msgIdMatch = pathname.match(/^\/api\/messages\/(\d+)$/);
      if (msgIdMatch) {
        const id = Number(msgIdMatch[1]);
        if (method === 'GET') {
          const msg = db.getMessage(id, userId);
          if (!msg) return sendJson(res, 404, { ok: false, error: 'Message not found' });
          return sendJson(res, 200, { ok: true, data: msg });
        }
        if (method === 'DELETE') {
          const ok = db.deleteMessage(id, userId);
          if (!ok) return sendJson(res, 404, { ok: false, error: 'Message not found' });
          return sendJson(res, 200, { ok: true });
        }
      }

      // ---- Templates (global built-ins + user's own custom templates) ----
      if (method === 'GET' && pathname === '/api/templates') {
        return sendJson(res, 200, { ok: true, items: db.listTemplates(userId) });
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
        const tpl = db.createTemplate(bodyJson, userId);
        return sendJson(res, 201, { ok: true, data: tpl });
      }

      const tplIdMatch = pathname.match(/^\/api\/templates\/([^/]+)$/);
      if (tplIdMatch) {
        const id = tplIdMatch[1];
        if (method === 'PATCH' || method === 'PUT') {
          const updated = db.updateTemplate(id, bodyJson, userId);
          if (!updated) return sendJson(res, 404, { ok: false, error: 'Template not found' });
          return sendJson(res, 200, { ok: true, data: updated });
        }
        if (method === 'DELETE') {
          const deleted = db.deleteTemplate(id, userId);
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
