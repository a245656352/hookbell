# 🔔 瑞通知（RuiNotify）— iOS 扁平化风格 Webhook 实时推送应用

**瑞通知**（原 HookBell）是一套轻量、自托管的 Webhook 实时推送系统，由 **零依赖 Node.js 中继后端** + **原生 Android App（Kotlin / Jetpack Compose，全新 iOS 扁平化风格 UI）** 组成，专为需要「手机实时接收 Webhook 弹窗通知」的场景设计（服务器监控告警、验证码转发、GitHub 事件、自动化脚本等）。

## ✨ v2.0.0 全新亮点

- **全量重写 iOS 扁平化风格 UI**：
  - 严格遵循 iOS 浅色（`#F2F2F7` 分组背景 + `#FFFFFF` 纯白圆角卡片 + `0.5dp` 极细分割线）与 OLED 纯黑深色模式配色。
  - 原生 iOS 大标题导航栏、iOS 风格搜索框与分段控制器（Segmented Control）、置顶/常规分组列表、底部无胶囊扁平 Tab Bar、经典 iOS 系统设置表单与绿色开关。
  - 全新扁平化 iOS 系统蓝铃铛应用图标。
- **实时弹窗与快捷动作**：
  - 原生 Android 4 级通知通道（`urgent` / `high` / `normal` / `low`）。
  - 前台常驻 WebSocket 长连接 + 断线指数退避重连 + 开机自启 + 离线消息自动补拉。
  - 通知栏直接提供 **「复制验证码」** 与 **「打开链接」** 快捷按钮。
- **多通道管理与自定义解析模板**：
  - 每个通道独立生成专属 Webhook URL（`/hook/hk_xxxx`），支持可选密钥校验（`X-HookBell-Token` / HMAC-SHA256）。
  - 内置 5 套开箱解析模板（智能默认、验证码提取、GitHub、Prometheus/Grafana、Uptime Kuma），支持自定义 `{{payload.xxx}}` 与正则提取。

---

## 📁 项目结构

```text
hookbell/
├── server/                    # 零依赖 Node.js (>=22.5) 中继后端 + 内置 Web 控制台
│   ├── src/
│   │   ├── index.js           # 服务启动入口
│   │   ├── db.js              # 内置 node:sqlite 持久化层
│   │   ├── wsHub.js           # RFC 6455 WebSocket 实时推送中心
│   │   ├── templateEngine.js  # JSON 模板解析与验证码正则提取引擎
│   │   ├── router.js          # Webhook 接收与管理 REST API
│   │   └── webUi.js           # 内置 Web 控制台与调试器
│   ├── test/server.test.js    # 端到端自动化测试
│   └── Dockerfile
├── android-app/               # 原生 Android App (Kotlin + Jetpack Compose iOS 扁平化 UI)
├── docker-compose.yml         # Docker 一键部署后端
└── .github/workflows/
    └── build-apk.yml          # GitHub Actions 自动编译 APK 并发布产物
```

---

## 🚀 第一步：启动中继后端

### 方式 A：Node.js 直接启动（Node.js >= 22.5，零依赖免 `npm install`）

```bash
cd server
node src/index.js
```

### 方式 B：Docker Compose 一键部署（推荐公网服务器）

```bash
docker compose up -d
```

---

## 📱 第二步：下载或编译「瑞通知」Android APK

### 方式 A：直接从 GitHub Releases / Actions 下载
1. 在本仓库右侧 **Releases** 下载最新 `RuiNotify-v2.0.0.apk` 直接安装。
2. 或打开 **Actions** → **Build 瑞通知 Android APK** → 点击最新构建记录，在底部 **Artifacts** 下载 `RuiNotify-Android-APK`。

### 方式 B：本地构建

```powershell
powershell -ExecutionPolicy Bypass -File scripts/build-apk.ps1
```

### 手机端首次配置
1. 打开 **瑞通知**，授予通知权限。
2. 进入底部 **设置** → 填写中继 **服务器地址** 与 **API Token** → 点击 **保存配置并连接**。
3. 建议开启 **忽略电池优化**，确保锁屏/后台秒级推送。

---

## 📨 发送 Webhook 示例

```bash
curl -X POST "http://localhost:8787/hook/你的channel_key" \
  -H "Content-Type: application/json" \
  -d '{
    "title": "登录安全提醒",
    "body": "您正在登录后台，验证码为 849201，5分钟内有效。",
    "priority": "high",
    "url": "https://example.com/security"
  }'
```

---

## 🧪 运行后端测试

```bash
cd server
npm test
```
