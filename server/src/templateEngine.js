/**
 * HookBell Template & Action Parsing Engine
 *
 * Supports expressions inside `{{ ... }}`:
 * - Dot paths including array indices: `payload.alerts.0.labels.alertname`
 * - Fallbacks using `||`: `payload.title || payload.subject || "默认标题"`
 * - String literals: `"..."` or `'...'`
 * - Simple equality ternary: `payload.heartbeat.status == 0 ? "宕机" : "恢复"`
 * - Regex extraction for OTP/verification codes (`copy_regex`)
 */

function lookupPath(ctx, pathExpr) {
  const trimmed = pathExpr.trim();
  if (!trimmed) return undefined;

  // Quoted string literal
  if (
    (trimmed.startsWith('"') && trimmed.endsWith('"')) ||
    (trimmed.startsWith("'") && trimmed.endsWith("'"))
  ) {
    return trimmed.slice(1, -1);
  }

  // Numeric literal
  if (/^-?\d+(\.\d+)?$/.test(trimmed)) {
    return Number(trimmed);
  }

  const parts = trimmed.split('.');
  let current = ctx;
  for (const part of parts) {
    if (current === null || current === undefined) return undefined;
    if (typeof current !== 'object') return undefined;
    current = current[part];
  }
  return current;
}

function evaluateAtom(ctx, expr) {
  const trimmed = expr.trim();
  if (!trimmed) return '';

  // Support simple ternary: `a == b ? x : y` or `a != b ? x : y`
  const ternaryMatch = trimmed.match(/^(.+?)\s*(==|!=)\s*(.+?)\s*\?\s*(.+?)\s*:\s*(.+)$/);
  if (ternaryMatch) {
    const [, leftRaw, op, rightRaw, trueRaw, falseRaw] = ternaryMatch;
    const leftVal = lookupPath(ctx, leftRaw);
    const rightVal = lookupPath(ctx, rightRaw);
    const equal = String(leftVal ?? '') === String(rightVal ?? '');
    const pick = (op === '==' ? equal : !equal) ? trueRaw : falseRaw;
    return evaluateAtom(ctx, pick);
  }

  // Fallback chain: `a || b || c`
  const alternatives = trimmed.split('||');
  for (const alt of alternatives) {
    const val = lookupPath(ctx, alt);
    if (val !== undefined && val !== null && val !== '') {
      if (typeof val === 'object') {
        return JSON.stringify(val);
      }
      return String(val);
    }
  }
  return '';
}

export function renderTemplate(templateStr, ctx) {
  if (!templateStr) return '';
  return String(templateStr).replace(/\{\{([\s\S]*?)\}\}/g, (_, expr) => {
    return evaluateAtom(ctx, expr);
  }).trim();
}

export function normalizePriority(raw, fallback = 'normal') {
  const val = String(raw || '').trim().toLowerCase();
  if (!val) return fallback;
  if (['urgent', 'critical', 'fatal', 'emergency', 'firing', 'p0', '4', 'max'].includes(val)) {
    return 'urgent';
  }
  if (['high', 'warning', 'warn', 'error', 'err', 'important', 'p1', '3'].includes(val)) {
    return 'high';
  }
  if (['low', 'silent', 'info', 'debug', 'resolved', 'ok', 'p3', '1', 'min'].includes(val)) {
    return 'low';
  }
  if (['normal', 'default', 'medium', 'p2', '2'].includes(val)) {
    return 'normal';
  }
  return fallback;
}

export function parseIncomingBody(rawBody, contentType = '') {
  const ct = String(contentType || '').toLowerCase();
  const trimmed = String(rawBody || '').trim();
  if (!trimmed) return {};

  if (ct.includes('application/json') || trimmed.startsWith('{') || trimmed.startsWith('[')) {
    try {
      const parsed = JSON.parse(trimmed);
      return parsed && typeof parsed === 'object' ? parsed : { value: parsed };
    } catch {
      return { text: trimmed };
    }
  }

  if (ct.includes('application/x-www-form-urlencoded')) {
    const params = new URLSearchParams(trimmed);
    const obj = {};
    for (const [k, v] of params.entries()) {
      obj[k] = v;
    }
    return obj;
  }

  return { text: trimmed };
}

export function extractByRegex(regexPattern, text) {
  if (!regexPattern || !text) return '';
  try {
    const re = new RegExp(regexPattern, 'i');
    const match = String(text).match(re);
    if (!match) return '';
    // Return first non-empty capturing group, otherwise whole match
    for (let i = 1; i < match.length; i++) {
      if (match[i]) return match[i].trim();
    }
    return match[0].trim();
  } catch {
    return '';
  }
}

export function sanitizeActionUrl(url) {
  const s = String(url || '').trim();
  if (!s) return '';
  if (/^https?:\/\//i.test(s)) return s;
  return '';
}

export function applyWebhookTemplate({ channel, template, headers, query, rawBody }) {
  const contentType = headers['content-type'] || headers['Content-Type'] || '';
  const payload = parseIncomingBody(rawBody, contentType);

  const normalizedHeaders = {};
  for (const [k, v] of Object.entries(headers || {})) {
    normalizedHeaders[k.toLowerCase()] = Array.isArray(v) ? v.join(', ') : String(v);
  }

  const ctx = {
    payload,
    headers: normalizedHeaders,
    query: query || {},
    rawBody: rawBody || '',
    channel: {
      id: channel?.id || '',
      name: channel?.name || 'Webhook',
      default_priority: channel?.default_priority || 'normal'
    }
  };

  const tpl = template || {
    title_template: '{{payload.title || payload.text || payload.subject || query.title || query.text || channel.name}}',
    body_template: '{{payload.body || payload.desp || payload.short || payload.message || payload.content || payload.text || query.body || query.desp || query.short || rawBody}}',
    priority_template: '{{headers.x-hookbell-priority || payload.priority || query.priority || channel.default_priority}}',
    url_template: '{{payload.url || payload.link || payload.html_url || query.url}}',
    copy_template: '{{payload.code || payload.otp || payload.copy || query.copy}}',
    copy_regex: '(?:验证码|校验码|动态码|code|otp)[^0-9A-Za-z]{0,6}([0-9]{4,8})'
  };

  let title = renderTemplate(tpl.title_template, ctx);
  if (!title) title = channel?.name || 'Webhook 通知';

  let body = renderTemplate(tpl.body_template, ctx);
  if (!body) {
    body = rawBody ? rawBody.slice(0, 500) : '(空消息内容)';
  }

  const rawPriority = renderTemplate(tpl.priority_template, ctx);
  const priority = normalizePriority(rawPriority, channel?.default_priority || 'normal');

  const actionUrl = sanitizeActionUrl(renderTemplate(tpl.url_template, ctx));

  let copyText = renderTemplate(tpl.copy_template, ctx);
  if (!copyText && tpl.copy_regex) {
    copyText = extractByRegex(tpl.copy_regex, `${title}\n${body}\n${rawBody}`);
  }

  return {
    parsed_title: title.slice(0, 200),
    parsed_body: body.slice(0, 4000),
    priority,
    action_url: actionUrl.slice(0, 1000),
    copy_text: copyText.slice(0, 200)
  };
}
