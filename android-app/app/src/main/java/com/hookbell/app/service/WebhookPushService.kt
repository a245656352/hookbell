package com.hookbell.app.service

import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.hookbell.app.data.ApiClient
import com.hookbell.app.data.AppReleaseInfo
import com.hookbell.app.data.SettingsStore
import com.hookbell.app.data.WebhookMessage
import com.hookbell.app.data.WsEnvelope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.decodeFromString
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import kotlin.math.min

enum class ConnectionState {
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
    ERROR
}

object PushBus {
    private val _connectionState = MutableStateFlow(ConnectionState.DISCONNECTED)
    val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    private val _statusDetail = MutableStateFlow("未启动")
    val statusDetail: StateFlow<String> = _statusDetail.asStateFlow()

    private val _incomingMessages = MutableSharedFlow<WebhookMessage>(extraBufferCapacity = 64)
    val incomingMessages: SharedFlow<WebhookMessage> = _incomingMessages.asSharedFlow()

    private val _appUpdates = MutableSharedFlow<AppReleaseInfo>(extraBufferCapacity = 8)
    val appUpdates: SharedFlow<AppReleaseInfo> = _appUpdates.asSharedFlow()

    fun updateState(state: ConnectionState, detail: String) {
        _connectionState.value = state
        _statusDetail.value = detail
    }

    fun emitMessage(msg: WebhookMessage) {
        _incomingMessages.tryEmit(msg)
    }

    fun emitAppUpdate(release: AppReleaseInfo) {
        _appUpdates.tryEmit(release)
    }
}

class WebhookPushService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var settingsStore: SettingsStore
    private val apiClient = ApiClient()

    private var webSocket: WebSocket? = null
    private var reconnectJob: Job? = null
    private var reconnectAttempt = 0
    private var isStopped = false

    override fun onCreate() {
        super.onCreate()
        settingsStore = SettingsStore(this)
        NotificationHelper.createChannels(this)
        startForegroundCompat("正在初始化推送连接...")
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            isStopped = true
            disconnectSocket()
            PushBus.updateState(ConnectionState.DISCONNECTED, "服务已停止")
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        isStopped = false
        reconnectAttempt = 0
        connectNow()
        return START_STICKY
    }

    override fun onDestroy() {
        isStopped = true
        disconnectSocket()
        serviceScope.cancel()
        PushBus.updateState(ConnectionState.DISCONNECTED, "已断开")
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun startForegroundCompat(text: String) {
        val notification = NotificationHelper.buildServiceNotification(this, text)
        val serviceType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
        } else {
            0
        }
        ServiceCompat.startForeground(
            this,
            NotificationHelper.NOTIFICATION_ID_SERVICE,
            notification,
            serviceType
        )
    }

    private fun updateServiceNotification(text: String) {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(
            NotificationHelper.NOTIFICATION_ID_SERVICE,
            NotificationHelper.buildServiceNotification(this, text)
        )
    }

    private fun disconnectSocket() {
        reconnectJob?.cancel()
        reconnectJob = null
        val oldSocket = webSocket
        webSocket = null
        try {
            oldSocket?.close(1000, "reconnect_or_stop")
        } catch (_: Exception) {
        }
    }

    private fun connectNow() {
        disconnectSocket()
        val config = settingsStore.loadConfig()
        if (!config.isConfigured) {
            PushBus.updateState(ConnectionState.DISCONNECTED, "尚未配置服务器地址与 Token")
            updateServiceNotification("等待配置服务器地址与 Token")
            return
        }

        PushBus.updateState(ConnectionState.CONNECTING, "正在连接中继服务器...")
        updateServiceNotification("正在连接 ${config.normalizedBaseUrl()}...")

        val request = try {
            Request.Builder().url(config.wsUrl()).build()
        } catch (e: Exception) {
            PushBus.updateState(ConnectionState.ERROR, "服务器地址格式无效: ${e.message}")
            updateServiceNotification("服务器地址格式无效")
            return
        }

        webSocket = apiClient.wsClient.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                if (webSocket !== this@WebhookPushService.webSocket) return
                reconnectAttempt = 0
                PushBus.updateState(ConnectionState.CONNECTED, "实时推送在线")
                updateServiceNotification("已连接 · 实时接收 Webhook")
                // Catch up any messages missed while offline
                serviceScope.launch { catchUpOfflineMessages() }
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                if (webSocket !== this@WebhookPushService.webSocket) return
                try {
                    val envelope = apiClient.json.decodeFromString<WsEnvelope>(text)
                    when {
                        envelope.type == "webhook" && envelope.data != null -> {
                            handleIncomingWebhook(envelope.data)
                        }
                        envelope.type == "app_update" && envelope.update != null -> {
                            val rel = envelope.update
                            if (rel.versionCode.toLong() > AppUpdater.installedVersionCode(this@WebhookPushService)) {
                                PushBus.emitAppUpdate(rel)
                                NotificationHelper.showAppUpdateNotification(this@WebhookPushService, rel)
                            }
                        }
                    }
                } catch (_: Exception) {
                }
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                if (webSocket !== this@WebhookPushService.webSocket) return
                if (!isStopped) {
                    scheduleReconnect("连接关闭 ($code)")
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                if (webSocket !== this@WebhookPushService.webSocket) return
                if (!isStopped) {
                    val errText = response?.let { "HTTP ${it.code}" } ?: (t.message ?: "网络异常")
                    scheduleReconnect("连接断开: $errText")
                }
            }
        })
    }

    private suspend fun catchUpOfflineMessages() {
        val config = settingsStore.loadConfig()
        if (!config.isConfigured) return
        val lastId = settingsStore.getLastSyncedMessageId()
        try {
            if (lastId <= 0L) {
                // First connection: seed cursor with latest message without spamming old history
                val latest = apiClient.listMessages(config, limit = 1)
                latest.items.firstOrNull()?.let { settingsStore.updateLastSyncedMessageId(it.id) }
            } else {
                val missed = apiClient.listMessages(config, sinceId = lastId, limit = 30)
                for (msg in missed.items) {
                    handleIncomingWebhook(msg)
                }
            }
        } catch (_: Exception) {
        }
    }

    private fun handleIncomingWebhook(msg: WebhookMessage) {
        settingsStore.updateLastSyncedMessageId(msg.id)
        PushBus.emitMessage(msg)
        if (!settingsStore.isChannelMuted(msg.channelId)) {
            NotificationHelper.showWebhookNotification(this, msg)
        }
    }

    private fun scheduleReconnect(reason: String) {
        if (isStopped) return
        reconnectAttempt++
        val delaySec = min(30L, 1L shl min(reconnectAttempt, 5))
        PushBus.updateState(ConnectionState.ERROR, "$reason，${delaySec}秒后重连")
        updateServiceNotification("已断开，${delaySec}秒后自动重连...")

        reconnectJob?.cancel()
        reconnectJob = serviceScope.launch {
            delay(delaySec * 1000L)
            if (!isStopped) {
                connectNow()
            }
        }
    }

    companion object {
        const val ACTION_START = "com.hookbell.app.START_PUSH"
        const val ACTION_STOP = "com.hookbell.app.STOP_PUSH"

        fun start(context: Context) {
            val intent = Intent(context, WebhookPushService::class.java).apply {
                action = ACTION_START
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, WebhookPushService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
}
