package com.hookbell.app

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.ProgressBar
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import com.hookbell.app.data.ApiClient
import com.hookbell.app.data.AppReleaseInfo
import com.hookbell.app.data.ChannelLocalPrefs
import com.hookbell.app.data.SettingsStore
import com.hookbell.app.service.AppUpdater
import com.hookbell.app.service.NotificationHelper
import com.hookbell.app.service.PushBus
import com.hookbell.app.service.UiBundleManager
import com.hookbell.app.service.UiSyncResult
import com.hookbell.app.service.WebhookPushService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.math.roundToInt

@Serializable
private data class NativeStatePayload(
    val serverUrl: String,
    val defaultServerUrl: String,
    val hasBuiltinServer: Boolean,
    val apiToken: String,
    val deviceName: String,
    val backgroundServiceEnabled: Boolean,
    val username: String,
    val displayName: String,
    val userRole: String,
    val komariUrl: String,
    val openListUrl: String,
    val openListUsername: String,
    val openListPassword: String,
    val channelPrefsJson: String,
    val connectionState: String,
    val statusDetail: String,
    val appVersionName: String,
    val appVersionCode: Long,
    val uiVersion: String,
    val safeTopPx: Int,
    val safeBottomPx: Int,
    val hasApkUpdate: Boolean,
    val pendingMessageId: Long
)

@Serializable
private data class SaveSessionPayload(
    val serverUrl: String = "",
    val apiToken: String = "",
    val deviceName: String = "Android",
    val backgroundServiceEnabled: Boolean = true,
    val username: String = "",
    val displayName: String = "",
    val userRole: String = "",
    val komariUrl: String = "",
    val openListUrl: String = "",
    val openListUsername: String = "",
    val openListPassword: String = "",
    val channelPrefs: Map<String, ChannelLocalPrefs>? = null
)

class MainActivity : ComponentActivity() {
    private lateinit var webView: WebView
    private lateinit var settingsStore: SettingsStore
    private lateinit var uiBundleManager: UiBundleManager
    private val apiClient = ApiClient()

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
        encodeDefaults = true
    }

    private var safeTopDp: Int = 0
    private var safeBottomDp: Int = 0
    private var currentUiVersion: String = "3.0.0"
    private var lastUiSyncAt: Long = 0L
    private var lastApkCheckAt: Long = 0L
    private var availableApkUpdate: AppReleaseInfo? = null
    private var pendingMessageId: Long = -1L
    private var pageReady: Boolean = false

    private val requestNotificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { _ -> }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        settingsStore = SettingsStore(this)
        uiBundleManager = UiBundleManager(this)

        WindowCompat.setDecorFitsSystemWindows(window, false)
        val isDark = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = !isDark
            isAppearanceLightNavigationBars = !isDark
        }

        webView = WebView(this).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(if (isDark) Color.BLACK else Color.parseColor("#F2F2F7"))
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                databaseEnabled = true
                cacheMode = WebSettings.LOAD_DEFAULT
                mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                useWideViewPort = true
                loadWithOverviewMode = true
                setSupportZoom(false)
                builtInZoomControls = false
                displayZoomControls = false
                allowFileAccess = false
                allowContentAccess = true
            }
            addJavascriptInterface(RuiBridge(), "RuiBridge")
            webChromeClient = WebChromeClient()
            webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    pageReady = true
                    pushSafeInsetsToJs()
                    pushStatusToJs()
                }

                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                    val target = request?.url?.toString() ?: return false
                    if (target.startsWith("http://") || target.startsWith("https://")) {
                        val base = effectiveServerUrl()
                        if (base.isNotBlank() && target.startsWith(base)) return false
                        openExternal(target, "")
                        return true
                    }
                    return false
                }
            }
        }
        setContentView(webView)

        ViewCompat.setOnApplyWindowInsetsListener(webView) { _, insets ->
            val sysBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val density = resources.displayMetrics.density.coerceAtLeast(1f)
            safeTopDp = (sysBars.top / density).roundToInt()
            safeBottomDp = (sysBars.bottom / density).roundToInt()
            pushSafeInsetsToJs()
            insets
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (!pageReady) {
                    finish()
                    return
                }
                webView.evaluateJavascript("window.__ruiHandleBack ? window.__ruiHandleBack() : false") { result ->
                    if (result != "true") {
                        isEnabled = false
                        onBackPressedDispatcher.onBackPressed()
                        isEnabled = true
                    }
                }
            }
        })

        askNotificationPermissionIfNeeded()
        handleDeepLinkIntent(intent)

        val cfg = settingsStore.loadConfig()
        if (cfg.isConfigured && cfg.backgroundServiceEnabled) {
            WebhookPushService.start(this)
        }

        observePushBus()
        bootUiAndAutoSync()
    }

    override fun onResume() {
        super.onResume()
        val now = System.currentTimeMillis()
        if (now - lastUiSyncAt >= 15_000L) {
            syncUiBundle(silent = true)
        }
        if (now - lastApkCheckAt >= 30_000L) {
            checkApkUpdate(silent = true, autoShowDialog = false)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleDeepLinkIntent(intent)
    }

    override fun onDestroy() {
        webView.removeJavascriptInterface("RuiBridge")
        webView.destroy()
        super.onDestroy()
    }

    private fun effectiveServerUrl(): String {
        val cfg = settingsStore.loadConfig()
        return cfg.normalizedBaseUrl().ifBlank { BuildConfig.DEFAULT_SERVER_URL.trim().trimEnd('/') }
    }

    private fun bootUiAndAutoSync() {
        val cached = uiBundleManager.loadCached()
        if (cached != null) {
            currentUiVersion = cached.version
            loadHtmlIntoWebView(cached.html)
            syncUiBundle(silent = true)
        } else {
            loadHtmlIntoWebView(UiBundleManager.loadingHtml("正在从服务器自动拉取最新界面...", showRetry = false))
            syncUiBundle(silent = false)
        }
        checkApkUpdate(silent = true, autoShowDialog = false)
    }

    private fun loadHtmlIntoWebView(html: String) {
        pageReady = false
        val base = effectiveServerUrl().ifBlank { "https://localhost" }.trimEnd('/') + "/"
        webView.loadDataWithBaseURL(base, html, "text/html", "UTF-8", null)
    }

    private fun syncUiBundle(silent: Boolean) {
        val base = effectiveServerUrl()
        if (base.isBlank()) {
            if (!silent) {
                loadHtmlIntoWebView(UiBundleManager.loadingHtml("未配置服务器地址，请检查配置", showRetry = true))
            }
            return
        }
        lastUiSyncAt = System.currentTimeMillis()
        lifecycleScope.launch {
            when (val res = uiBundleManager.syncLatest(base)) {
                is UiSyncResult.Updated -> {
                    val hadCache = currentUiVersion.isNotBlank() && pageReady
                    currentUiVersion = res.bundle.version
                    loadHtmlIntoWebView(res.bundle.html)
                    if (hadCache || !silent) {
                        Toast.makeText(this@MainActivity, "界面已自动更新至 v${res.bundle.version}", Toast.LENGTH_SHORT).show()
                    }
                }
                is UiSyncResult.UpToDate -> {
                    currentUiVersion = res.bundle.version
                    if (!silent) {
                        Toast.makeText(this@MainActivity, "当前前端已是最新 (v${res.bundle.version})", Toast.LENGTH_SHORT).show()
                    }
                }
                is UiSyncResult.Failed -> {
                    if (uiBundleManager.loadCached() == null) {
                        loadHtmlIntoWebView(UiBundleManager.loadingHtml("拉取界面失败：${res.error}", showRetry = true))
                    } else if (!silent) {
                        Toast.makeText(this@MainActivity, "检查前端更新失败: ${res.error}", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }

    private fun observePushBus() {
        lifecycleScope.launch {
            PushBus.incomingMessages.collect { msg ->
                if (!pageReady) return@collect
                val encoded = json.encodeToString(msg)
                webView.evaluateJavascript("window.__ruiOnMessage && window.__ruiOnMessage($encoded);", null)
            }
        }
        lifecycleScope.launch {
            PushBus.connectionState.collect {
                pushStatusToJs()
            }
        }
        lifecycleScope.launch {
            PushBus.statusDetail.collect {
                pushStatusToJs()
            }
        }
        lifecycleScope.launch {
            PushBus.appUpdates.collect { release ->
                val curCode = AppUpdater.installedVersionCode(this@MainActivity)
                if (release.versionCode.toLong() > curCode) {
                    availableApkUpdate = release
                    notifyJsApkUpdate(true)
                    showApkUpdateDialog(release)
                }
            }
        }
    }

    private fun pushSafeInsetsToJs() {
        if (!pageReady) return
        webView.evaluateJavascript(
            "document.documentElement.style.setProperty('--safe-top','${safeTopDp}px');" +
                "document.documentElement.style.setProperty('--safe-bottom','${safeBottomDp}px');",
            null
        )
    }

    private fun pushStatusToJs() {
        if (!pageReady) return
        val st = json.encodeToString(PushBus.connectionState.value.name)
        val detail = json.encodeToString(PushBus.statusDetail.value)
        webView.evaluateJavascript("window.__ruiOnStatus && window.__ruiOnStatus($st,$detail);", null)
    }

    private fun notifyJsApkUpdate(hasUpdate: Boolean) {
        if (!pageReady) return
        webView.evaluateJavascript("window.__ruiOnApkUpdate && window.__ruiOnApkUpdate($hasUpdate);", null)
    }

    private fun checkApkUpdate(silent: Boolean, autoShowDialog: Boolean) {
        val cfg = settingsStore.loadConfig()
        val base = effectiveServerUrl()
        if (base.isBlank()) return
        val queryCfg = cfg.copy(serverUrl = base)
        lastApkCheckAt = System.currentTimeMillis()
        lifecycleScope.launch {
            try {
                val latest = apiClient.getLatestAppRelease(queryCfg)
                val curCode = AppUpdater.installedVersionCode(this@MainActivity)
                if (latest != null && latest.versionCode.toLong() > curCode) {
                    availableApkUpdate = latest
                    notifyJsApkUpdate(true)
                    if (autoShowDialog) {
                        showApkUpdateDialog(latest)
                    }
                } else {
                    availableApkUpdate = null
                    notifyJsApkUpdate(false)
                    if (!silent) {
                        Toast.makeText(
                            this@MainActivity,
                            "当前 App 内核已是最新 (v${AppUpdater.installedVersionName(this@MainActivity)})",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            } catch (e: Exception) {
                if (!silent) {
                    Toast.makeText(this@MainActivity, "检查内核更新失败: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun showApkUpdateDialog(release: AppReleaseInfo) {
        if (isFinishing || isDestroyed) return
        val sizeText = AppUpdater.formatFileSize(release.size)
        val msg = buildString {
            if (sizeText.isNotBlank()) append("安装包大小：$sizeText\n\n")
            append(release.changelog.ifBlank { "发现新版本，建议更新。" })
        }
        AlertDialog.Builder(this)
            .setTitle("发现新内核 v${release.versionName}")
            .setMessage(msg)
            .setPositiveButton("立即更新") { _, _ -> downloadAndInstallApk(release) }
            .setNegativeButton("稍后", null)
            .show()
    }

    private fun downloadAndInstallApk(initialRelease: AppReleaseInfo) {
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(60, 40, 60, 20)
        }
        val statusTv = TextView(this).apply { text = "正在下载安装包..." }
        val progressBar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            progress = 0
        }
        container.addView(statusTv)
        container.addView(progressBar)

        val progressDialog = AlertDialog.Builder(this)
            .setTitle("下载更新")
            .setView(container)
            .setCancelable(false)
            .create()
        progressDialog.show()

        lifecycleScope.launch {
            try {
                val base = effectiveServerUrl()
                val latestOnServer = if (base.isNotBlank()) {
                    try {
                        apiClient.getLatestAppRelease(settingsStore.loadConfig().copy(serverUrl = base))
                    } catch (_: Exception) {
                        null
                    }
                } else null
                val release = if (latestOnServer != null && latestOnServer.versionCode > initialRelease.versionCode) {
                    latestOnServer
                } else {
                    initialRelease
                }

                val dest = AppUpdater.apkDestination(this@MainActivity, release.apkName)
                apiClient.downloadApk(release.downloadUrl, dest) { p ->
                    runOnUiThread {
                        val pct = (p * 100).roundToInt().coerceIn(0, 100)
                        progressBar.progress = pct
                        statusTv.text = "正在下载 v${release.versionName}... $pct%"
                    }
                }
                statusTv.text = "正在校验 SHA-256..."
                val verified = withContext(Dispatchers.IO) {
                    AppUpdater.verifyApkSha256(dest, release.sha256)
                }
                progressDialog.dismiss()
                if (!verified) {
                    dest.delete()
                    Toast.makeText(this@MainActivity, "安装包 SHA-256 校验失败，已终止安装", Toast.LENGTH_LONG).show()
                    return@launch
                }
                AppUpdater.installApk(this@MainActivity, dest)
            } catch (e: Exception) {
                progressDialog.dismiss()
                Toast.makeText(this@MainActivity, "更新下载失败: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun handleDeepLinkIntent(intent: Intent?) {
        val openUpdate = intent?.getBooleanExtra(NotificationHelper.EXTRA_OPEN_UPDATE, false) == true
        if (openUpdate) {
            checkApkUpdate(silent = false, autoShowDialog = true)
            return
        }
        val msgId = intent?.getLongExtra(NotificationHelper.EXTRA_MESSAGE_ID, -1L) ?: -1L
        if (msgId > 0L) {
            pendingMessageId = msgId
            if (pageReady) {
                webView.evaluateJavascript("window.__ruiOpenMessage && window.__ruiOpenMessage($msgId);", null)
                pendingMessageId = -1L
            }
        }
    }

    private fun openExternal(url: String, mimeType: String) {
        try {
            val intent = Intent(Intent.ACTION_VIEW).apply {
                if (mimeType.isNotBlank()) {
                    setDataAndType(Uri.parse(url), mimeType)
                } else {
                    data = Uri.parse(url)
                }
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            startActivity(intent)
        } catch (_: Exception) {
            try {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (_: Exception) {
                Toast.makeText(this, "未找到可打开该链接的应用", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun askNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                requestNotificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    inner class RuiBridge {
        @JavascriptInterface
        fun getNativeState(): String {
            val cfg = settingsStore.loadConfig()
            val prefsJson = try {
                json.encodeToString(settingsStore.loadChannelPrefs())
            } catch (_: Exception) {
                "{}"
            }
            val msgId = pendingMessageId
            pendingMessageId = -1L
            val defaultUrl = BuildConfig.DEFAULT_SERVER_URL.trim().trimEnd('/')
            val payload = NativeStatePayload(
                serverUrl = cfg.normalizedBaseUrl(),
                defaultServerUrl = defaultUrl,
                hasBuiltinServer = defaultUrl.isNotBlank(),
                apiToken = cfg.apiToken,
                deviceName = cfg.deviceName,
                backgroundServiceEnabled = cfg.backgroundServiceEnabled,
                username = cfg.username,
                displayName = cfg.displayName,
                userRole = cfg.userRole,
                komariUrl = cfg.komariUrl,
                openListUrl = cfg.openListUrl,
                openListUsername = cfg.openListUsername,
                openListPassword = cfg.openListPassword,
                channelPrefsJson = prefsJson,
                connectionState = PushBus.connectionState.value.name,
                statusDetail = PushBus.statusDetail.value,
                appVersionName = AppUpdater.installedVersionName(this@MainActivity),
                appVersionCode = AppUpdater.installedVersionCode(this@MainActivity),
                uiVersion = currentUiVersion,
                safeTopPx = safeTopDp,
                safeBottomPx = safeBottomDp,
                hasApkUpdate = availableApkUpdate != null,
                pendingMessageId = msgId
            )
            return json.encodeToString(payload)
        }

        @JavascriptInterface
        fun saveSession(rawJson: String) {
            runOnUiThread {
                try {
                    val data = json.decodeFromString<SaveSessionPayload>(rawJson)
                    val cur = settingsStore.loadConfig()
                    val resolvedUrl = data.serverUrl.trim().trimEnd('/').ifBlank {
                        BuildConfig.DEFAULT_SERVER_URL.trim().trimEnd('/')
                    }
                    val updated = cur.copy(
                        serverUrl = resolvedUrl,
                        apiToken = data.apiToken.trim(),
                        deviceName = data.deviceName.trim().ifBlank { cur.deviceName },
                        backgroundServiceEnabled = data.backgroundServiceEnabled,
                        username = data.username.trim(),
                        displayName = data.displayName.trim(),
                        userRole = data.userRole.trim(),
                        komariUrl = data.komariUrl.trim(),
                        openListUrl = data.openListUrl.trim(),
                        openListUsername = data.openListUsername.trim(),
                        openListPassword = data.openListPassword
                    )
                    settingsStore.saveConfig(updated)
                    if (data.channelPrefs != null) {
                        settingsStore.saveChannelPrefs(data.channelPrefs)
                    }
                    if (updated.isConfigured && updated.backgroundServiceEnabled) {
                        WebhookPushService.start(this@MainActivity)
                    } else {
                        WebhookPushService.stop(this@MainActivity)
                    }
                } catch (_: Exception) {
                }
            }
        }

        @JavascriptInterface
        fun clearSession() {
            runOnUiThread {
                WebhookPushService.stop(this@MainActivity)
                NotificationHelper.clearAllSmsConversations(this@MainActivity)
                settingsStore.clearSession()
            }
        }

        @JavascriptInterface
        fun setBackgroundService(enabled: Boolean) {
            runOnUiThread {
                val updated = settingsStore.loadConfig().copy(backgroundServiceEnabled = enabled)
                settingsStore.saveConfig(updated)
                if (enabled && updated.isConfigured) {
                    WebhookPushService.start(this@MainActivity)
                } else {
                    WebhookPushService.stop(this@MainActivity)
                }
            }
        }

        @JavascriptInterface
        fun copyText(text: String, label: String) {
            runOnUiThread {
                val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("RuiNotify", text))
                Toast.makeText(this@MainActivity, label.ifBlank { "已复制" }, Toast.LENGTH_SHORT).show()
            }
        }

        @JavascriptInterface
        fun openExternalUrl(url: String, mimeType: String) {
            runOnUiThread { openExternal(url, mimeType) }
        }

        @JavascriptInterface
        fun openBatterySettings() {
            runOnUiThread {
                val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                    data = Uri.parse("package:$packageName")
                }
                try {
                    startActivity(intent)
                } catch (_: Exception) {
                    startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                }
            }
        }

        @JavascriptInterface
        fun openNotificationSettings() {
            runOnUiThread {
                val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                    putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
                }
                startActivity(intent)
            }
        }

        @JavascriptInterface
        fun clearChannelNotification(convKey: String) {
            NotificationHelper.clearChannelNotification(this@MainActivity, convKey)
        }

        @JavascriptInterface
        fun clearAllNotifications() {
            NotificationHelper.clearAllSmsConversations(this@MainActivity)
        }

        @JavascriptInterface
        fun checkUiUpdate() {
            runOnUiThread { syncUiBundle(silent = false) }
        }

        @JavascriptInterface
        fun checkApkUpdate() {
            runOnUiThread { checkApkUpdate(silent = false, autoShowDialog = true) }
        }
    }
}
