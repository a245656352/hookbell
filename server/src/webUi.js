export function renderWebUiHtml() {
  return `<!DOCTYPE html>
<html lang="zh-CN">
<head>
  <meta charset="UTF-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
  <title>HookBell 控制台 · Webhook 实时推送中继</title>
  <style>
    :root {
      --bg: #0b1020;
      --surface: #131a2e;
      --surface-2: #1b2440;
      --border: #283457;
      --text: #e8eefc;
      --muted: #93a2c7;
      --primary: #5b8cff;
      --primary-hover: #4677f2;
      --urgent: #ff4d6d;
      --high: #ff9f43;
      --normal: #5b8cff;
      --low: #6c7a9c;
      --ok: #2ecc71;
      --radius: 12px;
    }
    * { box-sizing: border-box; }
    body {
      margin: 0;
      font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, "PingFang SC", "Microsoft YaHei", sans-serif;
      background: var(--bg);
      color: var(--text);
      line-height: 1.5;
    }
    header {
      position: sticky;
      top: 0;
      z-index: 20;
      background: rgba(11, 16, 32, 0.92);
      backdrop-filter: blur(10px);
      border-bottom: 1px solid var(--border);
      padding: 12px 20px;
      display: flex;
      align-items: center;
      justify-content: space-between;
      gap: 12px;
      flex-wrap: wrap;
    }
    .brand { display: flex; align-items: center; gap: 10px; font-weight: 700; font-size: 18px; }
    .dot { width: 10px; height: 10px; border-radius: 50%; background: var(--low); display: inline-block; }
    .dot.online { background: var(--ok); box-shadow: 0 0 10px var(--ok); }
    .tabs { display: flex; gap: 8px; flex-wrap: wrap; }
    .tab-btn {
      background: transparent;
      border: 1px solid var(--border);
      color: var(--muted);
      padding: 7px 14px;
      border-radius: 8px;
      cursor: pointer;
      font-size: 14px;
    }
    .tab-btn.active { background: var(--primary); border-color: var(--primary); color: #fff; font-weight: 600; }
    main { max-width: 1120px; margin: 20px auto; padding: 0 16px 60px; }
    .card {
      background: var(--surface);
      border: 1px solid var(--border);
      border-radius: var(--radius);
      padding: 16px;
      margin-bottom: 14px;
    }
    .row { display: flex; gap: 10px; align-items: center; flex-wrap: wrap; }
    .between { justify-content: space-between; }
    input, select, textarea {
      background: var(--surface-2);
      border: 1px solid var(--border);
      color: var(--text);
      border-radius: 8px;
      padding: 9px 12px;
      font-size: 14px;
      outline: none;
    }
    input:focus, select:focus, textarea:focus { border-color: var(--primary); }
    textarea { width: 100%; font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace; min-height: 90px; }
    button {
      background: var(--primary);
      color: #fff;
      border: none;
      border-radius: 8px;
      padding: 8px 14px;
      font-size: 14px;
      cursor: pointer;
      font-weight: 500;
    }
    button:hover { background: var(--primary-hover); }
    button.secondary { background: var(--surface-2); border: 1px solid var(--border); color: var(--text); }
    button.secondary:hover { border-color: var(--primary); }
    button.danger { background: rgba(255, 77, 109, 0.16); color: #ff8298; border: 1px solid rgba(255, 77, 109, 0.4); }
    .badge {
      display: inline-block;
      padding: 2px 8px;
      border-radius: 999px;
      font-size: 12px;
      font-weight: 600;
      text-transform: uppercase;
    }
    .p-urgent { background: rgba(255, 77, 109, 0.2); color: #ff6b86; }
    .p-high { background: rgba(255, 159, 67, 0.2); color: #ffb36b; }
    .p-normal { background: rgba(91, 140, 255, 0.2); color: #8cb0ff; }
    .p-low { background: rgba(108, 122, 156, 0.25); color: #b4c0dc; }
    .muted { color: var(--muted); font-size: 13px; }
    .mono {
      font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace;
      background: var(--bg);
      border: 1px solid var(--border);
      padding: 10px;
      border-radius: 8px;
      overflow-x: auto;
      font-size: 12.5px;
      white-space: pre-wrap;
      word-break: break-all;
    }
    .msg-item { cursor: pointer; transition: border-color .15s; }
    .msg-item:hover { border-color: var(--primary); }
    .msg-item.unread { border-left: 4px solid var(--primary); }
    .grid-2 { display: grid; grid-template-columns: repeat(auto-fit, minmax(280px, 1fr)); gap: 12px; }
    .hidden { display: none !important; }
    .toast {
      position: fixed;
      bottom: 24px;
      right: 24px;
      background: #1f2b4d;
      border: 1px solid var(--primary);
      color: #fff;
      padding: 10px 16px;
      border-radius: 10px;
      box-shadow: 0 8px 24px rgba(0,0,0,.45);
      z-index: 999;
      opacity: 0;
      transform: translateY(10px);
      transition: all .2s;
      pointer-events: none;
    }
    .toast.show { opacity: 1; transform: translateY(0); }
    label { display: block; font-size: 13px; color: var(--muted); margin-bottom: 4px; }
  </style>
</head>
<body>
  <header>
    <div class="brand">
      <span id="wsDot" class="dot"></span>
      <span>🔔 HookBell</span>
      <span id="wsStatusText" class="muted" style="font-weight:400;">未连接</span>
    </div>
    <div class="tabs">
      <button class="tab-btn active" data-tab="inbox">收件箱 <span id="unreadBadge"></span></button>
      <button class="tab-btn" data-tab="channels">通道管理</button>
      <button class="tab-btn" data-tab="templates">模板规则</button>
      <button class="tab-btn" data-tab="connect">手机连接 / Token</button>
    </div>
  </header>

  <main>
    <div id="authBanner" class="card">
      <h3 style="margin-top:0;">🔐 连接到 HookBell 后端</h3>
      <p class="muted">请输入服务端启动时输出的 <code>ADMIN_TOKEN</code>（保存在浏览器本地 localStorage 中）。</p>
      <div class="row">
        <input id="tokenInput" type="password" placeholder="粘贴 hb_... API Token" style="flex:1; min-width:240px;" />
        <button id="saveTokenBtn">连接控制台</button>
      </div>
    </div>

    <!-- TAB: INBOX -->
    <section id="tab-inbox" class="tab-panel hidden">
      <div class="card row between">
        <div class="row" style="flex:1;">
          <select id="filterChannel"><option value="">全部通道</option></select>
          <select id="filterPriority">
            <option value="">全部优先级</option>
            <option value="urgent">紧急 (urgent)</option>
            <option value="high">重要 (high)</option>
            <option value="normal">普通 (normal)</option>
            <option value="low">静默 (low)</option>
          </select>
          <input id="searchInput" placeholder="搜索标题 / 内容 / JSON..." style="flex:1; min-width:180px;" />
          <button id="refreshMsgsBtn" class="secondary">刷新</button>
        </div>
        <div class="row">
          <button id="markAllReadBtn" class="secondary">全部已读</button>
          <button id="clearMsgsBtn" class="danger">清空历史</button>
        </div>
      </div>
      <div id="messagesList"></div>
    </section>

    <!-- TAB: CHANNELS -->
    <section id="tab-channels" class="tab-panel hidden">
      <div class="card">
        <h3 style="margin-top:0;">➕ 新建 Webhook 通道</h3>
        <div class="grid-2">
          <div>
            <label>通道名称</label>
            <input id="chName" placeholder="例如：服务器监控 / GitHub / 验证码" style="width:100%;" />
          </div>
          <div>
            <label>默认优先级</label>
            <select id="chPriority" style="width:100%;">
              <option value="normal">普通 (normal)</option>
              <option value="high">重要 (high)</option>
              <option value="urgent">紧急 (urgent)</option>
              <option value="low">静默 (low)</option>
            </select>
          </div>
          <div>
            <label>绑定解析模板</label>
            <select id="chTemplate" style="width:100%;"></select>
          </div>
          <div>
            <label>可选验证密钥 (X-HookBell-Token / HMAC)</label>
            <input id="chSecret" placeholder="留空表示不校验" style="width:100%;" />
          </div>
        </div>
        <div style="margin-top:12px;">
          <button id="createChannelBtn">生成专属 Webhook URL</button>
        </div>
      </div>
      <div id="channelsList"></div>
    </section>

    <!-- TAB: TEMPLATES -->
    <section id="tab-templates" class="tab-panel hidden">
      <div class="card">
        <h3 style="margin-top:0;">🧩 新建自定义解析模板</h3>
        <p class="muted">支持 <code>{{payload.field}}</code>、<code>{{headers.x-event}}</code>、回退 <code>||</code> 及正则提取验证码。</p>
        <div class="grid-2">
          <div><label>模板名称</label><input id="tplName" placeholder="例如：订单支付通知" style="width:100%;" /></div>
          <div><label>优先级表达式</label><input id="tplPriority" value="{{payload.priority || channel.default_priority}}" style="width:100%;" /></div>
          <div><label>标题模板</label><input id="tplTitle" value="{{payload.title || channel.name}}" style="width:100%;" /></div>
          <div><label>跳转链接模板 (action_url)</label><input id="tplUrl" value="{{payload.url || payload.link}}" style="width:100%;" /></div>
          <div><label>正文模板</label><input id="tplBody" value="{{payload.message || payload.body || rawBody}}" style="width:100%;" /></div>
          <div><label>快捷复制模板 (copy_text)</label><input id="tplCopy" value="{{payload.code}}" style="width:100%;" /></div>
        </div>
        <div style="margin-top:10px;">
          <label>验证码正则提取 (当 copy_text 为空时生效)</label>
          <input id="tplRegex" placeholder="(?:验证码|code)[^0-9]{0,6}(\\d{4,8})" style="width:100%;" />
        </div>
        <div style="margin-top:12px;" class="row">
          <button id="createTplBtn">保存模板</button>
        </div>
      </div>
      <div id="templatesList"></div>
    </section>

    <!-- TAB: CONNECT -->
    <section id="tab-connect" class="tab-panel hidden">
      <div class="card">
        <h3 style="margin-top:0;">📱 Android 手机 App 连接配置</h3>
        <p class="muted">打开手机上的 HookBell App → 进入「设置」页，填入以下信息并开启「后台实时推送服务」：</p>
        <div class="grid-2">
          <div>
            <label>服务器地址 (Server URL)</label>
            <div class="mono" id="connectUrl"></div>
          </div>
          <div>
            <label>API Token</label>
            <div class="mono" id="connectToken"></div>
          </div>
        </div>
        <div style="margin-top:14px;" class="row">
          <button id="enableBrowserNotifyBtn" class="secondary">开启浏览器弹窗通知</button>
          <button id="logoutBtn" class="danger">清除本地 Token</button>
        </div>
        <div id="connectedDevicesBox" style="margin-top:14px;" class="muted"></div>
      </div>
    </section>
  </main>

  <div id="toast" class="toast"></div>

  <script>
    const state = {
      token: localStorage.getItem('hookbell_token') || '',
      channels: [],
      templates: [],
      messages: [],
      ws: null
    };

    function toast(msg) {
      const el = document.getElementById('toast');
      el.textContent = msg;
      el.classList.add('show');
      setTimeout(() => el.classList.remove('show'), 2400);
    }

    function escapeHtml(s) {
      return String(s ?? '').replace(/[&<>"']/g, (c) => ({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
    }

    function formatTime(ts) {
      return new Date(ts).toLocaleString('zh-CN', { hour12: false });
    }

    function prettyJson(str) {
      try { return JSON.stringify(JSON.parse(str), null, 2); } catch { return str || '(空)'; }
    }

    async function api(path, opts = {}) {
      const res = await fetch(path, {
        ...opts,
        headers: {
          'Content-Type': 'application/json',
          'Authorization': 'Bearer ' + state.token,
          ...(opts.headers || {})
        }
      });
      const data = await res.json().catch(() => ({}));
      if (!res.ok) throw new Error(data.error || ('HTTP ' + res.status));
      return data;
    }

    async function copyText(text, label = '已复制到剪贴板') {
      try {
        await navigator.clipboard.writeText(text);
        toast(label);
      } catch {
        prompt('请手动复制：', text);
      }
    }

    function switchTab(name) {
      document.querySelectorAll('.tab-btn').forEach(b => b.classList.toggle('active', b.dataset.tab === name));
      document.querySelectorAll('.tab-panel').forEach(p => p.classList.toggle('hidden', p.id !== 'tab-' + name));
    }

    document.querySelectorAll('.tab-btn').forEach(btn => {
      btn.addEventListener('click', () => {
        if (!state.token) return toast('请先输入 API Token');
        switchTab(btn.dataset.tab);
      });
    });

    function connectWs() {
      if (state.ws) { try { state.ws.close(); } catch {} }
      if (!state.token) return;
      const proto = location.protocol === 'https:' ? 'wss:' : 'ws:';
      const wsUrl = proto + '//' + location.host + '/ws?token=' + encodeURIComponent(state.token) + '&device=WebConsole';
      const ws = new WebSocket(wsUrl);
      state.ws = ws;
      ws.onopen = () => {
        document.getElementById('wsDot').classList.add('online');
        document.getElementById('wsStatusText').textContent = '实时推送已连接';
      };
      ws.onclose = () => {
        document.getElementById('wsDot').classList.remove('online');
        document.getElementById('wsStatusText').textContent = '已断开，重连中...';
        if (state.token) setTimeout(connectWs, 3000);
      };
      ws.onmessage = (ev) => {
        try {
          const msg = JSON.parse(ev.data);
          if (msg.type === 'webhook' && msg.data) {
            state.messages.unshift(msg.data);
            renderMessages();
            toast('🔔 收到新 Webhook: ' + msg.data.parsed_title);
            if ('Notification' in window && Notification.permission === 'granted') {
              new Notification(msg.data.parsed_title, { body: msg.data.parsed_body });
            }
          }
        } catch {}
      };
    }

    async function loadAll() {
      const [info, chRes, tplRes] = await Promise.all([
        api('/api/info'),
        api('/api/channels'),
        api('/api/templates')
      ]);
      state.channels = chRes.items || [];
      state.templates = tplRes.items || [];
      document.getElementById('connectUrl').textContent = info.base_url || location.origin;
      document.getElementById('connectToken').textContent = state.token;
      document.getElementById('connectedDevicesBox').textContent =
        '当前在线推送设备数：' + info.ws_clients + ' (' + (info.connected_devices || []).map(d => d.device).join(', ') + ')';

      renderChannelSelects();
      renderChannels();
      renderTemplates();
      await loadMessages();
    }

    async function loadMessages() {
      const params = new URLSearchParams();
      const ch = document.getElementById('filterChannel').value;
      const pr = document.getElementById('filterPriority').value;
      const q = document.getElementById('searchInput').value.trim();
      if (ch) params.set('channelId', ch);
      if (pr) params.set('priority', pr);
      if (q) params.set('search', q);
      const res = await api('/api/messages?' + params.toString());
      state.messages = res.items || [];
      document.getElementById('unreadBadge').textContent = res.unread_count > 0 ? '(' + res.unread_count + ')' : '';
      renderMessages();
    }

    function renderChannelSelects() {
      const filterEl = document.getElementById('filterChannel');
      const cur = filterEl.value;
      filterEl.innerHTML = '<option value="">全部通道</option>' +
        state.channels.map(c => '<option value="' + escapeHtml(c.id) + '">' + escapeHtml(c.name) + '</option>').join('');
      filterEl.value = cur;

      const tplEl = document.getElementById('chTemplate');
      tplEl.innerHTML = state.templates.map(t =>
        '<option value="' + escapeHtml(t.id) + '">' + escapeHtml(t.name) + '</option>'
      ).join('');
    }

    function renderMessages() {
      const box = document.getElementById('messagesList');
      if (!state.messages.length) {
        box.innerHTML = '<div class="card muted" style="text-align:center;padding:36px;">暂无 Webhook 记录。前往「通道管理」发送一条测试消息试试！</div>';
        return;
      }
      box.innerHTML = state.messages.map(m => {
        const detailId = 'detail-' + m.id;
        return \`
          <div class="card msg-item \${m.is_read ? '' : 'unread'}" onclick="toggleDetail(\${m.id})">
            <div class="row between">
              <div class="row">
                <span class="badge p-\${escapeHtml(m.priority)}">\${escapeHtml(m.priority)}</span>
                <strong>\${escapeHtml(m.parsed_title)}</strong>
                <span class="muted">· \${escapeHtml(m.channel_name)}</span>
              </div>
              <span class="muted">\${formatTime(m.created_at)}</span>
            </div>
            <p style="margin:8px 0 10px;white-space:pre-wrap;">\${escapeHtml(m.parsed_body)}</p>
            <div class="row" onclick="event.stopPropagation()">
              \${m.copy_text ? '<button onclick="copyText(' + JSON.stringify(m.copy_text) + ', \\'已复制: ' + escapeHtml(m.copy_text) + '\\')">📋 复制: ' + escapeHtml(m.copy_text) + '</button>' : ''}
              \${m.action_url ? '<a href="' + escapeHtml(m.action_url) + '" target="_blank" rel="noopener"><button class="secondary">🔗 打开链接</button></a>' : ''}
              <button class="secondary" onclick="toggleDetail(\${m.id})">查看 Payload / Headers</button>
              <button class="danger" onclick="deleteMsg(\${m.id})">删除</button>
            </div>
            <div id="\${detailId}" class="hidden" style="margin-top:12px;" onclick="event.stopPropagation()">
              <div class="muted" style="margin-bottom:4px;">\${escapeHtml(m.method)} · 来源 IP: \${escapeHtml(m.source_ip || '-')} · ID #\${m.id}</div>
              <label>原始 Payload</label>
              <div class="mono">\${escapeHtml(prettyJson(m.raw_body))}</div>
              <label style="margin-top:8px;">HTTP Headers</label>
              <div class="mono">\${escapeHtml(JSON.stringify(m.headers || {}, null, 2))}</div>
            </div>
          </div>
        \`;
      }).join('');
    }

    window.toggleDetail = async function(id) {
      const el = document.getElementById('detail-' + id);
      if (el) el.classList.toggle('hidden');
      const msg = state.messages.find(x => x.id === id);
      if (msg && !msg.is_read) {
        msg.is_read = true;
        api('/api/messages/' + id + '/read', { method: 'POST', body: JSON.stringify({ is_read: true }) }).catch(() => {});
      }
    };

    window.deleteMsg = async function(id) {
      await api('/api/messages/' + id, { method: 'DELETE' });
      state.messages = state.messages.filter(x => x.id !== id);
      renderMessages();
      toast('已删除消息 #' + id);
    };

    function renderChannels() {
      const box = document.getElementById('channelsList');
      box.innerHTML = state.channels.map(c => {
        const curlCmd = \`curl -X POST "\${c.webhook_url}" -H "Content-Type: application/json"\${c.secret ? ' -H "X-HookBell-Token: ' + c.secret + '"' : ''} -d '{"title":"测试提醒","body":"您的验证码是 654321","priority":"high","url":"https://example.com"}'\`;
        return \`
          <div class="card">
            <div class="row between">
              <div>
                <strong>\${escapeHtml(c.name)}</strong>
                <span class="badge p-\${escapeHtml(c.default_priority)}" style="margin-left:8px;">\${escapeHtml(c.default_priority)}</span>
                <span class="muted" style="margin-left:8px;">模板: \${escapeHtml(c.template_name || '智能默认')}</span>
                <span class="muted" style="margin-left:8px;">消息数: \${c.message_count || 0}</span>
              </div>
              <div class="row">
                <button onclick="sendTest('\${escapeHtml(c.id)}')">🚀 发送测试</button>
                <button class="secondary" onclick="rotateKey('\${escapeHtml(c.id)}')">重置密钥</button>
                <button class="danger" onclick="deleteChannel('\${escapeHtml(c.id)}')">删除</button>
              </div>
            </div>
            <div style="margin-top:10px;">
              <label>Webhook URL</label>
              <div class="row">
                <div class="mono" style="flex:1;">\${escapeHtml(c.webhook_url)}</div>
                <button class="secondary" onclick="copyText(\${JSON.stringify(c.webhook_url)}, 'Webhook URL 已复制')">复制 URL</button>
                <button class="secondary" onclick="copyText(\${JSON.stringify(curlCmd)}, 'curl 命令已复制')">复制 curl</button>
              </div>
            </div>
          </div>
        \`;
      }).join('');
    }

    window.sendTest = async function(id) {
      await api('/api/channels/' + id + '/test', { method: 'POST', body: '{}' });
      toast('已发送测试 Webhook');
    };

    window.rotateKey = async function(id) {
      if (!confirm('重置后旧的 Webhook URL 将失效，确认继续？')) return;
      await api('/api/channels/' + id + '/rotate', { method: 'POST' });
      await loadAll();
      toast('通道密钥已更新');
    };

    window.deleteChannel = async function(id) {
      if (!confirm('确认删除该通道？')) return;
      await api('/api/channels/' + id, { method: 'DELETE' });
      await loadAll();
      toast('通道已删除');
    };

    function renderTemplates() {
      const box = document.getElementById('templatesList');
      box.innerHTML = state.templates.map(t => \`
        <div class="card">
          <div class="row between">
            <div>
              <strong>\${escapeHtml(t.name)}</strong>
              \${t.is_builtin ? '<span class="badge p-normal" style="margin-left:6px;">内置预设</span>' : ''}
              <div class="muted">\${escapeHtml(t.description || '')}</div>
            </div>
            \${t.is_builtin ? '' : '<button class="danger" onclick="deleteTpl(\\'' + escapeHtml(t.id) + '\\')">删除</button>'}
          </div>
          <div class="mono" style="margin-top:8px;">标题: \${escapeHtml(t.title_template)}
正文: \${escapeHtml(t.body_template)}
优先级: \${escapeHtml(t.priority_template)}
链接: \${escapeHtml(t.url_template)}
复制: \${escapeHtml(t.copy_template)}  |  正则: \${escapeHtml(t.copy_regex)}</div>
        </div>
      \`).join('');
    }

    window.deleteTpl = async function(id) {
      await api('/api/templates/' + id, { method: 'DELETE' });
      await loadAll();
      toast('模板已删除');
    };

    document.getElementById('saveTokenBtn').onclick = async () => {
      const tk = document.getElementById('tokenInput').value.trim();
      if (!tk) return toast('请输入 Token');
      state.token = tk;
      try {
        await loadAll();
        localStorage.setItem('hookbell_token', tk);
        document.getElementById('authBanner').classList.add('hidden');
        switchTab('inbox');
        connectWs();
        toast('已成功连接到 HookBell');
      } catch (e) {
        state.token = '';
        toast('鉴权失败: ' + e.message);
      }
    };

    document.getElementById('createChannelBtn').onclick = async () => {
      const name = document.getElementById('chName').value.trim();
      if (!name) return toast('请填写通道名称');
      await api('/api/channels', {
        method: 'POST',
        body: JSON.stringify({
          name,
          default_priority: document.getElementById('chPriority').value,
          template_id: document.getElementById('chTemplate').value,
          secret: document.getElementById('chSecret').value.trim()
        })
      });
      document.getElementById('chName').value = '';
      document.getElementById('chSecret').value = '';
      await loadAll();
      toast('通道已创建');
    };

    document.getElementById('createTplBtn').onclick = async () => {
      const name = document.getElementById('tplName').value.trim();
      if (!name) return toast('请填写模板名称');
      await api('/api/templates', {
        method: 'POST',
        body: JSON.stringify({
          name,
          title_template: document.getElementById('tplTitle').value,
          body_template: document.getElementById('tplBody').value,
          priority_template: document.getElementById('tplPriority').value,
          url_template: document.getElementById('tplUrl').value,
          copy_template: document.getElementById('tplCopy').value,
          copy_regex: document.getElementById('tplRegex').value
        })
      });
      document.getElementById('tplName').value = '';
      await loadAll();
      toast('模板已保存');
    };

    document.getElementById('refreshMsgsBtn').onclick = loadMessages;
    document.getElementById('filterChannel').onchange = loadMessages;
    document.getElementById('filterPriority').onchange = loadMessages;
    document.getElementById('markAllReadBtn').onclick = async () => {
      await api('/api/messages/read-all', { method: 'POST', body: '{}' });
      await loadMessages();
      toast('已全部标为已读');
    };
    document.getElementById('clearMsgsBtn').onclick = async () => {
      if (!confirm('确认清空全部历史记录？')) return;
      await api('/api/messages', { method: 'DELETE' });
      await loadMessages();
      toast('历史记录已清空');
    };
    document.getElementById('enableBrowserNotifyBtn').onclick = async () => {
      if (!('Notification' in window)) return toast('当前浏览器不支持系统通知');
      const perm = await Notification.requestPermission();
      toast(perm === 'granted' ? '浏览器通知已开启' : '未授予通知权限');
    };
    document.getElementById('logoutBtn').onclick = () => {
      localStorage.removeItem('hookbell_token');
      location.reload();
    };

    // Auto-login if token already stored
    if (state.token) {
      loadAll().then(() => {
        document.getElementById('authBanner').classList.add('hidden');
        switchTab('inbox');
        connectWs();
      }).catch(() => {
        state.token = '';
      });
    }
  </script>
</body>
</html>`;
}
