import crypto from 'node:crypto';
import { DatabaseSync } from 'node:sqlite';

export const ADMIN_USER_ID = 'usr_admin';

const BUILTIN_TEMPLATES = [
  {
    id: 'tpl_smart_default',
    name: '智能通用解析（默认）',
    description: '自动识别常见 title/subject/message/content/url 字段，并智能提取短信或邮件中的验证码',
    title_template: '{{payload.title || payload.subject || payload.event || query.title || channel.name}}',
    body_template: '{{payload.body || payload.message || payload.content || payload.text || payload.msg || query.body || rawBody}}',
    priority_template: '{{headers.x-hookbell-priority || payload.priority || payload.severity || payload.level || query.priority || channel.default_priority}}',
    url_template: '{{payload.url || payload.link || payload.html_url || payload.action_url || query.url}}',
    copy_template: '{{payload.code || payload.otp || payload.copy || query.copy}}',
    copy_regex: '(?:验证码|校验码|动态码|code|otp)[^0-9A-Za-z]{0,6}([0-9]{4,8})',
    is_builtin: 1
  },
  {
    id: 'tpl_otp_code',
    name: '验证码自动提取',
    description: '专为短信转发/登录验证码设计，自动正则提取 4-8 位数字验证码并在通知栏显示「一键复制」按钮',
    title_template: '{{payload.sender || payload.title || "收到验证码"}}',
    body_template: '{{payload.content || payload.body || payload.message || rawBody}}',
    priority_template: 'high',
    url_template: '{{payload.url || ""}}',
    copy_template: '{{payload.code || payload.otp}}',
    copy_regex: '(?:验证码|校验码|动态码|安全码|code|otp|pin)[^0-9]{0,8}(\\d{4,8})|\\b(\\d{6})\\b',
    is_builtin: 1
  },
  {
    id: 'tpl_github',
    name: 'GitHub Webhook',
    description: '解析 GitHub Push / Issue / PR / Release 事件，支持一键跳转仓库或提交页面',
    title_template: 'GitHub [{{headers.x-github-event || "event"}}] {{payload.repository.full_name || ""}}',
    body_template: '{{payload.head_commit.message || payload.issue.title || payload.pull_request.title || payload.release.name || payload.action || rawBody}}',
    priority_template: 'normal',
    url_template: '{{payload.compare || payload.head_commit.url || payload.issue.html_url || payload.pull_request.html_url || payload.release.html_url || payload.repository.html_url}}',
    copy_template: '{{payload.head_commit.id}}',
    copy_regex: '',
    is_builtin: 1
  },
  {
    id: 'tpl_alertmanager',
    name: 'Prometheus / Grafana 告警',
    description: '解析 Alertmanager / Grafana 监控告警 JSON，firing 状态自动升级为紧急告警',
    title_template: '[{{payload.status || "ALERT"}}] {{payload.alerts.0.labels.alertname || payload.title || "监控告警"}}',
    body_template: '{{payload.alerts.0.annotations.summary || payload.alerts.0.annotations.description || payload.message || rawBody}}',
    priority_template: '{{payload.alerts.0.labels.severity || payload.status || "urgent"}}',
    url_template: '{{payload.externalURL || payload.alerts.0.generatorURL || payload.ruleUrl}}',
    copy_template: '{{payload.alerts.0.labels.instance}}',
    copy_regex: '',
    is_builtin: 1
  },
  {
    id: 'tpl_uptime_kuma',
    name: 'Uptime Kuma 站点监控',
    description: '解析 Uptime Kuma 宕机/恢复通知并支持一键打开监控地址',
    title_template: '{{payload.monitor.name || "站点监控"}} - {{payload.heartbeat.status == 0 ? "宕机" : "状态变更"}}',
    body_template: '{{payload.msg || payload.heartbeat.msg || rawBody}}',
    priority_template: '{{payload.heartbeat.status == 0 ? "urgent" : "normal"}}',
    url_template: '{{payload.monitor.url}}',
    copy_template: '',
    copy_regex: '',
    is_builtin: 1
  },
  {
    id: 'tpl_serverchan',
    name: 'Server酱 (ServerChan)',
    description: '兼容 Server酱 Turbo / Server酱³（title/text、desp/short、表单与 GET/POST），支持 /<channel_key>.send 直连协议',
    title_template: '{{payload.title || payload.text || query.title || query.text || channel.name}}',
    body_template: '{{payload.desp || payload.short || payload.content || payload.body || query.desp || query.short || rawBody}}',
    priority_template: '{{headers.x-hookbell-priority || payload.priority || query.priority || channel.default_priority}}',
    url_template: '{{payload.url || query.url || ""}}',
    copy_template: '{{payload.code || payload.copy || query.copy || ""}}',
    copy_regex: '(?:验证码|校验码|动态码|code|otp)[^0-9A-Za-z]{0,6}([0-9]{4,8})',
    is_builtin: 1
  }
];

function generateChannelKey() {
  return 'hk_' + crypto.randomBytes(12).toString('hex');
}

function generateUserToken() {
  return 'hbu_' + crypto.randomBytes(18).toString('hex');
}

function generateId(prefix) {
  return `${prefix}_${crypto.randomBytes(8).toString('hex')}`;
}

export function hashPassword(password) {
  const salt = crypto.randomBytes(16).toString('hex');
  const derived = crypto.scryptSync(String(password), salt, 64).toString('hex');
  return `scrypt$${salt}$${derived}`;
}

export function verifyPassword(password, storedHash) {
  if (!storedHash || !String(storedHash).startsWith('scrypt$')) return false;
  const parts = String(storedHash).split('$');
  if (parts.length !== 3) return false;
  const [, salt, expectedHex] = parts;
  const derived = crypto.scryptSync(String(password), salt, 64);
  const expected = Buffer.from(expectedHex, 'hex');
  if (derived.length !== expected.length) return false;
  return crypto.timingSafeEqual(derived, expected);
}

function parseJsonSafe(str, fallback = {}) {
  try {
    const parsed = JSON.parse(str || '{}');
    return parsed && typeof parsed === 'object' ? parsed : fallback;
  } catch {
    return fallback;
  }
}

export class HookBellDb {
  constructor(dbPath, { adminToken = '' } = {}) {
    this.db = new DatabaseSync(dbPath);
    this.db.exec('PRAGMA journal_mode = WAL;');
    this.db.exec('PRAGMA foreign_keys = ON;');
    this.initSchema();
    this.migrateSchema();
    if (adminToken) {
      this.ensureAdminUser(adminToken);
    }
    this.seedDefaults();
  }

  close() {
    this.db.close();
  }

  hasColumn(table, column) {
    const cols = this.db.prepare(`PRAGMA table_info(${table})`).all();
    return cols.some((c) => c.name === column);
  }

  initSchema() {
    this.db.exec(`
      CREATE TABLE IF NOT EXISTS users (
        id TEXT PRIMARY KEY,
        username TEXT UNIQUE NOT NULL COLLATE NOCASE,
        display_name TEXT NOT NULL DEFAULT '',
        password_hash TEXT NOT NULL,
        api_token TEXT UNIQUE NOT NULL,
        role TEXT NOT NULL DEFAULT 'user',
        settings_json TEXT NOT NULL DEFAULT '{}',
        created_at INTEGER NOT NULL,
        updated_at INTEGER NOT NULL
      );

      CREATE TABLE IF NOT EXISTS templates (
        id TEXT PRIMARY KEY,
        user_id TEXT DEFAULT NULL,
        name TEXT NOT NULL,
        description TEXT NOT NULL DEFAULT '',
        title_template TEXT NOT NULL DEFAULT '',
        body_template TEXT NOT NULL DEFAULT '',
        priority_template TEXT NOT NULL DEFAULT '',
        url_template TEXT NOT NULL DEFAULT '',
        copy_template TEXT NOT NULL DEFAULT '',
        copy_regex TEXT NOT NULL DEFAULT '',
        is_builtin INTEGER NOT NULL DEFAULT 0,
        created_at INTEGER NOT NULL,
        updated_at INTEGER NOT NULL
      );

      CREATE TABLE IF NOT EXISTS channels (
        id TEXT PRIMARY KEY,
        user_id TEXT NOT NULL DEFAULT '${ADMIN_USER_ID}',
        name TEXT NOT NULL,
        description TEXT NOT NULL DEFAULT '',
        channel_key TEXT UNIQUE NOT NULL,
        secret TEXT NOT NULL DEFAULT '',
        default_priority TEXT NOT NULL DEFAULT 'normal',
        template_id TEXT DEFAULT NULL,
        enabled INTEGER NOT NULL DEFAULT 1,
        created_at INTEGER NOT NULL,
        updated_at INTEGER NOT NULL,
        FOREIGN KEY (template_id) REFERENCES templates(id) ON DELETE SET NULL
      );

      CREATE TABLE IF NOT EXISTS messages (
        id INTEGER PRIMARY KEY AUTOINCREMENT,
        user_id TEXT NOT NULL DEFAULT '${ADMIN_USER_ID}',
        channel_id TEXT,
        channel_name TEXT NOT NULL,
        method TEXT NOT NULL DEFAULT 'POST',
        source_ip TEXT NOT NULL DEFAULT '',
        headers_json TEXT NOT NULL DEFAULT '{}',
        query_json TEXT NOT NULL DEFAULT '{}',
        raw_body TEXT NOT NULL DEFAULT '',
        parsed_title TEXT NOT NULL DEFAULT '',
        parsed_body TEXT NOT NULL DEFAULT '',
        priority TEXT NOT NULL DEFAULT 'normal',
        action_url TEXT NOT NULL DEFAULT '',
        copy_text TEXT NOT NULL DEFAULT '',
        is_read INTEGER NOT NULL DEFAULT 0,
        created_at INTEGER NOT NULL
      );

      CREATE INDEX IF NOT EXISTS idx_messages_created_at ON messages(created_at DESC);
      CREATE INDEX IF NOT EXISTS idx_messages_channel_id ON messages(channel_id);
    `);
  }

  migrateSchema() {
    if (!this.hasColumn('channels', 'user_id')) {
      this.db.exec(`ALTER TABLE channels ADD COLUMN user_id TEXT NOT NULL DEFAULT '${ADMIN_USER_ID}';`);
    }
    if (!this.hasColumn('messages', 'user_id')) {
      this.db.exec(`ALTER TABLE messages ADD COLUMN user_id TEXT NOT NULL DEFAULT '${ADMIN_USER_ID}';`);
    }
    if (!this.hasColumn('templates', 'user_id')) {
      this.db.exec('ALTER TABLE templates ADD COLUMN user_id TEXT DEFAULT NULL;');
      this.db.prepare(`UPDATE templates SET user_id = ? WHERE is_builtin = 0 AND user_id IS NULL`).run(ADMIN_USER_ID);
    }

    this.db.exec(`
      CREATE INDEX IF NOT EXISTS idx_channels_user_id ON channels(user_id);
      CREATE INDEX IF NOT EXISTS idx_messages_user_id_id ON messages(user_id, id DESC);
      CREATE INDEX IF NOT EXISTS idx_templates_user_id ON templates(user_id);
      CREATE INDEX IF NOT EXISTS idx_users_token ON users(api_token);
    `);
  }

  ensureAdminUser(adminToken) {
    if (!adminToken) return null;
    const existing = this.db.prepare('SELECT * FROM users WHERE id = ?').get(ADMIN_USER_ID);
    const now = Date.now();
    if (!existing) {
      this.db.prepare(`
        INSERT INTO users (id, username, display_name, password_hash, api_token, role, settings_json, created_at, updated_at)
        VALUES (?, 'admin', '管理员', ?, ?, 'admin', '{}', ?, ?)
      `).run(ADMIN_USER_ID, hashPassword(adminToken), adminToken, now, now);
    } else if (existing.api_token !== adminToken) {
      this.db.prepare('UPDATE users SET api_token = ?, updated_at = ? WHERE id = ?').run(adminToken, now, ADMIN_USER_ID);
    }
    return this.getUserById(ADMIN_USER_ID);
  }

  seedDefaults() {
    const now = Date.now();
    const insertTpl = this.db.prepare(`
      INSERT OR IGNORE INTO templates
      (id, user_id, name, description, title_template, body_template, priority_template, url_template, copy_template, copy_regex, is_builtin, created_at, updated_at)
      VALUES (?, NULL, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
    `);

    for (const tpl of BUILTIN_TEMPLATES) {
      insertTpl.run(
        tpl.id,
        tpl.name,
        tpl.description,
        tpl.title_template,
        tpl.body_template,
        tpl.priority_template,
        tpl.url_template,
        tpl.copy_template,
        tpl.copy_regex,
        tpl.is_builtin,
        now,
        now
      );
    }

    const adminChannelCount = this.db
      .prepare('SELECT COUNT(*) as c FROM channels WHERE user_id = ?')
      .get(ADMIN_USER_ID).c;
    if (adminChannelCount === 0) {
      this.createChannel({
        name: '默认通知通道',
        description: '开箱即用的默认 Webhook 接收通道',
        default_priority: 'normal',
        template_id: 'tpl_smart_default'
      }, ADMIN_USER_ID);
    }
  }

  // ---- Users ----

  formatUser(row, { includeToken = false } = {}) {
    if (!row) return null;
    const settings = parseJsonSafe(row.settings_json, {});
    const out = {
      id: row.id,
      username: row.username,
      display_name: row.display_name || row.username,
      role: row.role || 'user',
      settings: {
        komari_url: String(settings.komari_url || ''),
        openlist_url: String(settings.openlist_url || ''),
        openlist_username: String(settings.openlist_username || ''),
        openlist_password: String(settings.openlist_password || ''),
        channel_prefs: settings.channel_prefs && typeof settings.channel_prefs === 'object' ? settings.channel_prefs : {}
      },
      created_at: row.created_at,
      updated_at: row.updated_at
    };
    if (includeToken) {
      out.api_token = row.api_token;
    }
    return out;
  }

  getUserById(id, opts = {}) {
    if (!id) return null;
    const row = this.db.prepare('SELECT * FROM users WHERE id = ?').get(id);
    return this.formatUser(row, opts);
  }

  getUserByUsername(username, opts = {}) {
    if (!username) return null;
    const row = this.db.prepare('SELECT * FROM users WHERE username = ? COLLATE NOCASE').get(String(username).trim());
    return this.formatUser(row, opts);
  }

  getUserByToken(token, opts = {}) {
    if (!token) return null;
    const row = this.db.prepare('SELECT * FROM users WHERE api_token = ?').get(String(token).trim());
    return this.formatUser(row, opts);
  }

  createUser({ username, password, displayName = '', role = 'user' }) {
    const cleanUsername = String(username || '').trim();
    if (!/^[A-Za-z0-9_.-]{3,32}$/.test(cleanUsername)) {
      throw new Error('USERNAME_INVALID');
    }
    if (String(password || '').length < 6) {
      throw new Error('PASSWORD_TOO_SHORT');
    }
    if (this.getUserByUsername(cleanUsername)) {
      throw new Error('USERNAME_EXISTS');
    }

    const now = Date.now();
    const id = generateId('usr');
    const apiToken = generateUserToken();
    const cleanDisplay = String(displayName || '').trim() || cleanUsername;
    const pwHash = hashPassword(password);

    this.db.prepare(`
      INSERT INTO users (id, username, display_name, password_hash, api_token, role, settings_json, created_at, updated_at)
      VALUES (?, ?, ?, ?, ?, ?, '{}', ?, ?)
    `).run(id, cleanUsername, cleanDisplay, pwHash, apiToken, role === 'admin' ? 'admin' : 'user', now, now);

    // Every new user automatically receives their own personal Webhook + ServerChan channel
    const defaultChannel = this.createChannel({
      name: '默认通知通道',
      description: `${cleanDisplay} 的专属 Webhook / Server酱 推送通道`,
      default_priority: 'normal',
      template_id: 'tpl_smart_default'
    }, id);

    return {
      user: this.getUserById(id, { includeToken: true }),
      defaultChannel
    };
  }

  authenticateUser(username, password) {
    const cleanUsername = String(username || '').trim();
    if (!cleanUsername || !password) return null;
    const row = this.db.prepare('SELECT * FROM users WHERE username = ? COLLATE NOCASE').get(cleanUsername);
    if (!row) return null;
    if (!verifyPassword(password, row.password_hash)) return null;
    return this.formatUser(row, { includeToken: true });
  }

  updateUserProfile(userId, { displayName, currentPassword, newPassword, settings } = {}) {
    const row = this.db.prepare('SELECT * FROM users WHERE id = ?').get(userId);
    if (!row) return null;
    const now = Date.now();

    let nextDisplay = row.display_name;
    if (displayName !== undefined) {
      const trimmed = String(displayName).trim();
      if (trimmed) nextDisplay = trimmed.slice(0, 48);
    }

    let nextPasswordHash = row.password_hash;
    if (newPassword !== undefined && String(newPassword).length > 0) {
      if (!currentPassword || !verifyPassword(currentPassword, row.password_hash)) {
        throw new Error('INVALID_CURRENT_PASSWORD');
      }
      if (String(newPassword).length < 6) {
        throw new Error('PASSWORD_TOO_SHORT');
      }
      nextPasswordHash = hashPassword(newPassword);
    }

    const currentSettings = parseJsonSafe(row.settings_json, {});
    let nextSettings = currentSettings;
    if (settings && typeof settings === 'object') {
      nextSettings = { ...currentSettings };
      if (settings.komari_url !== undefined) nextSettings.komari_url = String(settings.komari_url || '').trim();
      if (settings.openlist_url !== undefined) nextSettings.openlist_url = String(settings.openlist_url || '').trim();
      if (settings.openlist_username !== undefined) nextSettings.openlist_username = String(settings.openlist_username || '').trim();
      if (settings.openlist_password !== undefined) nextSettings.openlist_password = String(settings.openlist_password || '');
      if (settings.channel_prefs !== undefined && settings.channel_prefs && typeof settings.channel_prefs === 'object') {
        nextSettings.channel_prefs = settings.channel_prefs;
      }
    }

    this.db.prepare(`
      UPDATE users
      SET display_name = ?, password_hash = ?, settings_json = ?, updated_at = ?
      WHERE id = ?
    `).run(nextDisplay, nextPasswordHash, JSON.stringify(nextSettings), now, userId);

    return this.getUserById(userId, { includeToken: true });
  }

  rotateUserToken(userId) {
    const row = this.db.prepare('SELECT * FROM users WHERE id = ?').get(userId);
    if (!row) return null;
    if (userId === ADMIN_USER_ID) {
      throw new Error('ADMIN_TOKEN_MANAGED_BY_ENV');
    }
    const newToken = generateUserToken();
    this.db.prepare('UPDATE users SET api_token = ?, updated_at = ? WHERE id = ?').run(newToken, Date.now(), userId);
    return this.getUserById(userId, { includeToken: true });
  }

  listUsersSummary() {
    const rows = this.db.prepare(`
      SELECT u.id, u.username, u.display_name, u.role, u.created_at,
        (SELECT COUNT(*) FROM channels c WHERE c.user_id = u.id) as channel_count,
        (SELECT COUNT(*) FROM messages m WHERE m.user_id = u.id) as message_count
      FROM users u
      ORDER BY u.created_at ASC
    `).all();
    return rows;
  }

  // ---- Templates ----

  listTemplates(userId = ADMIN_USER_ID) {
    return this.db
      .prepare('SELECT * FROM templates WHERE is_builtin = 1 OR user_id = ? ORDER BY is_builtin DESC, updated_at DESC')
      .all(userId);
  }

  getTemplate(id, userId = null) {
    if (!id) return null;
    if (userId) {
      return this.db
        .prepare('SELECT * FROM templates WHERE id = ? AND (is_builtin = 1 OR user_id = ?)')
        .get(id, userId) || null;
    }
    return this.db.prepare('SELECT * FROM templates WHERE id = ?').get(id) || null;
  }

  createTemplate(input, userId = ADMIN_USER_ID) {
    const now = Date.now();
    const id = generateId('tpl');
    this.db.prepare(`
      INSERT INTO templates
      (id, user_id, name, description, title_template, body_template, priority_template, url_template, copy_template, copy_regex, is_builtin, created_at, updated_at)
      VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 0, ?, ?)
    `).run(
      id,
      userId,
      String(input.name || '未命名模板').trim(),
      String(input.description || '').trim(),
      String(input.title_template || ''),
      String(input.body_template || ''),
      String(input.priority_template || ''),
      String(input.url_template || ''),
      String(input.copy_template || ''),
      String(input.copy_regex || ''),
      now,
      now
    );
    return this.getTemplate(id, userId);
  }

  updateTemplate(id, input, userId = ADMIN_USER_ID) {
    const existing = this.getTemplate(id, userId);
    if (!existing || existing.is_builtin || existing.user_id !== userId) return null;
    const now = Date.now();
    this.db.prepare(`
      UPDATE templates
      SET name = ?, description = ?, title_template = ?, body_template = ?,
          priority_template = ?, url_template = ?, copy_template = ?, copy_regex = ?, updated_at = ?
      WHERE id = ? AND user_id = ?
    `).run(
      input.name !== undefined ? String(input.name).trim() : existing.name,
      input.description !== undefined ? String(input.description).trim() : existing.description,
      input.title_template !== undefined ? String(input.title_template) : existing.title_template,
      input.body_template !== undefined ? String(input.body_template) : existing.body_template,
      input.priority_template !== undefined ? String(input.priority_template) : existing.priority_template,
      input.url_template !== undefined ? String(input.url_template) : existing.url_template,
      input.copy_template !== undefined ? String(input.copy_template) : existing.copy_template,
      input.copy_regex !== undefined ? String(input.copy_regex) : existing.copy_regex,
      now,
      id,
      userId
    );
    return this.getTemplate(id, userId);
  }

  deleteTemplate(id, userId = ADMIN_USER_ID) {
    const existing = this.getTemplate(id, userId);
    if (!existing || existing.is_builtin || existing.user_id !== userId) return false;
    this.db.prepare('DELETE FROM templates WHERE id = ? AND user_id = ?').run(id, userId);
    return true;
  }

  // ---- Channels ----

  listChannels(userId = ADMIN_USER_ID) {
    const rows = this.db.prepare(`
      SELECT c.*, t.name as template_name,
        (SELECT COUNT(*) FROM messages m WHERE m.channel_id = c.id AND m.user_id = c.user_id) as message_count
      FROM channels c
      LEFT JOIN templates t ON t.id = c.template_id
      WHERE c.user_id = ?
      ORDER BY c.created_at DESC
    `).all(userId);
    return rows.map((r) => ({ ...r, enabled: Boolean(r.enabled) }));
  }

  getChannel(id, userId = null) {
    const row = userId
      ? this.db.prepare(`
          SELECT c.*, t.name as template_name
          FROM channels c
          LEFT JOIN templates t ON t.id = c.template_id
          WHERE c.id = ? AND c.user_id = ?
        `).get(id, userId)
      : this.db.prepare(`
          SELECT c.*, t.name as template_name
          FROM channels c
          LEFT JOIN templates t ON t.id = c.template_id
          WHERE c.id = ?
        `).get(id);
    return row ? { ...row, enabled: Boolean(row.enabled) } : null;
  }

  getChannelByKey(channelKey) {
    const row = this.db.prepare('SELECT * FROM channels WHERE channel_key = ?').get(channelKey);
    return row ? { ...row, enabled: Boolean(row.enabled) } : null;
  }

  createChannel(input, userId = ADMIN_USER_ID) {
    const now = Date.now();
    const id = generateId('ch');
    const channelKey = generateChannelKey();
    const validPriorities = new Set(['urgent', 'high', 'normal', 'low']);
    const defaultPriority = validPriorities.has(input.default_priority) ? input.default_priority : 'normal';
    let templateId = input.template_id || 'tpl_smart_default';
    if (templateId && !this.getTemplate(templateId, userId)) {
      templateId = 'tpl_smart_default';
    }

    this.db.prepare(`
      INSERT INTO channels
      (id, user_id, name, description, channel_key, secret, default_priority, template_id, enabled, created_at, updated_at)
      VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
    `).run(
      id,
      userId,
      String(input.name || '新通道').trim(),
      String(input.description || '').trim(),
      channelKey,
      String(input.secret || '').trim(),
      defaultPriority,
      templateId,
      input.enabled === false ? 0 : 1,
      now,
      now
    );
    return this.getChannel(id, userId);
  }

  updateChannel(id, input, userId = ADMIN_USER_ID) {
    const existing = this.getChannel(id, userId);
    if (!existing) return null;
    const now = Date.now();
    const validPriorities = new Set(['urgent', 'high', 'normal', 'low']);
    const defaultPriority =
      input.default_priority !== undefined && validPriorities.has(input.default_priority)
        ? input.default_priority
        : existing.default_priority;

    let templateId = input.template_id !== undefined ? (input.template_id || null) : existing.template_id;
    if (templateId && !this.getTemplate(templateId, userId)) {
      templateId = existing.template_id;
    }

    this.db.prepare(`
      UPDATE channels
      SET name = ?, description = ?, secret = ?, default_priority = ?, template_id = ?, enabled = ?, updated_at = ?
      WHERE id = ? AND user_id = ?
    `).run(
      input.name !== undefined ? String(input.name).trim() : existing.name,
      input.description !== undefined ? String(input.description).trim() : existing.description,
      input.secret !== undefined ? String(input.secret).trim() : existing.secret,
      defaultPriority,
      templateId,
      input.enabled !== undefined ? (input.enabled ? 1 : 0) : (existing.enabled ? 1 : 0),
      now,
      id,
      userId
    );
    return this.getChannel(id, userId);
  }

  rotateChannelKey(id, userId = ADMIN_USER_ID) {
    const existing = this.getChannel(id, userId);
    if (!existing) return null;
    const newKey = generateChannelKey();
    this.db.prepare('UPDATE channels SET channel_key = ?, updated_at = ? WHERE id = ? AND user_id = ?')
      .run(newKey, Date.now(), id, userId);
    return this.getChannel(id, userId);
  }

  deleteChannel(id, userId = ADMIN_USER_ID) {
    const info = this.db.prepare('DELETE FROM channels WHERE id = ? AND user_id = ?').run(id, userId);
    return info.changes > 0;
  }

  // ---- Messages ----

  createMessage(msg) {
    const now = msg.created_at || Date.now();
    const userId = msg.user_id || ADMIN_USER_ID;
    const result = this.db.prepare(`
      INSERT INTO messages
      (user_id, channel_id, channel_name, method, source_ip, headers_json, query_json, raw_body,
       parsed_title, parsed_body, priority, action_url, copy_text, is_read, created_at)
      VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 0, ?)
    `).run(
      userId,
      msg.channel_id || null,
      String(msg.channel_name || ''),
      String(msg.method || 'POST'),
      String(msg.source_ip || ''),
      typeof msg.headers_json === 'string' ? msg.headers_json : JSON.stringify(msg.headers || {}),
      typeof msg.query_json === 'string' ? msg.query_json : JSON.stringify(msg.query || {}),
      String(msg.raw_body || ''),
      String(msg.parsed_title || ''),
      String(msg.parsed_body || ''),
      String(msg.priority || 'normal'),
      String(msg.action_url || ''),
      String(msg.copy_text || ''),
      now
    );
    return this.getMessage(Number(result.lastInsertRowid), userId);
  }

  formatMessage(row) {
    if (!row) return null;
    let headers = {};
    let query = {};
    try { headers = JSON.parse(row.headers_json || '{}'); } catch {}
    try { query = JSON.parse(row.query_json || '{}'); } catch {}
    return {
      id: row.id,
      user_id: row.user_id || ADMIN_USER_ID,
      channel_id: row.channel_id,
      channel_name: row.channel_name,
      method: row.method,
      source_ip: row.source_ip,
      headers,
      query,
      raw_body: row.raw_body,
      parsed_title: row.parsed_title,
      parsed_body: row.parsed_body,
      priority: row.priority,
      action_url: row.action_url,
      copy_text: row.copy_text,
      is_read: Boolean(row.is_read),
      created_at: row.created_at
    };
  }

  getMessage(id, userId = null) {
    const row = userId
      ? this.db.prepare('SELECT * FROM messages WHERE id = ? AND user_id = ?').get(id, userId)
      : this.db.prepare('SELECT * FROM messages WHERE id = ?').get(id);
    return this.formatMessage(row);
  }

  listMessages({ userId = ADMIN_USER_ID, channelId, search, priority, sinceId, limit = 50, offset = 0 } = {}) {
    const conditions = ['user_id = ?'];
    const params = [userId];

    if (channelId) {
      conditions.push('channel_id = ?');
      params.push(channelId);
    }
    if (priority) {
      conditions.push('priority = ?');
      params.push(priority);
    }
    if (sinceId !== undefined && sinceId !== null && sinceId !== '') {
      conditions.push('id > ?');
      params.push(Number(sinceId));
    }
    if (search && String(search).trim()) {
      const like = `%${String(search).trim()}%`;
      conditions.push('(parsed_title LIKE ? OR parsed_body LIKE ? OR raw_body LIKE ? OR channel_name LIKE ?)');
      params.push(like, like, like, like);
    }

    const where = `WHERE ${conditions.join(' AND ')}`;
    const safeLimit = Math.min(Math.max(Number(limit) || 50, 1), 200);
    const safeOffset = Math.max(Number(offset) || 0, 0);

    // For offline catch-up (sinceId), return oldest-first so client processes in arrival order
    const order = sinceId !== undefined && sinceId !== null && sinceId !== '' ? 'ASC' : 'DESC';

    const rows = this.db
      .prepare(`SELECT * FROM messages ${where} ORDER BY id ${order} LIMIT ? OFFSET ?`)
      .all(...params, safeLimit, safeOffset);

    const unreadCount = this.db
      .prepare('SELECT COUNT(*) as c FROM messages WHERE user_id = ? AND is_read = 0')
      .get(userId).c;
    return {
      items: rows.map((r) => this.formatMessage(r)),
      unread_count: unreadCount
    };
  }

  markMessageRead(id, isRead = true, userId = ADMIN_USER_ID) {
    const info = this.db.prepare('UPDATE messages SET is_read = ? WHERE id = ? AND user_id = ?')
      .run(isRead ? 1 : 0, id, userId);
    return info.changes > 0;
  }

  markAllRead(channelId = null, userId = ADMIN_USER_ID) {
    if (channelId) {
      this.db.prepare('UPDATE messages SET is_read = 1 WHERE user_id = ? AND channel_id = ?').run(userId, channelId);
    } else {
      this.db.prepare('UPDATE messages SET is_read = 1 WHERE user_id = ?').run(userId);
    }
  }

  deleteMessage(id, userId = ADMIN_USER_ID) {
    const info = this.db.prepare('DELETE FROM messages WHERE id = ? AND user_id = ?').run(id, userId);
    return info.changes > 0;
  }

  clearMessages(channelId = null, userId = ADMIN_USER_ID) {
    if (channelId) {
      this.db.prepare('DELETE FROM messages WHERE user_id = ? AND channel_id = ?').run(userId, channelId);
    } else {
      this.db.prepare('DELETE FROM messages WHERE user_id = ?').run(userId);
    }
  }
}
