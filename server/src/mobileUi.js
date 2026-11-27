import crypto from 'node:crypto';

export const UI_VERSION = '3.0.0';

let cachedBundle = null;

export function getMobileUiBundle() {
  if (!cachedBundle) {
    const html = renderMobileUiHtml();
    const buf = Buffer.from(html, 'utf8');
    const sha256 = crypto.createHash('sha256').update(buf).digest('hex');
    cachedBundle = {
      ui_version: UI_VERSION,
      sha256,
      size: buf.length,
      html
    };
  }
  return cachedBundle;
}

export function renderMobileUiHtml() {
  return `<!DOCTYPE html>
<html lang="zh-CN">
<head>
<meta charset="UTF-8" />
<meta name="viewport" content="width=device-width,initial-scale=1,maximum-scale=1,user-scalable=no,viewport-fit=cover" />
<meta name="color-scheme" content="light dark" />
<title>瑞通知</title>
<style>
:root {
  --bg: #F2F2F7;
  --card: #FFFFFF;
  --fill: #E5E5EA;
  --label: #000000;
  --sub: #6E6E73;
  --ter: #AEAEB2;
  --sep: rgba(60, 60, 67, 0.16);
  --blue: #007AFF;
  --green: #34C759;
  --orange: #FF9500;
  --red: #FF3B30;
  --indigo: #5856D6;
  --purple: #AF52DE;
  --pink: #FF2D55;
  --teal: #30B0C7;
  --bubble-in: #FFFFFF;
  --safe-top: env(safe-area-inset-top, 0px);
  --safe-bottom: env(safe-area-inset-bottom, 0px);
  --tab-h: 58px;
}
@media (prefers-color-scheme: dark) {
  :root {
    --bg: #000000;
    --card: #1C1C1E;
    --fill: #2C2C2E;
    --label: #FFFFFF;
    --sub: #98989F;
    --ter: #636366;
    --sep: rgba(84, 84, 88, 0.45);
    --blue: #0A84FF;
    --green: #30D158;
    --orange: #FF9F0A;
    --red: #FF453A;
    --indigo: #5E5CE6;
    --purple: #BF5AF2;
    --pink: #FF375F;
    --teal: #40C8E0;
    --bubble-in: #1C1C1E;
  }
}
* { box-sizing: border-box; -webkit-tap-highlight-color: transparent; }
html, body {
  margin: 0; padding: 0; height: 100%; width: 100%;
  background: var(--bg); color: var(--label);
  font-family: -apple-system, BlinkMacSystemFont, "SF Pro Text", "PingFang SC", "Helvetica Neue", sans-serif;
  font-size: 15px; line-height: 1.45; overflow: hidden;
  overscroll-behavior: none;
}
#app {
  display: flex; flex-direction: column; height: 100%; width: 100%;
  max-width: 720px; margin: 0 auto; background: var(--bg); position: relative;
}
@media (min-width: 740px) {
  body { background: color-mix(in srgb, var(--bg) 88%, var(--label) 12%); }
  #app { box-shadow: 0 0 40px rgba(0,0,0,0.12); }
}

/* Header */
.topbar {
  padding-top: calc(var(--safe-top) + 4px);
  background: var(--bg);
  flex-shrink: 0;
  z-index: 10;
}
.topbar-row {
  height: 40px; padding: 0 16px;
  display: flex; align-items: center; justify-content: space-between;
}
.large-title {
  font-size: 30px; font-weight: 700; letter-spacing: -0.5px;
  padding: 2px 16px 8px; margin: 0;
}
.status-pill {
  display: inline-flex; align-items: center; gap: 6px;
  padding: 4px 10px; border-radius: 999px; font-size: 12px; font-weight: 600;
}
.status-dot { width: 7px; height: 7px; border-radius: 50%; }
.top-actions { display: flex; align-items: center; gap: 14px; }
.text-btn {
  background: none; border: none; color: var(--blue); font-size: 15px;
  font-weight: 500; padding: 4px 2px; cursor: pointer; display: inline-flex; align-items: center; gap: 3px;
}
.text-btn.danger { color: var(--red); }
.text-btn.bold { font-weight: 600; }

/* Main scroll area */
.content {
  flex: 1; overflow-y: auto; -webkit-overflow-scrolling: touch;
  padding: 4px 16px calc(var(--tab-h) + var(--safe-bottom) + 20px);
}
.hidden { display: none !important; }

/* Bottom Tab Bar */
.tabbar {
  position: fixed; bottom: 0; left: 50%; transform: translateX(-50%);
  width: 100%; max-width: 720px;
  background: color-mix(in srgb, var(--card) 92%, transparent);
  backdrop-filter: blur(18px); -webkit-backdrop-filter: blur(18px);
  border-top: 0.5px solid var(--sep);
  padding: 6px 4px calc(var(--safe-bottom) + 6px);
  display: grid; grid-template-columns: repeat(5, 1fr); z-index: 20;
}
.tab-item {
  background: none; border: none; color: var(--sub); cursor: pointer;
  display: flex; flex-direction: column; align-items: center; justify-content: center;
  gap: 2px; padding: 2px 0; position: relative; font-size: 10.5px; font-weight: 500;
}
.tab-item.active { color: var(--blue); font-weight: 600; }
.tab-item svg { width: 22px; height: 22px; }
.tab-badge {
  position: absolute; top: -1px; left: calc(50% + 7px);
  background: var(--red); color: #fff; font-size: 10px; font-weight: 700;
  min-width: 16px; height: 16px; border-radius: 999px; padding: 0 4px;
  display: inline-flex; align-items: center; justify-content: center;
}
.tab-dot {
  position: absolute; top: 1px; left: calc(50% + 10px);
  width: 7px; height: 7px; border-radius: 50%; background: var(--red);
}

/* iOS Components */
.sec-head {
  font-size: 12.5px; font-weight: 500; color: var(--sub);
  padding: 12px 12px 6px; display: flex; justify-content: space-between; align-items: center;
}
.card {
  background: var(--card); border-radius: 13px; overflow: hidden; margin-bottom: 12px;
}
.divider { height: 0.5px; background: var(--sep); margin-left: 16px; }
.divider.full { margin-left: 0; }
.divider.indent { margin-left: 60px; }

.search-wrap {
  background: color-mix(in srgb, var(--fill) 78%, transparent);
  border-radius: 10px; height: 36px; padding: 0 10px;
  display: flex; align-items: center; gap: 6px; margin-bottom: 10px;
}
.search-wrap input {
  flex: 1; background: none; border: none; outline: none;
  color: var(--label); font-size: 15px;
}
.seg {
  background: color-mix(in srgb, var(--fill) 78%, transparent);
  border-radius: 9px; padding: 2px; display: flex; margin-bottom: 12px;
}
.seg button {
  flex: 1; border: none; background: none; color: var(--label);
  font-size: 13.5px; font-weight: 500; height: 30px; border-radius: 7px; cursor: pointer;
}
.seg button.active {
  background: var(--card); font-weight: 600;
  box-shadow: 0 1px 3px rgba(0,0,0,0.08);
}

/* Rows & Forms */
.row-item {
  display: flex; align-items: center; gap: 12px;
  padding: 12px 16px; cursor: pointer;
}
.row-item:active { background: color-mix(in srgb, var(--fill) 45%, transparent); }
.form-row {
  display: flex; align-items: center; padding: 12px 16px; gap: 10px;
}
.form-row label { width: 76px; flex-shrink: 0; font-size: 15px; color: var(--label); }
.form-row input, .form-row select, .form-row textarea {
  flex: 1; background: none; border: none; outline: none;
  color: var(--label); font-size: 15px; font-family: inherit; min-width: 0;
}
.form-row input::placeholder { color: var(--ter); }

.btn-primary {
  width: 100%; height: 46px; border-radius: 12px; border: none;
  background: var(--blue); color: #fff; font-size: 15.5px; font-weight: 600;
  cursor: pointer; display: inline-flex; align-items: center; justify-content: center; gap: 6px;
}
.btn-primary:active { opacity: 0.85; }
.btn-sec {
  width: 100%; height: 44px; border-radius: 11px; border: none;
  background: color-mix(in srgb, var(--fill) 78%, transparent);
  color: var(--blue); font-size: 15px; font-weight: 500; cursor: pointer;
}
.btn-sec.danger { color: var(--red); }

.icon-tile {
  width: 30px; height: 30px; border-radius: 7px; flex-shrink: 0;
  display: inline-flex; align-items: center; justify-content: center; color: #fff; font-size: 16px;
}
.avatar {
  width: 44px; height: 44px; border-radius: 50%; flex-shrink: 0;
  display: inline-flex; align-items: center; justify-content: center;
  color: #fff; font-weight: 700; font-size: 18px;
}
.avatar.sm { width: 34px; height: 34px; font-size: 15px; }
.chevron { color: var(--ter); font-size: 18px; line-height: 1; }

/* iOS Switch */
.ios-switch { position: relative; width: 50px; height: 30px; flex-shrink: 0; }
.ios-switch input { opacity: 0; width: 0; height: 0; }
.ios-slider {
  position: absolute; inset: 0; border-radius: 999px; background: var(--fill);
  transition: 0.2s; cursor: pointer;
}
.ios-slider:before {
  content: ""; position: absolute; width: 26px; height: 26px; left: 2px; top: 2px;
  border-radius: 50%; background: #fff; box-shadow: 0 1px 3px rgba(0,0,0,0.25); transition: 0.2s;
}
.ios-switch input:checked + .ios-slider { background: var(--green); }
.ios-switch input:checked + .ios-slider:before { transform: translateX(20px); }

/* Badges & Mono */
.pill {
  display: inline-flex; align-items: center; padding: 2px 7px;
  border-radius: 999px; font-size: 11px; font-weight: 600;
}
.p-urgent { background: rgba(255,59,48,0.16); color: var(--red); }
.p-high { background: rgba(255,149,0,0.16); color: var(--orange); }
.p-normal { background: rgba(0,122,255,0.14); color: var(--blue); }
.p-low { background: rgba(142,142,147,0.18); color: var(--sub); }
.mono-box {
  background: var(--bg); border-radius: 9px; padding: 9px 11px;
  font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace;
  font-size: 11.5px; word-break: break-all; cursor: pointer;
}
.action-strip {
  display: flex; border-top: 0.5px solid var(--sep); height: 42px;
}
.action-strip button {
  flex: 1; background: none; border: none; border-right: 0.5px solid var(--sep);
  color: var(--blue); font-size: 13px; font-weight: 500; cursor: pointer;
}
.action-strip button:last-child { border-right: none; }
.action-strip button.orange { color: var(--orange); }
.action-strip button.red { color: var(--red); }

/* Progress Bar */
.prog-track { height: 6px; border-radius: 999px; background: var(--fill); overflow: hidden; }
.prog-fill { height: 100%; border-radius: 999px; transition: width 0.3s; }

/* Chat Screen Overlay */
#chatView {
  position: fixed; inset: 0; max-width: 720px; margin: 0 auto;
  background: var(--bg); z-index: 40; display: flex; flex-direction: column;
}
.chat-head {
  padding: calc(var(--safe-top) + 6px) 12px 10px;
  background: color-mix(in srgb, var(--card) 92%, transparent);
  backdrop-filter: blur(18px); border-bottom: 0.5px solid var(--sep);
  display: flex; align-items: center; justify-content: space-between; gap: 8px;
}
.chat-body {
  flex: 1; overflow-y: auto; -webkit-overflow-scrolling: touch;
  padding: 12px 14px calc(var(--safe-bottom) + 20px);
  display: flex; flex-direction: column; gap: 10px;
}
.bubble-card {
  background: var(--bubble-in); border-radius: 16px; padding: 12px 14px;
  max-width: 92%; align-self: flex-start;
  box-shadow: 0 1px 2px rgba(0,0,0,0.04);
}
.bubble-time {
  text-align: center; font-size: 11.5px; color: var(--sub); margin: 4px 0;
}
.bubble-actions {
  display: flex; flex-wrap: wrap; gap: 8px; margin-top: 9px;
}
.chip-btn {
  border: none; border-radius: 8px; padding: 6px 10px; font-size: 12.5px; font-weight: 600;
  cursor: pointer; background: rgba(0,122,255,0.13); color: var(--blue);
}
.chip-btn.green { background: rgba(52,199,89,0.15); color: var(--green); }
.chip-btn.red { background: rgba(255,59,48,0.14); color: var(--red); }

/* Modal */
.modal-mask {
  position: fixed; inset: 0; background: rgba(0,0,0,0.45);
  z-index: 60; display: flex; align-items: center; justify-content: center; padding: 20px;
}
.modal-box {
  background: var(--card); border-radius: 16px; width: 100%; max-width: 380px;
  max-height: 82vh; overflow-y: auto; padding: 18px;
}
.modal-title { font-size: 17px; font-weight: 700; margin: 0 0 10px; }
.modal-foot { display: flex; justify-content: flex-end; gap: 8px; margin-top: 14px; }

/* Toast */
#toast {
  position: fixed; left: 50%; bottom: calc(var(--tab-h) + var(--safe-bottom) + 18px);
  transform: translate(-50%, 14px); opacity: 0; pointer-events: none;
  background: rgba(28, 28, 30, 0.94); color: #fff; font-size: 13.5px; font-weight: 500;
  padding: 9px 16px; border-radius: 12px; z-index: 90; transition: 0.2s; max-width: 88vw; text-align: center;
}
#toast.show { opacity: 1; transform: translate(-50%, 0); }

.empty-box {
  text-align: center; padding: 48px 20px; color: var(--sub);
}
</style>
</head>
<body>
<div id="app">
  <div class="topbar">
    <div class="topbar-row">
      <div id="statusPill" class="status-pill" style="background:rgba(142,142,147,0.15);color:var(--sub);">
        <span id="statusDot" class="status-dot" style="background:var(--sub);"></span>
        <span id="statusLabel">离线</span>
      </div>
      <div id="topActions" class="top-actions"></div>
    </div>
    <h1 id="pageTitle" class="large-title">瑞通知</h1>
  </div>

  <div id="content" class="content"></div>

  <nav class="tabbar">
    <button class="tab-item active" data-tab="0" onclick="switchTab(0)">
      <svg viewBox="0 0 24 24" fill="currentColor"><path d="M20 2H4c-1.1 0-2 .9-2 2v18l4-4h14c1.1 0 2-.9 2-2V4c0-1.1-.9-2-2-2z"/></svg>
      <span>消息</span>
      <span id="badgeUnread" class="tab-badge hidden">0</span>
    </button>
    <button class="tab-item" data-tab="1" onclick="switchTab(1)">
      <svg viewBox="0 0 24 24" fill="currentColor"><path d="M20 13H4c-.55 0-1 .45-1 1v6c0 .55.45 1 1 1h16c.55 0 1-.45 1-1v-6c0-.55-.45-1-1-1zM7 19c-1.1 0-2-.9-2-2s.9-2 2-2 2 .9 2 2-.9 2-2 2zM20 3H4c-.55 0-1 .45-1 1v6c0 .55.45 1 1 1h16c.55 0 1-.45 1-1V4c0-.55-.45-1-1-1zM7 9c-1.1 0-2-.9-2-2s.9-2 2-2 2 .9 2 2-.9 2-2 2z"/></svg>
      <span>监控</span>
    </button>
    <button class="tab-item" data-tab="2" onclick="switchTab(2)">
      <svg viewBox="0 0 24 24" fill="currentColor"><path d="M19.35 10.04A7.49 7.49 0 0 0 12 4C9.11 4 6.6 5.64 5.35 8.04A5.994 5.994 0 0 0 0 14c0 3.31 2.69 6 6 6h13c2.76 0 5-2.24 5-5 0-2.64-2.05-4.78-4.65-4.96z"/></svg>
      <span>网盘</span>
    </button>
    <button class="tab-item" data-tab="3" onclick="switchTab(3)">
      <svg viewBox="0 0 24 24" fill="currentColor"><path d="M3 3h8v8H3zm10 0h8v8h-8zM3 13h8v8H3zm10 0h8v8h-8z"/></svg>
      <span>服务</span>
    </button>
    <button class="tab-item" data-tab="4" onclick="switchTab(4)">
      <svg viewBox="0 0 24 24" fill="currentColor"><path d="M19.14 12.94c.04-.31.06-.63.06-.94s-.02-.63-.06-.94l2.03-1.58a.49.49 0 0 0 .12-.61l-1.92-3.32a.49.49 0 0 0-.59-.22l-2.39.96a7.03 7.03 0 0 0-1.62-.94l-.36-2.54a.484.484 0 0 0-.48-.41h-3.84c-.24 0-.43.17-.47.41l-.36 2.54c-.59.24-1.13.57-1.62.94l-2.39-.96a.49.49 0 0 0-.59.22L2.74 8.87a.48.48 0 0 0 .12.61l2.03 1.58c-.04.31-.06.63-.06.94s.02.63.06.94l-2.03 1.58a.49.49 0 0 0-.12.61l1.92 3.32c.12.22.37.29.59.22l2.39-.96c.5.38 1.03.7 1.62.94l.36 2.54c.05.24.24.41.48.41h3.84c.24 0 .44-.17.47-.41l.36-2.54c.59-.24 1.13-.56 1.62-.94l2.39.96c.22.08.47 0 .59-.22l1.92-3.32a.49.49 0 0 0-.12-.61l-2.01-1.58zM12 15.6A3.6 3.6 0 1 1 12 8.4a3.6 3.6 0 0 1 0 7.2z"/></svg>
      <span>设置</span>
      <span id="dotUpdate" class="tab-dot hidden"></span>
    </button>
  </nav>
</div>

<div id="chatView" class="hidden"></div>
<div id="modalRoot"></div>
<div id="toast"></div>

<script>
const UI_VERSION = ${JSON.stringify(UI_VERSION)};
const isNative = typeof window.RuiBridge !== 'undefined';

const S = {
  tab: 0,
  svcSubTab: 0,
  editingContacts: false,
  contactFilter: 'all',
  searchQuery: '',
  activeChannelId: null,
  // Auth / config
  serverUrl: '',
  defaultServerUrl: '',
  hasBuiltinServer: false,
  token: '',
  deviceName: 'WebConsole',
  bgEnabled: true,
  username: '',
  displayName: '',
  userRole: '',
  komariUrl: '',
  openListUrl: '',
  openListUsername: '',
  openListPassword: '',
  appVersionName: '',
  uiVersion: UI_VERSION,
  connState: 'DISCONNECTED',
  statusDetail: '未连接',
  // Auth form
  authMode: 0,
  showCustomServer: false,
  showAdvServer: false,
  // Data
  channels: [],
  templates: [],
  messages: [],
  channelPrefs: {},
  unreadCount: 0,
  // Monitor
  komariServers: [],
  komariLoading: false,
  komariError: '',
  komariTimer: null,
  // OpenList
  olPath: '/',
  olItems: [],
  olLoading: false,
  olError: '',
  // Browser WS
  ws: null,
  modalOpen: false
};

const AVATAR_COLORS = ['#007AFF','#34C759','#FF9500','#AF52DE','#FF2D55','#5856D6','#30B0C7'];
function hashColor(str) {
  let h = 0;
  for (let i = 0; i < str.length; i++) h = ((h << 5) - h + str.charCodeAt(i)) | 0;
  return AVATAR_COLORS[Math.abs(h) % AVATAR_COLORS.length];
}
function esc(s) {
  return String(s ?? '').replace(/[&<>"']/g, c => ({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
}
function fmtTime(ts) {
  if (!ts) return '';
  const d = new Date(ts), now = new Date();
  const sameDay = d.toDateString() === now.toDateString();
  const hh = String(d.getHours()).padStart(2,'0'), mm = String(d.getMinutes()).padStart(2,'0');
  if (sameDay) return hh + ':' + mm;
  return (d.getMonth()+1) + '/' + d.getDate() + ' ' + hh + ':' + mm;
}
function fmtBytes(b) {
  const n = Number(b || 0);
  if (n < 1024) return n + ' B';
  if (n < 1048576) return (n/1024).toFixed(1) + ' KB';
  if (n < 1073741824) return (n/1048576).toFixed(1) + ' MB';
  return (n/1073741824).toFixed(2) + ' GB';
}
function fmtSpeed(b) { return fmtBytes(b) + '/s'; }
function fmtUptime(sec) {
  const s = Math.max(0, Number(sec || 0));
  const d = Math.floor(s / 86400), h = Math.floor((s % 86400) / 3600), m = Math.floor((s % 3600) / 60);
  if (d > 0) return d + '天 ' + h + '小时';
  if (h > 0) return h + '小时 ' + m + '分';
  return m + '分钟';
}
function toast(msg) {
  const el = document.getElementById('toast');
  el.textContent = msg;
  el.classList.add('show');
  clearTimeout(toast._t);
  toast._t = setTimeout(() => el.classList.remove('show'), 2400);
}
function copyText(text, label) {
  if (isNative) {
    window.RuiBridge.copyText(String(text || ''), label || '已复制');
    return;
  }
  if (navigator.clipboard) {
    navigator.clipboard.writeText(String(text || '')).then(() => toast(label || '已复制')).catch(() => prompt('请复制：', text));
  } else {
    prompt('请复制：', text);
  }
}
function openUrl(url, mime) {
  if (!url) return;
  if (isNative) {
    window.RuiBridge.openExternalUrl(url, mime || '');
  } else {
    window.open(url, '_blank', 'noopener');
  }
}
function baseApiUrl() {
  const u = (S.serverUrl || S.defaultServerUrl || (location.protocol.startsWith('http') ? location.origin : '')).trim().replace(/\/+$/, '');
  return u;
}
async function api(path, opts = {}) {
  const base = opts.baseUrl || baseApiUrl();
  if (!base) throw new Error('未配置服务器地址');
  const headers = { 'Content-Type': 'application/json', 'Accept': 'application/json', ...(opts.headers || {}) };
  if (!opts.noAuth && S.token) headers['Authorization'] = 'Bearer ' + S.token;
  const res = await fetch(base + path, { ...opts, headers });
  const text = await res.text();
  let data = {};
  try { data = text ? JSON.parse(text) : {}; } catch {}
  if (!res.ok) throw new Error(data.error || ('请求失败 (' + res.status + ')'));
  return data;
}

function isConfigured() {
  return Boolean(S.token && baseApiUrl());
}

function persistNativeSession() {
  if (isNative) {
    window.RuiBridge.saveSession(JSON.stringify({
      serverUrl: baseApiUrl(),
      apiToken: S.token,
      deviceName: S.deviceName,
      backgroundServiceEnabled: S.bgEnabled,
      username: S.username,
      displayName: S.displayName,
      userRole: S.userRole,
      komariUrl: S.komariUrl,
      openListUrl: S.openListUrl,
      openListUsername: S.openListUsername,
      openListPassword: S.openListPassword,
      channelPrefs: S.channelPrefs
    }));
  } else {
    localStorage.setItem('hookbell_token', S.token);
  }
}

// Native -> WebView Callbacks
window.__ruiOnMessage = function(msg) {
  if (!msg || !msg.id) return;
  if (!S.messages.some(m => m.id === msg.id)) {
    const viewing = S.activeChannelId && msgChKey(msg) === S.activeChannelId;
    if (viewing) {
      msg.is_read = true;
      api('/api/messages/' + msg.id + '/read', { method: 'POST', body: JSON.stringify({ is_read: true }) }).catch(() => {});
    }
    S.messages.unshift(msg);
    S.unreadCount = S.messages.filter(m => !m.is_read).length;
    updateBadges();
    if (S.activeChannelId) renderChatView();
    else if (S.tab === 0) render();
  }
};
window.__ruiOnStatus = function(state, detail) {
  S.connState = state || 'DISCONNECTED';
  S.statusDetail = detail || '';
  renderStatusPill();
  if (S.tab === 4 && !S.modalOpen) render();
};
window.__ruiOpenMessage = function(msgId) {
  const found = S.messages.find(m => m.id === Number(msgId));
  if (found) openChat(msgChKey(found));
  else refreshAll().then(() => {
    const f2 = S.messages.find(m => m.id === Number(msgId));
    if (f2) openChat(msgChKey(f2));
  });
};
window.__ruiOnApkUpdate = function(hasUpdate) {
  document.getElementById('dotUpdate').classList.toggle('hidden', !hasUpdate);
};
window.__ruiHandleBack = function() {
  if (S.modalOpen) { closeModal(); return true; }
  if (S.activeChannelId) { closeChat(); return true; }
  if (S.tab === 2 && S.olPath !== '/') { navOpenListUp(); return true; }
  if (S.tab !== 0 && isConfigured()) { switchTab(0); return true; }
  return false;
};

function renderStatusPill() {
  const pill = document.getElementById('statusPill');
  const dot = document.getElementById('statusDot');
  const lbl = document.getElementById('statusLabel');
  const map = {
    CONNECTED: ['在线', 'var(--green)', 'rgba(52,199,89,0.14)'],
    CONNECTING: ['连接中', 'var(--orange)', 'rgba(255,149,0,0.14)'],
    ERROR: ['重连中', 'var(--red)', 'rgba(255,59,48,0.14)'],
    DISCONNECTED: ['离线', 'var(--sub)', 'rgba(142,142,147,0.15)']
  };
  const [text, color, bg] = map[S.connState] || map.DISCONNECTED;
  pill.style.background = bg; pill.style.color = color;
  dot.style.background = color; lbl.textContent = text;
}
function updateBadges() {
  const b = document.getElementById('badgeUnread');
  if (S.unreadCount > 0) {
    b.textContent = S.unreadCount > 99 ? '99+' : String(S.unreadCount);
    b.classList.remove('hidden');
  } else {
    b.classList.add('hidden');
  }
}

function connectBrowserWs() {
  if (isNative) return;
  if (S.ws) { try { S.ws.close(); } catch {} }
  if (!isConfigured()) { S.connState = 'DISCONNECTED'; S.statusDetail = '未登录'; renderStatusPill(); return; }
  const b = baseApiUrl();
  const wsUrl = b.replace(/^http/, 'ws') + '/ws?token=' + encodeURIComponent(S.token) + '&device=WebConsole';
  S.connState = 'CONNECTING'; S.statusDetail = '连接中...'; renderStatusPill();
  const ws = new WebSocket(wsUrl);
  S.ws = ws;
  ws.onopen = () => { S.connState = 'CONNECTED'; S.statusDetail = '实时推送在线'; renderStatusPill(); };
  ws.onclose = () => {
    S.connState = 'ERROR'; S.statusDetail = '连接断开，重连中...'; renderStatusPill();
    if (S.token) setTimeout(connectBrowserWs, 3500);
  };
  ws.onmessage = (ev) => {
    try {
      const env = JSON.parse(ev.data);
      if (env.type === 'webhook' && env.data) {
        window.__ruiOnMessage(env.data);
        toast('🔔 ' + (env.data.parsed_title || '收到新通知'));
      }
    } catch {}
  };
}

async function refreshAll() {
  if (!isConfigured()) return;
  try {
    const [meRes, msgRes, chRes, tplRes] = await Promise.all([
      api('/api/me').catch(() => null),
      api('/api/messages?limit=200'),
      api('/api/channels'),
      api('/api/templates')
    ]);
    if (meRes && meRes.data) {
      const u = meRes.data;
      S.username = u.username || S.username;
      S.displayName = u.display_name || S.displayName;
      S.userRole = u.role || S.userRole;
      const st = u.settings || {};
      if (st.komari_url) S.komariUrl = st.komari_url;
      if (st.openlist_url) S.openListUrl = st.openlist_url;
      if (st.openlist_username) S.openListUsername = st.openlist_username;
      if (st.openlist_password) S.openListPassword = st.openlist_password;
      if (st.channel_prefs && typeof st.channel_prefs === 'object') {
        S.channelPrefs = { ...st.channel_prefs, ...S.channelPrefs };
      }
      persistNativeSession();
    }
    S.messages = msgRes.items || [];
    S.unreadCount = S.messages.filter(m => !m.is_read).length;
    S.channels = chRes.items || [];
    S.templates = tplRes.items || [];
    updateBadges();
    render();
    if (S.activeChannelId) renderChatView();
  } catch (e) {
    toast('同步失败: ' + e.message);
  }
}

function msgChKey(m) {
  return (m.channel_id && String(m.channel_id).trim()) ? m.channel_id : ('_name_' + (m.channel_name || 'default'));
}
function priRank(p) { return ({ urgent:4, high:3, normal:2, low:1 })[(p||'normal').toLowerCase()] || 2; }
function buildContacts() {
  const grouped = {};
  for (const m of S.messages) {
    const k = msgChKey(m);
    (grouped[k] = grouped[k] || []).push(m);
  }
  const seen = new Set();
  const out = [];
  const make = (cid, name, ch, msgs) => {
    msgs.sort((a,b) => (b.created_at||0) - (a.created_at||0));
    const latest = msgs[0] || null;
    const unread = msgs.filter(m => !m.is_read);
    const highest = unread.length
      ? unread.reduce((a,b) => priRank(b.priority) > priRank(a.priority) ? b : a).priority
      : (latest ? latest.priority : (ch?.default_priority || 'normal'));
    const pref = S.channelPrefs[cid] || {};
    return {
      cid, name: name || '未命名服务', ch, latest, unreadCount: unread.length,
      highest, lastAt: latest?.created_at || ch?.created_at || 0,
      pinned: Boolean(pref.pinned), muted: Boolean(pref.muted), emoji: pref.customEmoji || ''
    };
  };
  for (const ch of S.channels) {
    seen.add(ch.id);
    out.push(make(ch.id, ch.name, ch, grouped[ch.id] || []));
  }
  for (const [cid, msgs] of Object.entries(grouped)) {
    if (!seen.has(cid)) out.push(make(cid, msgs[0]?.channel_name || '历史服务', null, msgs));
  }
  out.sort((a,b) => (b.pinned - a.pinned) || (b.lastAt - a.lastAt) || a.name.localeCompare(b.name));
  return out;
}

function switchTab(idx) {
  S.tab = idx;
  if (idx !== 0) S.editingContacts = false;
  clearInterval(S.komariTimer); S.komariTimer = null;
  document.querySelectorAll('.tab-item').forEach(el => el.classList.toggle('active', Number(el.dataset.tab) === idx));
  render();
  if (idx === 1 && isConfigured()) {
    refreshKomari(false);
    S.komariTimer = setInterval(() => { if (S.tab === 1 && !document.hidden) refreshKomari(true); }, 6000);
  }
  if (idx === 2 && isConfigured() && S.olItems.length === 0) {
    loadOpenList(S.olPath, false);
  }
}

function render() {
  const titles = ['瑞通知', '服务监控', 'OpenList', 'Webhook', '设置'];
  document.getElementById('pageTitle').textContent = titles[S.tab] || '瑞通知';
  renderTopActions();
  const box = document.getElementById('content');
  if (S.tab === 0) box.innerHTML = renderContactsTab();
  else if (S.tab === 1) box.innerHTML = renderMonitorTab();
  else if (S.tab === 2) box.innerHTML = renderOpenListTab();
  else if (S.tab === 3) box.innerHTML = renderServicesTab();
  else box.innerHTML = renderSettingsTab();
}

function renderTopActions() {
  const act = document.getElementById('topActions');
  if (!isConfigured()) { act.innerHTML = ''; return; }
  if (S.tab === 0) {
    const hasContacts = S.channels.length > 0 || S.messages.length > 0;
    act.innerHTML =
      (hasContacts ? '<button class="text-btn ' + (S.editingContacts ? 'bold' : '') + '" onclick="toggleEditContacts()">' + (S.editingContacts ? '完成' : '编辑') + '</button>' : '') +
      (S.editingContacts ? '<button class="text-btn danger" onclick="confirmClearAll()">清空全部</button>' : '') +
      (!S.editingContacts && S.unreadCount > 0 ? '<button class="text-btn" onclick="markAllRead()">全部已读</button>' : '') +
      (!S.editingContacts ? '<button class="text-btn" onclick="refreshAll()">刷新</button>' : '');
  } else if (S.tab === 1) {
    act.innerHTML = '<button class="text-btn" onclick="refreshKomari(false)">刷新</button>';
  } else if (S.tab === 2) {
    act.innerHTML =
      '<button class="text-btn" onclick="openMkdirModal()">+ 新建</button>' +
      '<button class="text-btn" onclick="loadOpenList(S.olPath, true)">刷新</button>';
  } else if (S.tab === 3) {
    act.innerHTML = '<button class="text-btn" onclick="' + (S.svcSubTab === 0 ? 'openCreateChannelModal()' : 'openCreateTplModal()') + '">+ ' + (S.svcSubTab === 0 ? '新建通道' : '新建模板') + '</button>';
  } else {
    act.innerHTML = '';
  }
}

// --- TAB 0: CONTACTS ---
function renderContactsTab() {
  if (!isConfigured()) {
    return '<div class="empty-box"><div style="font-size:38px;margin-bottom:8px;">🔔</div><div style="font-size:16px;font-weight:600;color:var(--label);margin-bottom:6px;">欢迎使用瑞通知</div><div style="margin-bottom:16px;">请先登录或注册账号以同步你的专属推送通道</div><button class="btn-primary" style="max-width:200px;" onclick="switchTab(4)">去登录 / 注册</button></div>';
  }
  const q = S.searchQuery.trim().toLowerCase();
  const all = buildContacts().filter(c => {
    if (S.contactFilter === 'unread' && c.unreadCount === 0) return false;
    if (S.contactFilter === 'urgent' && c.highest !== 'urgent' && c.highest !== 'high') return false;
    if (q) {
      const hay = (c.name + ' ' + (c.latest?.parsed_title||'') + ' ' + (c.latest?.parsed_body||'')).toLowerCase();
      if (!hay.includes(q)) return false;
    }
    return true;
  });
  const pinned = all.filter(c => c.pinned);
  const normal = all.filter(c => !c.pinned);

  const renderGroup = (list) => '<div class="card">' + list.map((c, idx) => {
    const col = hashColor(c.cid + c.name);
    const av = c.emoji || (c.name.trim()[0] || '瑞').toUpperCase();
    const preview = c.latest ? ((c.latest.parsed_title ? '【' + c.latest.parsed_title + '】' : '') + (c.latest.parsed_body || '')) : '暂无消息，点击查看或发送测试';
    return (idx > 0 ? '<div class="divider indent"></div>' : '') +
      '<div class="row-item" onclick="' + (S.editingContacts ? '' : 'openChat(' + JSON.stringify(c.cid) + ')') + '">' +
        '<div class="avatar" style="background:' + col + ';">' + esc(av) + '</div>' +
        '<div style="flex:1;min-width:0;">' +
          '<div style="display:flex;justify-content:space-between;align-items:center;gap:6px;">' +
            '<div style="font-weight:600;font-size:15.5px;white-space:nowrap;overflow:hidden;text-overflow:ellipsis;">' + esc(c.name) + (c.muted ? ' 🔕' : '') + '</div>' +
            '<div style="font-size:12px;color:var(--sub);flex-shrink:0;">' + fmtTime(c.lastAt) + '</div>' +
          '</div>' +
          '<div style="display:flex;justify-content:space-between;align-items:center;gap:8px;margin-top:2px;">' +
            '<div style="font-size:13.5px;color:var(--sub);white-space:nowrap;overflow:hidden;text-overflow:ellipsis;">' + esc(preview) + '</div>' +
            (c.unreadCount > 0 && !S.editingContacts ? '<span class="pill" style="background:var(--red);color:#fff;flex-shrink:0;">' + c.unreadCount + '</span>' : '') +
          '</div>' +
        '</div>' +
        (S.editingContacts ? '<div style="display:flex;gap:6px;flex-shrink:0;">' +
          '<button class="chip-btn" onclick="event.stopPropagation();confirmClearChannel(' + JSON.stringify(c.cid) + ',' + JSON.stringify(c.name) + ')">清空</button>' +
          (c.ch ? '<button class="chip-btn red" onclick="event.stopPropagation();confirmDeleteChannel(' + JSON.stringify(c.ch.id) + ',' + JSON.stringify(c.name) + ')">删除</button>' : '') +
        '</div>' : '<span class="chevron">›</span>') +
      '</div>';
  }).join('') + '</div>';

  return '<div class="search-wrap"><span style="color:var(--sub);">🔍</span><input placeholder="搜索服务或消息..." value="' + esc(S.searchQuery) + '" oninput="S.searchQuery=this.value;render();" />' +
    (S.searchQuery ? '<button class="text-btn" style="color:var(--sub);" onclick="S.searchQuery=\\'\\';render();">✕</button>' : '') + '</div>' +
    '<div class="seg">' +
      '<button class="' + (S.contactFilter==='all'?'active':'') + '" onclick="S.contactFilter=\\'all\\';render();">全部</button>' +
      '<button class="' + (S.contactFilter==='unread'?'active':'') + '" onclick="S.contactFilter=\\'unread\\';render();">未读</button>' +
      '<button class="' + (S.contactFilter==='urgent'?'active':'') + '" onclick="S.contactFilter=\\'urgent\\';render();">重要/紧急</button>' +
    '</div>' +
    (all.length === 0 ? '<div class="empty-box">暂无匹配的消息会话<br><br><button class="btn-sec" style="max-width:180px;" onclick="switchTab(3)">查看我的专属链接</button></div>' :
      (pinned.length ? '<div class="sec-head">置顶服务</div>' + renderGroup(pinned) : '') +
      (normal.length ? '<div class="sec-head">' + (pinned.length ? '其他服务' : '全部服务') + '</div>' + renderGroup(normal) : '')
    );
}
function toggleEditContacts() { S.editingContacts = !S.editingContacts; render(); }

// --- CHAT VIEW ---
function openChat(cid) {
  S.activeChannelId = cid;
  if (isNative) window.RuiBridge.clearChannelNotification(cid);
  const unread = S.messages.filter(m => msgChKey(m) === cid && !m.is_read);
  for (const m of unread) {
    m.is_read = true;
    api('/api/messages/' + m.id + '/read', { method: 'POST', body: JSON.stringify({ is_read: true }) }).catch(() => {});
  }
  S.unreadCount = S.messages.filter(m => !m.is_read).length;
  updateBadges();
  renderChatView();
}
function closeChat() {
  S.activeChannelId = null;
  document.getElementById('chatView').classList.add('hidden');
  render();
}
function renderChatView() {
  const cid = S.activeChannelId;
  if (!cid) return;
  const view = document.getElementById('chatView');
  view.classList.remove('hidden');
  const ch = S.channels.find(c => c.id === cid) || null;
  const msgs = S.messages.filter(m => msgChKey(m) === cid).slice().sort((a,b) => (a.created_at||0) - (b.created_at||0));
  const title = ch ? ch.name : (msgs[0]?.channel_name || '服务消息');
  const pref = S.channelPrefs[cid] || {};

  view.innerHTML =
    '<div class="chat-head">' +
      '<button class="text-btn" onclick="closeChat()">‹ 返回</button>' +
      '<div style="font-weight:700;font-size:16px;overflow:hidden;text-overflow:ellipsis;white-space:nowrap;">' + esc(title) + '</div>' +
      '<div style="display:flex;gap:8px;">' +
        '<button class="text-btn" onclick="togglePref(' + JSON.stringify(cid) + ',\\'pinned\\')">' + (pref.pinned ? '取消置顶' : '置顶') + '</button>' +
        '<button class="text-btn" onclick="togglePref(' + JSON.stringify(cid) + ',\\'muted\\')">' + (pref.muted ? '恢复提醒' : '免打扰') + '</button>' +
        '<button class="text-btn danger" onclick="confirmClearChannel(' + JSON.stringify(cid) + ',' + JSON.stringify(title) + ')">清空</button>' +
      '</div>' +
    '</div>' +
    '<div id="chatScroll" class="chat-body">' +
      (msgs.length === 0 ? '<div class="empty-box">暂无消息记录' + (ch ? '<br><br><button class="btn-sec" style="max-width:160px;" onclick="sendTestCh(' + JSON.stringify(ch.id) + ')">发送测试推送</button>' : '') + '</div>' :
        msgs.map(m =>
          '<div class="bubble-time">' + fmtTime(m.created_at) + '</div>' +
          '<div class="bubble-card">' +
            '<div style="display:flex;align-items:center;gap:6px;margin-bottom:4px;">' +
              '<span class="pill p-' + esc(m.priority||'normal') + '">' + esc(m.priority||'normal') + '</span>' +
              '<strong style="font-size:15.5px;">' + esc(m.parsed_title || title) + '</strong>' +
            '</div>' +
            '<div style="white-space:pre-wrap;word-break:break-word;font-size:14.5px;">' + esc(m.parsed_body || m.raw_body || '') + '</div>' +
            '<div class="bubble-actions">' +
              (m.copy_text ? '<button class="chip-btn green" onclick="copyText(' + JSON.stringify(m.copy_text) + ',\\'已复制: ' + esc(m.copy_text) + '\\')">复制 ' + esc(m.copy_text) + '</button>' : '') +
              (m.action_url ? '<button class="chip-btn" onclick="openUrl(' + JSON.stringify(m.action_url) + ')">打开链接</button>' : '') +
              '<button class="chip-btn" onclick="showRawMsg(' + m.id + ')">详情</button>' +
              '<button class="chip-btn red" onclick="confirmDeleteMsg(' + m.id + ')">删除</button>' +
            '</div>' +
          '</div>'
        ).join('')
      ) +
    '</div>';
  const sc = document.getElementById('chatScroll');
  if (sc) sc.scrollTop = sc.scrollHeight;
}

async function togglePref(cid, key) {
  const prev = S.channelPrefs[cid] || { pinned: false, muted: false, customEmoji: '' };
  S.channelPrefs[cid] = { ...prev, [key]: !prev[key] };
  persistNativeSession();
  if (S.activeChannelId) renderChatView(); else render();
  try {
    await api('/api/me', { method: 'PATCH', body: JSON.stringify({ channel_prefs: S.channelPrefs }) });
    toast(key === 'pinned' ? (S.channelPrefs[cid].pinned ? '已置顶并同步云端' : '已取消置顶') : (S.channelPrefs[cid].muted ? '已设为免打扰' : '已恢复通知'));
  } catch {}
}

// --- TAB 1: KOMARI MONITOR ---
async function refreshKomari(silent) {
  if (!isConfigured()) return;
  if (!silent) { S.komariLoading = true; S.komariError = ''; render(); }
  try {
    const res = await api('/api/proxy/komari');
    S.komariServers = res.servers || [];
    if (res.komari_url) S.komariUrl = res.komari_url;
    S.komariLoading = false; S.komariError = '';
  } catch (e) {
    S.komariLoading = false;
    S.komariError = e.message;
  }
  if (S.tab === 1) render();
}
function renderMonitorTab() {
  if (!isConfigured()) return '<div class="empty-box">请先登录账号<br><br><button class="btn-primary" style="max-width:180px;" onclick="switchTab(4)">去登录</button></div>';
  if (!S.komariUrl && !S.komariServers.length && !S.komariLoading) {
    return '<div class="empty-box"><div style="font-size:34px;margin-bottom:8px;">🖥️</div><div style="font-weight:600;color:var(--label);margin-bottom:6px;">尚未配置 Komari 监控</div><div style="margin-bottom:14px;">可在「设置 → 服务监控与 OpenList」填入监控地址</div><button class="btn-primary" style="max-width:180px;" onclick="switchTab(4)">前往配置</button></div>';
  }
  if (S.komariLoading && !S.komariServers.length) return '<div class="empty-box">正在获取服务器实时状态...</div>';
  if (S.komariError && !S.komariServers.length) {
    return '<div class="empty-box">获取失败：' + esc(S.komariError) + '<br><br><button class="btn-sec" style="max-width:160px;" onclick="refreshKomari(false)">重试</button></div>';
  }
  const online = S.komariServers.filter(s => s.online).length;
  const totalUp = S.komariServers.reduce((a,s) => a + (s.online ? (s.net_up||0) : 0), 0);
  const totalDown = S.komariServers.reduce((a,s) => a + (s.online ? (s.net_down||0) : 0), 0);

  const summary = '<div class="card" style="padding:14px 16px;">' +
    '<div style="display:flex;justify-content:space-between;align-items:center;">' +
      '<div><div style="font-size:12.5px;color:var(--sub);">在线节点</div><div style="font-size:24px;font-weight:700;">' + online + ' <span style="font-size:14px;color:var(--sub);font-weight:500;">/ ' + S.komariServers.length + '</span></div></div>' +
      '<div style="text-align:right;font-size:12.5px;color:var(--sub);">' +
        '<div>↑ ' + fmtSpeed(totalUp) + '</div><div>↓ ' + fmtSpeed(totalDown) + '</div>' +
      '</div>' +
    '</div>' +
    (S.komariUrl ? '<div style="margin-top:10px;"><button class="btn-sec" style="height:36px;font-size:13.5px;" onclick="openUrl(' + JSON.stringify(S.komariUrl) + ')">打开网页版监控面板</button></div>' : '') +
  '</div>';

  const bar = (label, pct, detail, color) => {
    const p = Math.max(0, Math.min(100, Number(pct||0)));
    return '<div style="margin-top:8px;">' +
      '<div style="display:flex;justify-content:space-between;font-size:12px;margin-bottom:3px;"><span>' + label + '</span><span style="color:var(--sub);">' + detail + ' (' + p.toFixed(1) + '%)</span></div>' +
      '<div class="prog-track"><div class="prog-fill" style="width:' + p + '%;background:' + color + ';"></div></div>' +
    '</div>';
  };

  return summary + S.komariServers.map(s => {
    const memPct = s.mem_total > 0 ? (s.mem_used / s.mem_total * 100) : 0;
    const diskPct = s.disk_total > 0 ? (s.disk_used / s.disk_total * 100) : 0;
    return '<div class="card" style="padding:14px 16px;">' +
      '<div style="display:flex;justify-content:space-between;align-items:center;">' +
        '<div style="font-weight:600;font-size:16px;">' + esc((s.region ? s.region + ' ' : '') + s.name) + '</div>' +
        '<span class="pill" style="background:' + (s.online ? 'rgba(52,199,89,0.15);color:var(--green)' : 'rgba(255,59,48,0.15);color:var(--red)') + ';">' + (s.online ? '在线' : '离线') + '</span>' +
      '</div>' +
      '<div style="font-size:12px;color:var(--sub);margin-top:2px;">' + esc(s.os || s.arch || '') + (s.online ? ' · 运行 ' + fmtUptime(s.uptime) + ' · 负载 ' + Number(s.load1||0).toFixed(2) : '') + '</div>' +
      bar('CPU', s.cpu, (s.cpu_cores ? s.cpu_cores + ' 核' : ''), s.cpu > 85 ? 'var(--red)' : 'var(--blue)') +
      bar('内存', memPct, fmtBytes(s.mem_used) + ' / ' + fmtBytes(s.mem_total), memPct > 85 ? 'var(--red)' : 'var(--green)') +
      bar('硬盘', diskPct, fmtBytes(s.disk_used) + ' / ' + fmtBytes(s.disk_total), diskPct > 85 ? 'var(--orange)' : 'var(--indigo)') +
      '<div style="display:flex;justify-content:space-between;font-size:12px;color:var(--sub);margin-top:10px;padding-top:8px;border-top:0.5px solid var(--sep);">' +
        '<span>实时 ↑ ' + fmtSpeed(s.net_up) + ' · ↓ ' + fmtSpeed(s.net_down) + '</span>' +
        '<span>总计 ↑' + fmtBytes(s.total_up) + ' ↓' + fmtBytes(s.total_down) + '</span>' +
      '</div>' +
    '</div>';
  }).join('');
}

// --- TAB 2: OPENLIST ---
async function loadOpenList(path, refresh) {
  if (!isConfigured()) return;
  S.olPath = path || '/';
  S.olLoading = true; S.olError = '';
  if (S.tab === 2) render();
  try {
    const res = await api('/api/proxy/openlist', {
      method: 'POST',
      body: JSON.stringify({ action: 'list', path: S.olPath, refresh: Boolean(refresh) })
    });
    S.olItems = (res.items || []).slice().sort((a,b) => (b.is_dir - a.is_dir) || a.name.localeCompare(b.name));
    if (res.openlist_url) S.openListUrl = res.openlist_url;
    S.olLoading = false; S.olError = '';
  } catch (e) {
    S.olLoading = false; S.olError = e.message;
  }
  if (S.tab === 2) render();
}
function navOpenListUp() {
  if (S.olPath === '/') return;
  const parts = S.olPath.split('/').filter(Boolean);
  parts.pop();
  loadOpenList('/' + parts.join('/'), false);
}
function fileVisual(item) {
  if (item.is_dir) return ['📁', 'var(--blue)'];
  const ext = (item.name.split('.').pop() || '').toLowerCase();
  if (['mp4','mkv','mov','avi','webm','m4v','flv','ts'].includes(ext)) return ['🎬', 'var(--purple)'];
  if (['mp3','flac','wav','aac','ogg','m4a'].includes(ext)) return ['🎵', 'var(--pink)'];
  if (['jpg','jpeg','png','webp','gif','bmp','heic'].includes(ext)) return ['🖼️', 'var(--green)'];
  if (['zip','rar','7z','tar','gz'].includes(ext)) return ['📦', 'var(--orange)'];
  return ['📄', 'var(--sub)'];
}
function guessMime(name) {
  const ext = (name.split('.').pop() || '').toLowerCase();
  if (['mp4','mkv','mov','avi','webm','m4v','flv','ts'].includes(ext)) return 'video/*';
  if (['mp3','flac','wav','aac','ogg','m4a'].includes(ext)) return 'audio/*';
  if (['jpg','jpeg','png','webp','gif','bmp','heic'].includes(ext)) return 'image/*';
  if (ext === 'pdf') return 'application/pdf';
  return '*/*';
}
async function openOlItem(idx) {
  const item = S.olItems[idx];
  if (!item) return;
  const fullPath = (S.olPath === '/' ? '' : S.olPath) + '/' + item.name;
  if (item.is_dir) { loadOpenList(fullPath, false); return; }
  toast('正在解析文件直链...');
  try {
    const res = await api('/api/proxy/openlist', {
      method: 'POST',
      body: JSON.stringify({ action: 'get', path: fullPath })
    });
    const f = res.data || {};
    const rawUrl = f.raw_url || '';
    const davUrl = (S.openListUrl || '').replace(/\/+$/, '') + '/dav' + encodeURI(fullPath);
    const mime = guessMime(item.name);
    openModal(
      '<div class="modal-title">' + esc(item.name) + '</div>' +
      '<div style="font-size:13px;color:var(--sub);margin-bottom:14px;">大小：' + fmtBytes(f.size || item.size) + ' · 路径：' + esc(fullPath) + '</div>' +
      '<div style="display:flex;flex-direction:column;gap:8px;">' +
        (rawUrl ? '<button class="btn-primary" onclick="closeModal();openUrl(' + JSON.stringify(rawUrl) + ',' + JSON.stringify(mime) + ')">▶ 播放 / 打开文件</button>' : '') +
        (rawUrl ? '<button class="btn-sec" onclick="closeModal();copyText(' + JSON.stringify(rawUrl) + ',\\'直链地址已复制\\')">复制直链地址</button>' : '') +
        '<button class="btn-sec" onclick="closeModal();copyText(' + JSON.stringify(davUrl) + ',\\'WebDAV 路径已复制\\')">复制 WebDAV 路径</button>' +
      '</div>' +
      '<div class="modal-foot"><button class="text-btn" onclick="closeModal()">关闭</button></div>'
    );
  } catch (e) {
    toast('解析失败: ' + e.message);
  }
}
function renderOpenListTab() {
  if (!isConfigured()) return '<div class="empty-box">请先登录账号<br><br><button class="btn-primary" style="max-width:180px;" onclick="switchTab(4)">去登录</button></div>';
  if (!S.openListUrl && !S.olItems.length && !S.olLoading) {
    return '<div class="empty-box"><div style="font-size:34px;margin-bottom:8px;">☁️</div><div style="font-weight:600;color:var(--label);margin-bottom:6px;">尚未配置 OpenList 网盘</div><div style="margin-bottom:14px;">可在「设置 → 服务监控与 OpenList」填入网盘地址和账号</div><button class="btn-primary" style="max-width:180px;" onclick="switchTab(4)">前往配置</button></div>';
  }
  const bar = '<div class="card" style="padding:10px 14px;display:flex;align-items:center;justify-content:space-between;gap:8px;">' +
    '<div style="display:flex;align-items:center;gap:8px;min-width:0;">' +
      (S.olPath !== '/' ? '<button class="text-btn" onclick="navOpenListUp()">‹ 上级</button>' : '') +
      '<span style="font-size:13.5px;font-weight:600;overflow:hidden;text-overflow:ellipsis;white-space:nowrap;">' + esc(S.olPath) + '</span>' +
    '</div>' +
    '<div style="display:flex;gap:10px;flex-shrink:0;">' +
      (S.openListUrl ? '<button class="text-btn" style="font-size:13px;" onclick="showWebDavInfo()">WebDAV</button><button class="text-btn" style="font-size:13px;" onclick="openUrl(' + JSON.stringify(S.openListUrl) + ')">网页</button>' : '') +
    '</div>' +
  '</div>';

  if (S.olLoading) return bar + '<div class="empty-box">正在加载网盘目录...</div>';
  if (S.olError) return bar + '<div class="empty-box">加载失败：' + esc(S.olError) + '<br><br><button class="btn-sec" style="max-width:160px;" onclick="loadOpenList(S.olPath,true)">重试</button></div>';
  if (!S.olItems.length) return bar + '<div class="empty-box">当前目录为空</div>';

  return bar + '<div class="card">' + S.olItems.map((it, idx) => {
    const [ico, col] = fileVisual(it);
    return (idx > 0 ? '<div class="divider indent"></div>' : '') +
      '<div class="row-item" onclick="openOlItem(' + idx + ')">' +
        '<div class="icon-tile" style="background:' + col + ';width:36px;height:36px;border-radius:9px;">' + ico + '</div>' +
        '<div style="flex:1;min-width:0;">' +
          '<div style="font-size:15px;font-weight:500;overflow:hidden;text-overflow:ellipsis;white-space:nowrap;">' + esc(it.name) + '</div>' +
          '<div style="font-size:12px;color:var(--sub);">' + (it.is_dir ? '文件夹' : fmtBytes(it.size)) + (it.modified ? ' · ' + esc(String(it.modified).slice(0,10)) : '') + '</div>' +
        '</div>' +
        '<span class="chevron">›</span>' +
      '</div>';
  }).join('') + '</div>';
}
function showWebDavInfo() {
  const dav = (S.openListUrl || '').replace(/\/+$/, '') + '/dav/';
  openModal(
    '<div class="modal-title">WebDAV 挂载信息</div>' +
    '<div class="mono-box" onclick="copyText(' + JSON.stringify(dav) + ',\\'WebDAV 地址已复制\\')">' + esc(dav) + '</div>' +
    '<div style="font-size:13px;color:var(--sub);margin-top:8px;">账号：' + esc(S.openListUsername || 'admin') + '（密码与 OpenList 登录密码一致）</div>' +
    '<div class="modal-foot"><button class="text-btn" onclick="copyText(' + JSON.stringify(dav) + ',\\'已复制\\');closeModal()">复制地址</button><button class="text-btn" onclick="closeModal()">关闭</button></div>'
  );
}
function openMkdirModal() {
  openModal(
    '<div class="modal-title">新建文件夹</div>' +
    '<div class="card" style="background:var(--bg);margin:0;"><div class="form-row"><label>名称</label><input id="mkdirName" placeholder="输入文件夹名称" /></div></div>' +
    '<div class="modal-foot"><button class="text-btn" style="color:var(--sub);" onclick="closeModal()">取消</button><button class="text-btn bold" onclick="doMkdir()">创建</button></div>'
  );
}
async function doMkdir() {
  const name = (document.getElementById('mkdirName')?.value || '').trim();
  if (!name) return toast('请输入文件夹名称');
  const target = (S.olPath === '/' ? '' : S.olPath) + '/' + name;
  closeModal();
  try {
    await api('/api/proxy/openlist', { method: 'POST', body: JSON.stringify({ action: 'mkdir', path: target }) });
    toast('文件夹已创建');
    loadOpenList(S.olPath, true);
  } catch (e) { toast('创建失败: ' + e.message); }
}

// --- TAB 3: SERVICES (CHANNELS + TEMPLATES) ---
function renderServicesTab() {
  if (!isConfigured()) return '<div class="empty-box">请先登录账号获取你的专属推送链接<br><br><button class="btn-primary" style="max-width:180px;" onclick="switchTab(4)">去登录 / 注册</button></div>';
  const seg = '<div class="seg">' +
    '<button class="' + (S.svcSubTab===0?'active':'') + '" onclick="S.svcSubTab=0;render();">Webhook 通道 (' + S.channels.length + ')</button>' +
    '<button class="' + (S.svcSubTab===1?'active':'') + '" onclick="S.svcSubTab=1;render();">解析模板 (' + S.templates.length + ')</button>' +
  '</div>';

  if (S.svcSubTab === 0) {
    if (!S.channels.length) return seg + '<div class="empty-box">暂无通道<br><br><button class="btn-primary" style="max-width:160px;" onclick="openCreateChannelModal()">新建通道</button></div>';
    return seg + S.channels.map(ch => {
      const scUrl = ch.serverchan_url || (baseApiUrl() + '/' + ch.channel_key + '.send');
      const curl = 'curl -X POST "' + ch.webhook_url + '" -H "Content-Type: application/json"' + (ch.secret ? ' -H "X-HookBell-Token: ' + ch.secret + '"' : '') + ' -d \'{"title":"测试提醒","body":"验证码 849201","priority":"high"}\'';
      return '<div class="card">' +
        '<div style="padding:14px 15px 12px;">' +
          '<div style="display:flex;align-items:center;gap:10px;">' +
            '<div class="avatar sm" style="background:' + hashColor(ch.id + ch.name) + ';">' + esc((ch.name[0]||'通').toUpperCase()) + '</div>' +
            '<div style="flex:1;min-width:0;">' +
              '<div style="display:flex;align-items:center;gap:8px;"><strong style="font-size:16px;">' + esc(ch.name) + '</strong><span class="pill p-' + esc(ch.default_priority) + '">' + esc(ch.default_priority) + '</span></div>' +
              '<div style="font-size:12px;color:var(--sub);">' + esc(ch.template_name || '智能默认') + ' · ' + (ch.message_count || 0) + ' 条' + (ch.secret ? ' · 密钥校验' : '') + '</div>' +
            '</div>' +
          '</div>' +
          '<div class="mono-box" style="margin-top:10px;" onclick="copyText(' + JSON.stringify(ch.webhook_url) + ',\\'专属 Webhook 链接已复制\\')">' +
            '<div style="font-family:inherit;font-size:11px;color:var(--sub);margin-bottom:2px;">专属 Webhook 链接（点击复制）</div>' + esc(ch.webhook_url) +
          '</div>' +
          '<div class="mono-box" style="margin-top:6px;color:var(--blue);" onclick="copyText(' + JSON.stringify(scUrl) + ',\\'专属 Server酱 链接已复制\\')">' +
            '<div style="font-family:inherit;font-size:11px;color:var(--sub);margin-bottom:2px;">Server酱 兼容链接（点击复制）</div>' + esc(scUrl) +
          '</div>' +
        '</div>' +
        '<div class="action-strip">' +
          '<button onclick="copyText(' + JSON.stringify(ch.webhook_url) + ',\\'URL 已复制\\')">复制 URL</button>' +
          '<button onclick="copyText(' + JSON.stringify(curl) + ',\\'curl 命令已复制\\')">curl</button>' +
          '<button onclick="sendTestCh(' + JSON.stringify(ch.id) + ')">测试</button>' +
          '<button class="orange" onclick="confirmRotateCh(' + JSON.stringify(ch.id) + ',' + JSON.stringify(ch.name) + ')">重置</button>' +
          '<button class="red" onclick="confirmDeleteChannel(' + JSON.stringify(ch.id) + ',' + JSON.stringify(ch.name) + ')">删除</button>' +
        '</div>' +
      '</div>';
    }).join('');
  }

  return seg + S.templates.map(t =>
    '<div class="card" style="padding:13px 15px;">' +
      '<div style="display:flex;justify-content:space-between;align-items:center;">' +
        '<div><strong>' + esc(t.name) + '</strong>' + (t.is_builtin ? ' <span class="pill p-normal">内置</span>' : '') + '</div>' +
        (!t.is_builtin ? '<button class="text-btn danger" style="font-size:13px;" onclick="confirmDeleteTpl(' + JSON.stringify(t.id) + ',' + JSON.stringify(t.name) + ')">删除</button>' : '') +
      '</div>' +
      (t.description ? '<div style="font-size:12.5px;color:var(--sub);margin-top:4px;">' + esc(t.description) + '</div>' : '') +
    '</div>'
  ).join('');
}

// --- TAB 4: SETTINGS ---
function renderSettingsTab() {
  let html = '';
  if (!isConfigured()) {
    const showSrv = S.showCustomServer || !S.hasBuiltinServer;
    html += '<div class="sec-head">账号登录 / 注册</div>' +
      '<div class="seg">' +
        '<button class="' + (S.authMode===0?'active':'') + '" onclick="S.authMode=0;render();">账号登录</button>' +
        '<button class="' + (S.authMode===1?'active':'') + '" onclick="S.authMode=1;render();">注册账号</button>' +
        '<button class="' + (S.authMode===2?'active':'') + '" onclick="S.authMode=2;render();">Token</button>' +
      '</div>' +
      '<div class="card">' +
        (showSrv ? '<div class="form-row"><label>服务器</label><input id="fServer" value="' + esc(S.serverUrl === S.defaultServerUrl ? '' : S.serverUrl) + '" placeholder="' + (S.hasBuiltinServer ? '留空使用默认云节点' : 'https://hook.yourdomain.com') + '" /></div><div class="divider"></div>' : '') +
        (S.authMode === 0 ?
          '<div class="form-row"><label>用户名</label><input id="fUser" placeholder="输入账号用户名" /></div><div class="divider"></div>' +
          '<div class="form-row"><label>密码</label><input id="fPass" type="password" placeholder="输入登录密码" /></div>'
        : S.authMode === 1 ?
          '<div class="form-row"><label>用户名</label><input id="fUser" placeholder="3~32位字母/数字/下划线" /></div><div class="divider"></div>' +
          '<div class="form-row"><label>昵称</label><input id="fDisplay" placeholder="显示名称（可选）" /></div><div class="divider"></div>' +
          '<div class="form-row"><label>密码</label><input id="fPass" type="password" placeholder="至少 6 位登录密码" /></div>'
        : '<div class="form-row"><label>Token</label><input id="fToken" placeholder="hb_... 或 hbu_..." /></div>'
        ) +
        '<div class="divider"></div><div class="form-row"><label>设备名</label><input id="fDevice" value="' + esc(S.deviceName) + '" placeholder="Android Phone" /></div>' +
      '</div>' +
      '<button class="btn-primary" onclick="submitAuth()">' + (S.authMode===0 ? '登录并同步云端数据' : S.authMode===1 ? '注册并生成专属推送链接' : '使用 Token 连接') + '</button>' +
      '<div style="display:flex;justify-content:space-between;align-items:center;padding:8px 4px;font-size:12px;color:var(--sub);">' +
        '<span>每个账号独立隔离，数据保存在云端。</span>' +
        (S.hasBuiltinServer ? '<button class="text-btn" style="font-size:12px;" onclick="S.showCustomServer=!S.showCustomServer;render();">' + (S.showCustomServer ? '使用默认节点' : '自定义服务器') + '</button>' : '') +
      '</div>';
  } else {
    const title = S.displayName || S.username || '瑞通知账号';
    const masked = S.token.length > 10 ? (S.token.slice(0,8) + '••••' + S.token.slice(-4)) : '••••••';
    const isDefaultSrv = S.hasBuiltinServer && baseApiUrl() === S.defaultServerUrl;
    html += '<div class="sec-head">当前账号</div><div class="card">' +
      '<div class="row-item" onclick="openEditProfileModal()">' +
        '<div class="avatar" style="background:var(--blue);width:50px;height:50px;font-size:21px;">' + esc((title[0]||'瑞').toUpperCase()) + '</div>' +
        '<div style="flex:1;min-width:0;">' +
          '<div style="display:flex;align-items:center;gap:8px;"><strong style="font-size:18px;">' + esc(title) + '</strong><span class="pill ' + (S.userRole==='admin'?'p-high':'p-normal') + '">' + (S.userRole==='admin'?'管理员':'用户') + '</span></div>' +
          '<div style="font-size:12.5px;color:var(--sub);margin-top:2px;">' + (S.username ? '@' + esc(S.username) + ' · ' : '') + '数据已保存在服务器</div>' +
        '</div><span class="chevron">›</span>' +
      '</div><div class="divider"></div>' +
      '<div class="row-item" style="cursor:default;">' +
        '<div style="flex:1;"><div style="font-size:14.5px;font-weight:500;">' + esc(S.statusDetail || '实时推送') + '</div><div style="font-size:12px;color:var(--sub);">' + (isDefaultSrv ? '瑞通知官方云节点' : '自定义中继服务器') + '</div></div>' +
        '<button class="text-btn" style="font-size:13px;" onclick="S.showAdvServer=!S.showAdvServer;render();">' + (S.showAdvServer ? '收起' : '连接配置') + '</button>' +
      '</div><div class="divider"></div>' +
      '<div class="row-item" onclick="copyText(S.token,\\'个人 Token 已复制\\')">' +
        '<div style="width:82px;font-size:14.5px;">个人 Token</div>' +
        '<div style="flex:1;font-family:monospace;font-size:12.5px;color:var(--sub);">' + esc(masked) + '</div>' +
        '<span style="color:var(--blue);font-size:13px;">复制</span>' +
      '</div><div class="divider"></div>' +
      '<div class="row-item" onclick="confirmLogout()">' +
        '<div class="icon-tile" style="background:var(--red);">↪</div>' +
        '<div style="flex:1;color:var(--red);font-weight:500;">退出登录 / 切换账号</div>' +
        '<span class="chevron">›</span>' +
      '</div>' +
    '</div>';

    if (S.showAdvServer) {
      html += '<div class="sec-head">高级连接配置</div><div class="card">' +
        '<div class="form-row"><label>服务器</label><input id="advServer" value="' + esc(isDefaultSrv ? '' : S.serverUrl) + '" placeholder="留空使用默认云节点" /></div><div class="divider"></div>' +
        '<div class="form-row"><label>设备名</label><input id="advDevice" value="' + esc(S.deviceName) + '" /></div>' +
      '</div><button class="btn-sec" onclick="saveAdvConn()">保存并重连</button>';
    }

    html += '<div class="sec-head"><span>服务监控与 OpenList（云端同步）</span><button class="text-btn" style="font-size:12.5px;" onclick="refreshAll().then(()=>toast(\\'已从服务器同步\\'))">从服务器同步</button></div>' +
      '<div class="card">' +
        '<div class="form-row"><label>监控地址</label><input id="sKomari" value="' + esc(S.komariUrl) + '" placeholder="https://...:8444" /></div><div class="divider"></div>' +
        '<div class="form-row"><label>网盘地址</label><input id="sOlUrl" value="' + esc(S.openListUrl) + '" placeholder="http://...:5244" /></div><div class="divider"></div>' +
        '<div class="form-row"><label>网盘账号</label><input id="sOlUser" value="' + esc(S.openListUsername) + '" placeholder="admin" /></div><div class="divider"></div>' +
        '<div class="form-row"><label>网盘密码</label><input id="sOlPass" type="password" value="' + esc(S.openListPassword) + '" placeholder="OpenList 密码" /></div>' +
      '</div><button class="btn-sec" onclick="saveExtServices()">保存并同步到服务器</button>';
  }

  if (isNative) {
    html += '<div class="sec-head">后台保活与系统通知</div><div class="card">' +
      '<div class="row-item" style="cursor:default;">' +
        '<div class="icon-tile" style="background:var(--green);">🔔</div>' +
        '<div style="flex:1;"><div>前台常驻实时推送</div><div style="font-size:12px;color:var(--sub);">熄屏/后台保持长连接秒级提醒</div></div>' +
        '<label class="ios-switch"><input type="checkbox" ' + (S.bgEnabled?'checked':'') + ' onchange="toggleBgService(this.checked)" /><span class="ios-slider"></span></label>' +
      '</div><div class="divider indent"></div>' +
      '<div class="row-item" onclick="window.RuiBridge.openBatterySettings()">' +
        '<div class="icon-tile" style="background:var(--orange);">⚡</div>' +
        '<div style="flex:1;">忽略电池优化（推荐）</div><span class="chevron">›</span>' +
      '</div><div class="divider indent"></div>' +
      '<div class="row-item" onclick="window.RuiBridge.openNotificationSettings()">' +
        '<div class="icon-tile" style="background:var(--red);">🎛️</div>' +
        '<div style="flex:1;">通知铃声与悬浮弹窗</div><span class="chevron">›</span>' +
      '</div>' +
    '</div>';
  }

  html += '<div class="sec-head">关于与热更新</div><div class="card">' +
    (isNative ? '<div class="row-item" onclick="window.RuiBridge.checkUiUpdate()">' +
      '<div class="icon-tile" style="background:var(--teal);">✨</div>' +
      '<div style="flex:1;"><div>检查前端热更新</div><div style="font-size:12px;color:var(--sub);">打开 App 自动拉取最新页面 · UI v' + esc(S.uiVersion) + '</div></div><span class="chevron">›</span>' +
    '</div><div class="divider indent"></div>' +
    '<div class="row-item" onclick="window.RuiBridge.checkApkUpdate()">' +
      '<div class="icon-tile" style="background:var(--blue);">⬇️</div>' +
      '<div style="flex:1;">检查 App 内核更新</div><div style="font-size:13.5px;color:var(--sub);">v' + esc(S.appVersionName || '3.0.0') + '</div><span class="chevron">›</span>' +
    '</div>' : '<div class="row-item" style="cursor:default;"><div class="icon-tile" style="background:var(--indigo);">ℹ️</div><div style="flex:1;">瑞通知 Web 控制台</div><div style="font-size:13.5px;color:var(--sub);">UI v' + esc(UI_VERSION) + '</div></div>') +
  '</div>';

  return html;
}

// --- Actions & Modals ---
async function submitAuth() {
  const srvInput = document.getElementById('fServer')?.value?.trim() || '';
  const targetUrl = (srvInput || S.defaultServerUrl || (location.protocol.startsWith('http') ? location.origin : '')).replace(/\/+$/, '');
  const dev = (document.getElementById('fDevice')?.value || S.deviceName || 'Android').trim();
  if (!targetUrl) return toast('请先设置服务器地址');
  try {
    if (S.authMode === 0) {
      const username = (document.getElementById('fUser')?.value || '').trim();
      const password = document.getElementById('fPass')?.value || '';
      if (!username || !password) return toast('请输入用户名和密码');
      const res = await api('/api/auth/login', { baseUrl: targetUrl, noAuth: true, method: 'POST', body: JSON.stringify({ username, password }) });
      S.serverUrl = targetUrl; S.token = res.token; S.deviceName = dev;
      S.username = res.user?.username || username; S.displayName = res.user?.display_name || username; S.userRole = res.user?.role || 'user';
      const st = res.user?.settings || {};
      S.komariUrl = st.komari_url || ''; S.openListUrl = st.openlist_url || ''; S.openListUsername = st.openlist_username || ''; S.openListPassword = st.openlist_password || '';
      S.channelPrefs = st.channel_prefs || {};
      persistNativeSession();
      connectBrowserWs();
      await refreshAll();
      toast('登录成功，已同步云端数据');
      switchTab(0);
    } else if (S.authMode === 1) {
      const username = (document.getElementById('fUser')?.value || '').trim();
      const display_name = (document.getElementById('fDisplay')?.value || '').trim();
      const password = document.getElementById('fPass')?.value || '';
      if (!username || !password) return toast('请输入用户名和密码');
      const res = await api('/api/auth/register', { baseUrl: targetUrl, noAuth: true, method: 'POST', body: JSON.stringify({ username, display_name, password }) });
      S.serverUrl = targetUrl; S.token = res.token; S.deviceName = dev;
      S.username = res.user?.username || username; S.displayName = res.user?.display_name || display_name || username; S.userRole = res.user?.role || 'user';
      S.komariUrl = ''; S.openListUrl = ''; S.openListUsername = ''; S.openListPassword = ''; S.channelPrefs = {};
      persistNativeSession();
      connectBrowserWs();
      await refreshAll();
      toast('注册成功！已生成你的专属推送链接');
      switchTab(3);
    } else {
      const tk = (document.getElementById('fToken')?.value || '').trim();
      if (!tk) return toast('请输入 Token');
      S.serverUrl = targetUrl; S.token = tk; S.deviceName = dev;
      await api('/api/info');
      persistNativeSession();
      connectBrowserWs();
      await refreshAll();
      toast('连接成功');
      switchTab(0);
    }
  } catch (e) {
    toast(e.message);
  }
}

function saveAdvConn() {
  const srv = (document.getElementById('advServer')?.value || '').trim();
  const dev = (document.getElementById('advDevice')?.value || 'Android').trim();
  S.serverUrl = (srv || S.defaultServerUrl).replace(/\/+$/, '');
  S.deviceName = dev;
  S.showAdvServer = false;
  persistNativeSession();
  connectBrowserWs();
  refreshAll();
  toast('连接配置已更新');
}

async function saveExtServices() {
  S.komariUrl = (document.getElementById('sKomari')?.value || '').trim();
  S.openListUrl = (document.getElementById('sOlUrl')?.value || '').trim();
  S.openListUsername = (document.getElementById('sOlUser')?.value || '').trim();
  S.openListPassword = document.getElementById('sOlPass')?.value || '';
  S.olPath = '/'; S.olItems = [];
  persistNativeSession();
  try {
    await api('/api/me', {
      method: 'PATCH',
      body: JSON.stringify({
        komari_url: S.komariUrl,
        openlist_url: S.openListUrl,
        openlist_username: S.openListUsername,
        openlist_password: S.openListPassword
      })
    });
    toast('已保存并同步到服务器');
  } catch (e) {
    toast('本地已保存，云端同步失败: ' + e.message);
  }
}

function toggleBgService(enabled) {
  S.bgEnabled = enabled;
  if (isNative) window.RuiBridge.setBackgroundService(enabled);
  toast(enabled ? '已开启后台实时推送' : '已关闭后台推送');
}

function openEditProfileModal() {
  openModal(
    '<div class="modal-title">修改账号资料</div>' +
    '<div class="card" style="background:var(--bg);margin:0;">' +
      '<div class="form-row"><label>昵称</label><input id="epName" value="' + esc(S.displayName) + '" /></div><div class="divider"></div>' +
      '<div class="form-row"><label>旧密码</label><input id="epCur" type="password" placeholder="不改密码可留空" /></div><div class="divider"></div>' +
      '<div class="form-row"><label>新密码</label><input id="epNew" type="password" placeholder="至少 6 位" /></div>' +
    '</div>' +
    '<div class="modal-foot"><button class="text-btn" style="color:var(--sub);" onclick="closeModal()">取消</button><button class="text-btn bold" onclick="doSaveProfile()">保存</button></div>'
  );
}
async function doSaveProfile() {
  const display_name = (document.getElementById('epName')?.value || '').trim();
  const current_password = document.getElementById('epCur')?.value || '';
  const new_password = document.getElementById('epNew')?.value || '';
  closeModal();
  try {
    const body = {};
    if (display_name) body.display_name = display_name;
    if (new_password) { body.current_password = current_password; body.new_password = new_password; }
    const res = await api('/api/me', { method: 'PATCH', body: JSON.stringify(body) });
    if (res.data) { S.displayName = res.data.display_name || S.displayName; persistNativeSession(); render(); }
    toast(new_password ? '资料与密码已更新' : '昵称已更新');
  } catch (e) { toast('更新失败: ' + e.message); }
}

function confirmLogout() {
  openConfirm('退出当前账号？', '退出后将停止本机推送并清除本地登录态；你的消息、专属链接和配置仍安全保存在服务器。', '确认退出', () => {
    if (S.ws) { try { S.ws.close(); } catch {} S.ws = null; }
    if (isNative) window.RuiBridge.clearSession();
    else localStorage.removeItem('hookbell_token');
    S.token = ''; S.username = ''; S.displayName = ''; S.userRole = '';
    S.channels = []; S.messages = []; S.templates = []; S.unreadCount = 0;
    S.komariUrl = ''; S.openListUrl = ''; S.openListUsername = ''; S.openListPassword = '';
    S.komariServers = []; S.olItems = []; S.olPath = '/'; S.channelPrefs = {};
    S.connState = 'DISCONNECTED'; S.statusDetail = '已退出登录';
    renderStatusPill(); updateBadges(); render();
    toast('已退出登录');
  });
}

function openCreateChannelModal() {
  const opts = S.templates.map(t => '<option value="' + esc(t.id) + '">' + esc(t.name) + '</option>').join('');
  openModal(
    '<div class="modal-title">新建专属 Webhook 通道</div>' +
    '<div class="card" style="background:var(--bg);margin:0;">' +
      '<div class="form-row"><label>名称</label><input id="ncName" placeholder="例如：服务器监控 / 验证码" /></div><div class="divider"></div>' +
      '<div class="form-row"><label>优先级</label><select id="ncPri"><option value="normal">普通</option><option value="high">重要</option><option value="urgent">紧急</option><option value="low">静默</option></select></div><div class="divider"></div>' +
      '<div class="form-row"><label>解析模板</label><select id="ncTpl">' + opts + '</select></div><div class="divider"></div>' +
      '<div class="form-row"><label>校验密钥</label><input id="ncSec" placeholder="留空表示不校验" /></div>' +
    '</div>' +
    '<div class="modal-foot"><button class="text-btn" style="color:var(--sub);" onclick="closeModal()">取消</button><button class="text-btn bold" onclick="doCreateChannel()">创建</button></div>'
  );
}
async function doCreateChannel() {
  const name = (document.getElementById('ncName')?.value || '').trim();
  if (!name) return toast('请输入通道名称');
  const default_priority = document.getElementById('ncPri').value;
  const template_id = document.getElementById('ncTpl').value;
  const secret = (document.getElementById('ncSec')?.value || '').trim();
  closeModal();
  try {
    await api('/api/channels', { method: 'POST', body: JSON.stringify({ name, default_priority, template_id, secret }) });
    await refreshAll();
    toast('专属通道已创建');
  } catch (e) { toast('创建失败: ' + e.message); }
}

function openCreateTplModal() {
  openModal(
    '<div class="modal-title">新建解析模板</div>' +
    '<div class="card" style="background:var(--bg);margin:0;">' +
      '<div class="form-row"><label>名称</label><input id="ntName" placeholder="模板名称" /></div><div class="divider"></div>' +
      '<div class="form-row"><label>标题</label><input id="ntTitle" value="{{payload.title || channel.name}}" /></div><div class="divider"></div>' +
      '<div class="form-row"><label>正文</label><input id="ntBody" value="{{payload.body || payload.message || rawBody}}" /></div><div class="divider"></div>' +
      '<div class="form-row"><label>正则</label><input id="ntRegex" placeholder="验证码提取正则（可选）" /></div>' +
    '</div>' +
    '<div class="modal-foot"><button class="text-btn" style="color:var(--sub);" onclick="closeModal()">取消</button><button class="text-btn bold" onclick="doCreateTpl()">保存</button></div>'
  );
}
async function doCreateTpl() {
  const name = (document.getElementById('ntName')?.value || '').trim();
  if (!name) return toast('请输入模板名称');
  const title_template = document.getElementById('ntTitle').value;
  const body_template = document.getElementById('ntBody').value;
  const copy_regex = document.getElementById('ntRegex').value;
  closeModal();
  try {
    await api('/api/templates', { method: 'POST', body: JSON.stringify({ name, title_template, body_template, copy_regex }) });
    await refreshAll();
    toast('模板已保存');
  } catch (e) { toast('保存失败: ' + e.message); }
}

async function sendTestCh(id) {
  try { await api('/api/channels/' + id + '/test', { method: 'POST', body: '{}' }); toast('测试通知已发出'); }
  catch (e) { toast('测试失败: ' + e.message); }
}
async function markAllRead() {
  try {
    await api('/api/messages/read-all', { method: 'POST', body: '{}' });
    if (isNative) window.RuiBridge.clearAllNotifications();
    S.messages.forEach(m => m.is_read = true); S.unreadCount = 0;
    updateBadges(); render(); toast('已全部标记已读');
  } catch (e) { toast('操作失败: ' + e.message); }
}
function showRawMsg(id) {
  const m = S.messages.find(x => x.id === id);
  if (!m) return;
  let pretty = m.raw_body || '(空)';
  try { pretty = JSON.stringify(JSON.parse(pretty), null, 2); } catch {}
  openModal(
    '<div class="modal-title">消息详情 #' + m.id + '</div>' +
    '<div style="font-size:12px;color:var(--sub);margin-bottom:8px;">' + esc(m.method) + ' · 来源 ' + esc(m.source_ip||'-') + ' · ' + fmtTime(m.created_at) + '</div>' +
    '<div class="mono-box" style="max-height:260px;overflow:auto;white-space:pre-wrap;">' + esc(pretty) + '</div>' +
    '<div class="modal-foot"><button class="text-btn" onclick="copyText(' + JSON.stringify(pretty) + ',\\'已复制\\');closeModal()">复制 JSON</button><button class="text-btn" onclick="closeModal()">关闭</button></div>'
  );
}

// Secondary Confirmation Helpers
function confirmClearAll() {
  openConfirm('清空全部消息？', '此操作将永久删除当前账号下所有历史通知，无法恢复。', '确认清空', async () => {
    await api('/api/messages', { method: 'DELETE' });
    S.messages = []; S.unreadCount = 0; S.editingContacts = false;
    updateBadges(); render(); toast('已清空全部消息');
  });
}
function confirmClearChannel(cid, name) {
  openConfirm('清空「' + name + '」消息？', '此操作将删除该通道下的全部历史通知，无法恢复。', '确认清空', async () => {
    if (cid.startsWith('_name_')) {
      for (const m of S.messages.filter(x => msgChKey(x) === cid)) await api('/api/messages/' + m.id, { method: 'DELETE' });
    } else {
      await api('/api/messages?channelId=' + encodeURIComponent(cid), { method: 'DELETE' });
    }
    S.messages = S.messages.filter(x => msgChKey(x) !== cid);
    S.unreadCount = S.messages.filter(m => !m.is_read).length;
    updateBadges(); if (S.activeChannelId) renderChatView(); else render();
    toast('已清空该通道消息');
  });
}
function confirmDeleteMsg(id) {
  openConfirm('删除这条消息？', '删除后无法恢复。', '删除', async () => {
    await api('/api/messages/' + id, { method: 'DELETE' });
    S.messages = S.messages.filter(m => m.id !== id);
    S.unreadCount = S.messages.filter(m => !m.is_read).length;
    updateBadges(); if (S.activeChannelId) renderChatView(); else render();
    toast('消息已删除');
  });
}
function confirmRotateCh(id, name) {
  openConfirm('重置「' + name + '」密钥？', '重置后旧的 Webhook 与 Server酱 链接将立即失效，需同步更新调用方。', '确认重置', async () => {
    await api('/api/channels/' + id + '/rotate', { method: 'POST', body: '{}' });
    await refreshAll(); toast('专属链接已重置');
  });
}
function confirmDeleteChannel(id, name) {
  openConfirm('删除「' + name + '」？', '删除后该通道的推送链接将立即失效，无法恢复。', '确认删除', async () => {
    await api('/api/channels/' + id, { method: 'DELETE' });
    if (S.activeChannelId === id) closeChat();
    await refreshAll(); toast('通道已删除');
  });
}
function confirmDeleteTpl(id, name) {
  openConfirm('删除模板「' + name + '」？', '删除后无法恢复。', '确认删除', async () => {
    await api('/api/templates/' + id, { method: 'DELETE' });
    await refreshAll(); toast('模板已删除');
  });
}

function openModal(innerHtml) {
  S.modalOpen = true;
  document.getElementById('modalRoot').innerHTML =
    '<div class="modal-mask" onclick="if(event.target===this)closeModal()"><div class="modal-box">' + innerHtml + '</div></div>';
}
function closeModal() {
  S.modalOpen = false;
  document.getElementById('modalRoot').innerHTML = '';
}
function openConfirm(title, desc, okLabel, onOk) {
  window.__confirmCb = async () => { closeModal(); try { await onOk(); } catch (e) { toast(e.message); } };
  openModal(
    '<div class="modal-title">' + esc(title) + '</div>' +
    '<div style="font-size:14px;color:var(--sub);">' + esc(desc) + '</div>' +
    '<div class="modal-foot">' +
      '<button class="text-btn" style="color:var(--sub);" onclick="closeModal()">取消</button>' +
      '<button class="text-btn danger bold" onclick="window.__confirmCb()">' + esc(okLabel) + '</button>' +
    '</div>'
  );
}

// Bootstrap
(function init() {
  if (isNative) {
    try {
      const ns = JSON.parse(window.RuiBridge.getNativeState());
      S.serverUrl = ns.serverUrl || '';
      S.defaultServerUrl = ns.defaultServerUrl || '';
      S.hasBuiltinServer = Boolean(ns.hasBuiltinServer);
      S.token = ns.apiToken || '';
      S.deviceName = ns.deviceName || 'Android';
      S.bgEnabled = ns.backgroundServiceEnabled !== false;
      S.username = ns.username || '';
      S.displayName = ns.displayName || '';
      S.userRole = ns.userRole || '';
      S.komariUrl = ns.komariUrl || '';
      S.openListUrl = ns.openListUrl || '';
      S.openListUsername = ns.openListUsername || '';
      S.openListPassword = ns.openListPassword || '';
      S.appVersionName = ns.appVersionName || '';
      S.uiVersion = ns.uiVersion || UI_VERSION;
      S.connState = ns.connectionState || 'DISCONNECTED';
      S.statusDetail = ns.statusDetail || '';
      try { S.channelPrefs = JSON.parse(ns.channelPrefsJson || '{}') || {}; } catch {}
      if (ns.safeTopPx) document.documentElement.style.setProperty('--safe-top', ns.safeTopPx + 'px');
      if (ns.safeBottomPx) document.documentElement.style.setProperty('--safe-bottom', ns.safeBottomPx + 'px');
      if (ns.hasApkUpdate) document.getElementById('dotUpdate').classList.remove('hidden');
      if (ns.pendingMessageId > 0) setTimeout(() => window.__ruiOpenMessage(ns.pendingMessageId), 600);
    } catch {}
  } else {
    S.serverUrl = location.origin;
    S.defaultServerUrl = location.origin;
    S.hasBuiltinServer = true;
    S.token = localStorage.getItem('hookbell_token') || '';
  }

  renderStatusPill();
  if (!isConfigured()) {
    switchTab(4);
  } else {
    switchTab(0);
    refreshAll();
    connectBrowserWs();
  }
})();
</script>
</body>
</html>`;
}
