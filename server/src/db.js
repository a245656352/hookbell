import crypto from 'node:crypto';
import { DatabaseSync } from 'node:sqlite';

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

function generateId(prefix) {
  return `${prefix}_${crypto.randomBytes(8).toString('hex')}`;
}

export class HookBellDb {
  constructor(dbPath) {
    this.db = new DatabaseSync(dbPath);
    this.db.exec('PRAGMA journal_mode = WAL;');
    this.db.exec('PRAGMA foreign_keys = ON;');
    this.initSchema();
    this.seedDefaults();
  }

  close() {
    this.db.close();
  }

  initSchema() {
    this.db.exec(`
      CREATE TABLE IF NOT EXISTS templates (
        id TEXT PRIMARY KEY,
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

  seedDefaults() {
    const now = Date.now();
    const insertTpl = this.db.prepare(`
      INSERT OR IGNORE INTO templates
      (id, name, description, title_template, body_template, priority_template, url_template, copy_template, copy_regex, is_builtin, created_at, updated_at)
      VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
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

    const channelCount = this.db.prepare('SELECT COUNT(*) as c FROM channels').get().c;
    if (channelCount === 0) {
      this.createChannel({
        name: '默认通知通道',
        description: '开箱即用的默认 Webhook 接收通道',
        default_priority: 'normal',
        template_id: 'tpl_smart_default'
      });
    }
  }

  // ---- Templates ----

  listTemplates() {
    return this.db.prepare('SELECT * FROM templates ORDER BY is_builtin DESC, updated_at DESC').all();
  }

  getTemplate(id) {
    if (!id) return null;
    return this.db.prepare('SELECT * FROM templates WHERE id = ?').get(id) || null;
  }

  createTemplate(input) {
    const now = Date.now();
    const id = generateId('tpl');
    this.db.prepare(`
      INSERT INTO templates
      (id, name, description, title_template, body_template, priority_template, url_template, copy_template, copy_regex, is_builtin, created_at, updated_at)
      VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, 0, ?, ?)
    `).run(
      id,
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
    return this.getTemplate(id);
  }

  updateTemplate(id, input) {
    const existing = this.getTemplate(id);
    if (!existing) return null;
    const now = Date.now();
    this.db.prepare(`
      UPDATE templates
      SET name = ?, description = ?, title_template = ?, body_template = ?,
          priority_template = ?, url_template = ?, copy_template = ?, copy_regex = ?, updated_at = ?
      WHERE id = ?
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
      id
    );
    return this.getTemplate(id);
  }

  deleteTemplate(id) {
    const existing = this.getTemplate(id);
    if (!existing || existing.is_builtin) return false;
    this.db.prepare('DELETE FROM templates WHERE id = ?').run(id);
    return true;
  }

  // ---- Channels ----

  listChannels() {
    const rows = this.db.prepare(`
      SELECT c.*, t.name as template_name,
        (SELECT COUNT(*) FROM messages m WHERE m.channel_id = c.id) as message_count
      FROM channels c
      LEFT JOIN templates t ON t.id = c.template_id
      ORDER BY c.created_at DESC
    `).all();
    return rows.map((r) => ({ ...r, enabled: Boolean(r.enabled) }));
  }

  getChannel(id) {
    const row = this.db.prepare(`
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

  createChannel(input) {
    const now = Date.now();
    const id = generateId('ch');
    const channelKey = generateChannelKey();
    const validPriorities = new Set(['urgent', 'high', 'normal', 'low']);
    const defaultPriority = validPriorities.has(input.default_priority) ? input.default_priority : 'normal';
    const templateId = input.template_id || 'tpl_smart_default';

    this.db.prepare(`
      INSERT INTO channels
      (id, name, description, channel_key, secret, default_priority, template_id, enabled, created_at, updated_at)
      VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
    `).run(
      id,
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
    return this.getChannel(id);
  }

  updateChannel(id, input) {
    const existing = this.getChannel(id);
    if (!existing) return null;
    const now = Date.now();
    const validPriorities = new Set(['urgent', 'high', 'normal', 'low']);
    const defaultPriority =
      input.default_priority !== undefined && validPriorities.has(input.default_priority)
        ? input.default_priority
        : existing.default_priority;

    this.db.prepare(`
      UPDATE channels
      SET name = ?, description = ?, secret = ?, default_priority = ?, template_id = ?, enabled = ?, updated_at = ?
      WHERE id = ?
    `).run(
      input.name !== undefined ? String(input.name).trim() : existing.name,
      input.description !== undefined ? String(input.description).trim() : existing.description,
      input.secret !== undefined ? String(input.secret).trim() : existing.secret,
      defaultPriority,
      input.template_id !== undefined ? (input.template_id || null) : existing.template_id,
      input.enabled !== undefined ? (input.enabled ? 1 : 0) : (existing.enabled ? 1 : 0),
      now,
      id
    );
    return this.getChannel(id);
  }

  rotateChannelKey(id) {
    const existing = this.getChannel(id);
    if (!existing) return null;
    const newKey = generateChannelKey();
    this.db.prepare('UPDATE channels SET channel_key = ?, updated_at = ? WHERE id = ?').run(newKey, Date.now(), id);
    return this.getChannel(id);
  }

  deleteChannel(id) {
    const info = this.db.prepare('DELETE FROM channels WHERE id = ?').run(id);
    return info.changes > 0;
  }

  // ---- Messages ----

  createMessage(msg) {
    const now = msg.created_at || Date.now();
    const result = this.db.prepare(`
      INSERT INTO messages
      (channel_id, channel_name, method, source_ip, headers_json, query_json, raw_body,
       parsed_title, parsed_body, priority, action_url, copy_text, is_read, created_at)
      VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 0, ?)
    `).run(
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
    return this.getMessage(Number(result.lastInsertRowid));
  }

  formatMessage(row) {
    if (!row) return null;
    let headers = {};
    let query = {};
    try { headers = JSON.parse(row.headers_json || '{}'); } catch {}
    try { query = JSON.parse(row.query_json || '{}'); } catch {}
    return {
      id: row.id,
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

  getMessage(id) {
    const row = this.db.prepare('SELECT * FROM messages WHERE id = ?').get(id);
    return this.formatMessage(row);
  }

  listMessages({ channelId, search, priority, sinceId, limit = 50, offset = 0 } = {}) {
    const conditions = [];
    const params = [];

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

    const where = conditions.length > 0 ? `WHERE ${conditions.join(' AND ')}` : '';
    const safeLimit = Math.min(Math.max(Number(limit) || 50, 1), 200);
    const safeOffset = Math.max(Number(offset) || 0, 0);

    // For offline catch-up (sinceId), return oldest-first so client processes in arrival order
    const order = sinceId !== undefined && sinceId !== null && sinceId !== '' ? 'ASC' : 'DESC';

    const rows = this.db
      .prepare(`SELECT * FROM messages ${where} ORDER BY id ${order} LIMIT ? OFFSET ?`)
      .all(...params, safeLimit, safeOffset);

    const unreadCount = this.db.prepare('SELECT COUNT(*) as c FROM messages WHERE is_read = 0').get().c;
    return {
      items: rows.map((r) => this.formatMessage(r)),
      unread_count: unreadCount
    };
  }

  markMessageRead(id, isRead = true) {
    const info = this.db.prepare('UPDATE messages SET is_read = ? WHERE id = ?').run(isRead ? 1 : 0, id);
    return info.changes > 0;
  }

  markAllRead(channelId = null) {
    if (channelId) {
      this.db.prepare('UPDATE messages SET is_read = 1 WHERE channel_id = ?').run(channelId);
    } else {
      this.db.prepare('UPDATE messages SET is_read = 1').run();
    }
  }

  deleteMessage(id) {
    const info = this.db.prepare('DELETE FROM messages WHERE id = ?').run(id);
    return info.changes > 0;
  }

  clearMessages(channelId = null) {
    if (channelId) {
      this.db.prepare('DELETE FROM messages WHERE channel_id = ?').run(channelId);
    } else {
      this.db.prepare('DELETE FROM messages').run();
    }
  }
}
