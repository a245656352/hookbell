package com.hookbell.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.hookbell.app.BuildConfig
import com.hookbell.app.data.ApiClient
import com.hookbell.app.data.AppReleaseInfo
import com.hookbell.app.data.ChannelItem
import com.hookbell.app.data.ChannelLocalPrefs
import com.hookbell.app.data.CreateChannelRequest
import com.hookbell.app.data.CreateTemplateRequest
import com.hookbell.app.data.ExternalServicesClient
import com.hookbell.app.data.KomariServerStatus
import com.hookbell.app.data.OpenListFsItem
import com.hookbell.app.data.OpenListGetData
import com.hookbell.app.data.ServerConfig
import com.hookbell.app.data.SettingsStore
import com.hookbell.app.data.TemplateRule
import com.hookbell.app.data.UpdateProfileRequest
import com.hookbell.app.data.UserProfile
import com.hookbell.app.data.WebhookMessage
import com.hookbell.app.service.AppUpdater
import com.hookbell.app.service.ConnectionState
import com.hookbell.app.service.NotificationHelper
import com.hookbell.app.service.PushBus
import com.hookbell.app.service.WebhookPushService
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ServiceContact(
    val channelId: String,
    val name: String,
    val channel: ChannelItem?,
    val latestMessage: WebhookMessage?,
    val unreadCount: Int,
    val highestPriority: String,
    val lastActivityAt: Long,
    val pinned: Boolean,
    val muted: Boolean,
    val customEmoji: String
)

data class HookBellUiState(
    val config: ServerConfig = ServerConfig(),
    val messages: List<WebhookMessage> = emptyList(),
    val channels: List<ChannelItem> = emptyList(),
    val templates: List<TemplateRule> = emptyList(),
    val channelPrefs: Map<String, ChannelLocalPrefs> = emptyMap(),
    val unreadCount: Int = 0,
    val activeChannelId: String? = null,
    val activeChannelMessages: List<WebhookMessage> = emptyList(),
    val selectedMessage: WebhookMessage? = null,
    val contactFilter: String = "all", // "all" | "unread" | "urgent"
    val searchQuery: String = "",
    val isLoading: Boolean = false,
    val isAuthLoading: Boolean = false,
    val connectionState: ConnectionState = ConnectionState.DISCONNECTED,
    val statusDetail: String = "未连接",
    val availableUpdate: AppReleaseInfo? = null,
    val showUpdateDialog: Boolean = false,
    val isCheckingUpdate: Boolean = false,
    val updateDownloadProgress: Float? = null,
    // Komari Monitor state
    val komariServers: List<KomariServerStatus> = emptyList(),
    val komariLoading: Boolean = false,
    val komariError: String? = null,
    // OpenList state
    val openListPath: String = "/",
    val openListItems: List<OpenListFsItem> = emptyList(),
    val openListLoading: Boolean = false,
    val openListError: String? = null,
    val selectedOpenListFile: OpenListGetData? = null
) {
    val serviceContacts: List<ServiceContact>
        get() = buildServiceContacts(channels, messages, channelPrefs)
}

private fun priorityRank(p: String): Int = when (p.lowercase()) {
    "urgent" -> 4
    "high" -> 3
    "normal" -> 2
    "low" -> 1
    else -> 2
}

private fun msgChannelKey(msg: WebhookMessage): String {
    return msg.channelId?.takeIf { it.isNotBlank() }
        ?: "_name_${msg.channelName.ifBlank { "default" }}"
}

private fun buildServiceContacts(
    channels: List<ChannelItem>,
    messages: List<WebhookMessage>,
    prefsMap: Map<String, ChannelLocalPrefs>
): List<ServiceContact> {
    val grouped = messages.groupBy { msgChannelKey(it) }
    val seenIds = mutableSetOf<String>()
    val result = mutableListOf<ServiceContact>()

    fun makeContact(
        channelId: String,
        name: String,
        channel: ChannelItem?,
        msgs: List<WebhookMessage>
    ): ServiceContact {
        val sortedMsgs = msgs.sortedByDescending { it.createdAt }
        val latest = sortedMsgs.firstOrNull()
        val unreadMsgs = sortedMsgs.filter { !it.isRead }
        val highestPriority = when {
            unreadMsgs.isNotEmpty() -> unreadMsgs.maxByOrNull { priorityRank(it.priority) }?.priority ?: "normal"
            latest != null -> latest.priority
            else -> channel?.defaultPriority ?: "normal"
        }
        val prefs = prefsMap[channelId] ?: ChannelLocalPrefs()
        return ServiceContact(
            channelId = channelId,
            name = name.ifBlank { "未命名服务" },
            channel = channel,
            latestMessage = latest,
            unreadCount = unreadMsgs.size,
            highestPriority = highestPriority,
            lastActivityAt = latest?.createdAt ?: channel?.createdAt ?: 0L,
            pinned = prefs.pinned,
            muted = prefs.muted,
            customEmoji = prefs.customEmoji
        )
    }

    for (ch in channels) {
        seenIds.add(ch.id)
        val msgs = grouped[ch.id].orEmpty()
        result.add(makeContact(ch.id, ch.name, ch, msgs))
    }

    for ((cid, msgs) in grouped) {
        if (cid !in seenIds) {
            val fallbackName = msgs.firstOrNull()?.channelName?.ifBlank { "历史服务" } ?: "历史服务"
            result.add(makeContact(cid, fallbackName, null, msgs))
        }
    }

    return result.sortedWith(
        compareByDescending<ServiceContact> { it.pinned }
            .thenByDescending { it.lastActivityAt }
            .thenBy { it.name }
    )
}

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val settingsStore = SettingsStore(application)
    private val apiClient = ApiClient()
    private val externalClient = ExternalServicesClient()

    private val _uiState = MutableStateFlow(
        HookBellUiState(
            config = settingsStore.loadConfig(),
            channelPrefs = settingsStore.loadChannelPrefs()
        )
    )
    val uiState: StateFlow<HookBellUiState> = _uiState.asStateFlow()

    private val _toastEvent = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val toastEvent: SharedFlow<String> = _toastEvent.asSharedFlow()

    private var lastAutoUpdateCheckAt: Long = 0L

    init {
        observePushBus()
        val cfg = settingsStore.loadConfig()
        if (cfg.isConfigured) {
            if (cfg.backgroundServiceEnabled) {
                WebhookPushService.start(application)
            }
            refreshAll()
            syncUserProfileFromServer(forceServices = false)
            checkForUpdate(silent = true, autoOpenDialog = false)
        }
    }

    private fun observePushBus() {
        viewModelScope.launch {
            PushBus.appUpdates.collect { release ->
                val currentCode = AppUpdater.installedVersionCode(getApplication())
                if (release.versionCode.toLong() > currentCode) {
                    _uiState.update { cur ->
                        val existingCode = cur.availableUpdate?.versionCode ?: 0
                        val best = if (release.versionCode >= existingCode) release else cur.availableUpdate
                        cur.copy(availableUpdate = best, showUpdateDialog = true)
                    }
                }
            }
        }
        viewModelScope.launch {
            PushBus.connectionState.collect { state ->
                _uiState.update { it.copy(connectionState = state) }
                if (state == ConnectionState.CONNECTED) {
                    onAppForegrounded()
                }
            }
        }
        viewModelScope.launch {
            PushBus.statusDetail.collect { detail ->
                _uiState.update { it.copy(statusDetail = detail) }
            }
        }
        viewModelScope.launch {
            PushBus.incomingMessages.collect { incoming ->
                val activeId = _uiState.value.activeChannelId
                val incomingCid = msgChannelKey(incoming)
                val isViewingThisChat = activeId != null && activeId == incomingCid
                val finalMsg = if (isViewingThisChat) incoming.copy(isRead = true) else incoming

                _uiState.update { current ->
                    val updatedAll = if (current.messages.any { it.id == finalMsg.id }) {
                        current.messages
                    } else {
                        listOf(finalMsg) + current.messages
                    }
                    val updatedActive = if (isViewingThisChat) {
                        if (current.activeChannelMessages.any { it.id == finalMsg.id }) {
                            current.activeChannelMessages
                        } else {
                            (current.activeChannelMessages + finalMsg).sortedBy { it.createdAt }
                        }
                    } else {
                        current.activeChannelMessages
                    }
                    current.copy(
                        messages = updatedAll,
                        activeChannelMessages = updatedActive,
                        unreadCount = updatedAll.count { !it.isRead }
                    )
                }

                if (isViewingThisChat) {
                    val cfg = _uiState.value.config
                    if (cfg.isConfigured) {
                        viewModelScope.launch {
                            try {
                                apiClient.markMessageRead(cfg, incoming.id)
                            } catch (_: Exception) {
                            }
                        }
                    }
                }
            }
        }
    }

    fun refreshAll() {
        val cfg = _uiState.value.config
        if (!cfg.isConfigured) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            try {
                val msgRes = apiClient.listMessages(config = cfg, limit = 200)
                val chRes = apiClient.listChannels(cfg)
                val tplRes = apiClient.listTemplates(cfg)
                msgRes.items.firstOrNull()?.let { settingsStore.updateLastSyncedMessageId(it.id) }

                val activeId = _uiState.value.activeChannelId
                val activeMsgs = if (activeId != null) {
                    msgRes.items.filter { msgChannelKey(it) == activeId }.sortedBy { it.createdAt }
                } else {
                    emptyList()
                }

                _uiState.update {
                    it.copy(
                        messages = msgRes.items,
                        unreadCount = msgRes.items.count { m -> !m.isRead },
                        channels = chRes.items,
                        templates = tplRes.items,
                        activeChannelMessages = activeMsgs,
                        isLoading = false
                    )
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false) }
                _toastEvent.tryEmit("同步失败: ${e.message}")
            }
        }
    }

    fun updateContactFilter(filter: String) {
        _uiState.update { it.copy(contactFilter = filter) }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun openChannelChat(channelId: String) {
        NotificationHelper.clearChannelNotification(getApplication(), channelId)
        val current = _uiState.value
        val localMsgs = current.messages
            .filter { msgChannelKey(it) == channelId }
            .sortedBy { it.createdAt }
        val unreadToMark = localMsgs.filter { !it.isRead }

        // Optimistically mark all unread messages of this service as read
        val markedIds = unreadToMark.map { it.id }.toSet()
        val updatedAll = current.messages.map {
            if (it.id in markedIds) it.copy(isRead = true) else it
        }
        val updatedLocal = localMsgs.map {
            if (it.id in markedIds) it.copy(isRead = true) else it
        }

        _uiState.update {
            it.copy(
                activeChannelId = channelId,
                messages = updatedAll,
                activeChannelMessages = updatedLocal,
                unreadCount = updatedAll.count { m -> !m.isRead }
            )
        }

        val cfg = current.config
        if (!cfg.isConfigured) return

        // Persist read state & fetch full history for this channel
        viewModelScope.launch {
            for (m in unreadToMark) {
                try {
                    apiClient.markMessageRead(cfg, m.id)
                } catch (_: Exception) {
                }
            }
            if (!channelId.startsWith("_name_")) {
                try {
                    val res = apiClient.listMessages(cfg, channelId = channelId, limit = 100)
                    val fetchedUnread = res.items.filter { !it.isRead }
                    for (m in fetchedUnread) {
                        try {
                            apiClient.markMessageRead(cfg, m.id)
                        } catch (_: Exception) {
                        }
                    }
                    val normalized = res.items.map { it.copy(isRead = true) }.sortedBy { it.createdAt }
                    _uiState.update { state ->
                        if (state.activeChannelId != channelId) state
                        else state.copy(activeChannelMessages = normalized)
                    }
                } catch (_: Exception) {
                }
            }
        }
    }

    fun closeChannelChat() {
        _uiState.update { it.copy(activeChannelId = null, selectedMessage = null) }
    }

    fun toggleChannelPinned(channelId: String) {
        updateLocalPrefs(channelId) { it.copy(pinned = !it.pinned) }
        val isPinned = _uiState.value.channelPrefs[channelId]?.pinned == true
        _toastEvent.tryEmit(if (isPinned) "已置顶该服务" else "已取消置顶")
    }

    fun toggleChannelMuted(channelId: String) {
        updateLocalPrefs(channelId) { it.copy(muted = !it.muted) }
        val isMuted = _uiState.value.channelPrefs[channelId]?.muted == true
        _toastEvent.tryEmit(if (isMuted) "已设为消息免打扰" else "已恢复提醒通知")
    }

    fun setChannelEmoji(channelId: String, emoji: String) {
        updateLocalPrefs(channelId) { it.copy(customEmoji = emoji) }
        _toastEvent.tryEmit("已更新服务头像")
    }

    private fun updateLocalPrefs(channelId: String, transform: (ChannelLocalPrefs) -> ChannelLocalPrefs) {
        val currentMap = _uiState.value.channelPrefs.toMutableMap()
        val prev = currentMap[channelId] ?: ChannelLocalPrefs()
        currentMap[channelId] = transform(prev)
        settingsStore.saveChannelPrefs(currentMap)
        _uiState.update { it.copy(channelPrefs = currentMap) }
        val cfg = _uiState.value.config
        if (cfg.isConfigured) {
            viewModelScope.launch {
                try {
                    apiClient.updateMe(cfg, UpdateProfileRequest(channelPrefs = currentMap))
                } catch (_: Exception) {
                }
            }
        }
    }

    fun selectMessage(msg: WebhookMessage?) {
        _uiState.update { it.copy(selectedMessage = msg) }
        if (msg != null && !msg.isRead) {
            markRead(msg.id)
        }
    }

    fun openMessageById(id: Long) {
        val found = _uiState.value.messages.firstOrNull { it.id == id }
        if (found != null) {
            openChannelChat(msgChannelKey(found))
        } else {
            refreshAll()
        }
    }

    private fun markRead(id: Long) {
        val cfg = _uiState.value.config
        if (!cfg.isConfigured) return
        viewModelScope.launch {
            try {
                apiClient.markMessageRead(cfg, id)
                _uiState.update { state ->
                    val updated = state.messages.map {
                        if (it.id == id) it.copy(isRead = true) else it
                    }
                    state.copy(
                        messages = updated,
                        unreadCount = updated.count { !it.isRead },
                        selectedMessage = state.selectedMessage?.let {
                            if (it.id == id) it.copy(isRead = true) else it
                        }
                    )
                }
            } catch (_: Exception) {
            }
        }
    }

    fun markAllRead() {
        val cfg = _uiState.value.config
        if (!cfg.isConfigured) return
        viewModelScope.launch {
            try {
                apiClient.markAllRead(cfg)
                NotificationHelper.clearAllSmsConversations(getApplication())
                _uiState.update { state ->
                    state.copy(
                        messages = state.messages.map { it.copy(isRead = true) },
                        activeChannelMessages = state.activeChannelMessages.map { it.copy(isRead = true) },
                        unreadCount = 0
                    )
                }
                _toastEvent.tryEmit("已全部标记为已读")
            } catch (e: Exception) {
                _toastEvent.tryEmit("操作失败: ${e.message}")
            }
        }
    }

    fun deleteMessage(id: Long) {
        val cfg = _uiState.value.config
        if (!cfg.isConfigured) return
        viewModelScope.launch {
            try {
                apiClient.deleteMessage(cfg, id)
                _uiState.update { state ->
                    val updatedAll = state.messages.filterNot { it.id == id }
                    val updatedActive = state.activeChannelMessages.filterNot { it.id == id }
                    state.copy(
                        messages = updatedAll,
                        activeChannelMessages = updatedActive,
                        unreadCount = updatedAll.count { !it.isRead },
                        selectedMessage = if (state.selectedMessage?.id == id) null else state.selectedMessage
                    )
                }
                _toastEvent.tryEmit("消息已删除")
            } catch (e: Exception) {
                _toastEvent.tryEmit("删除失败: ${e.message}")
            }
        }
    }

    fun clearChannelMessages(channelId: String) {
        val cfg = _uiState.value.config
        if (!cfg.isConfigured) return
        viewModelScope.launch {
            try {
                if (channelId.startsWith("_name_")) {
                    val toDelete = _uiState.value.messages.filter { msgChannelKey(it) == channelId }
                    for (m in toDelete) {
                        apiClient.deleteMessage(cfg, m.id)
                    }
                } else {
                    apiClient.clearMessages(cfg, channelId)
                }
                _uiState.update { state ->
                    val updatedAll = state.messages.filterNot { msgChannelKey(it) == channelId }
                    val updatedActive = if (state.activeChannelId == channelId) emptyList() else state.activeChannelMessages
                    state.copy(
                        messages = updatedAll,
                        activeChannelMessages = updatedActive,
                        unreadCount = updatedAll.count { !it.isRead },
                        selectedMessage = if (state.activeChannelId == channelId) null else state.selectedMessage
                    )
                }
                _toastEvent.tryEmit("已清空该服务消息")
            } catch (e: Exception) {
                _toastEvent.tryEmit("清空失败: ${e.message}")
            }
        }
    }

    fun clearAllMessages() {
        val cfg = _uiState.value.config
        if (!cfg.isConfigured) return
        viewModelScope.launch {
            try {
                apiClient.clearMessages(cfg, null)
                _uiState.update { state ->
                    state.copy(
                        messages = emptyList(),
                        activeChannelMessages = emptyList(),
                        unreadCount = 0,
                        selectedMessage = null
                    )
                }
                _toastEvent.tryEmit("已清空全部消息")
            } catch (e: Exception) {
                _toastEvent.tryEmit("清空失败: ${e.message}")
            }
        }
    }

    fun createChannel(name: String, priority: String, templateId: String?, secret: String) {
        val cfg = _uiState.value.config
        if (!cfg.isConfigured) return
        viewModelScope.launch {
            try {
                apiClient.createChannel(
                    cfg,
                    CreateChannelRequest(
                        name = name.trim(),
                        defaultPriority = priority,
                        templateId = templateId,
                        secret = secret.trim()
                    )
                )
                refreshAll()
                _toastEvent.tryEmit("服务通道已创建")
            } catch (e: Exception) {
                _toastEvent.tryEmit("创建通道失败: ${e.message}")
            }
        }
    }

    fun sendTestWebhook(channelId: String) {
        val cfg = _uiState.value.config
        if (!cfg.isConfigured) return
        viewModelScope.launch {
            try {
                apiClient.sendTestWebhook(cfg, channelId)
                _toastEvent.tryEmit("测试通知已发出")
            } catch (e: Exception) {
                _toastEvent.tryEmit("发送测试失败: ${e.message}")
            }
        }
    }

    fun rotateChannelKey(channelId: String) {
        val cfg = _uiState.value.config
        if (!cfg.isConfigured) return
        viewModelScope.launch {
            try {
                apiClient.rotateChannelKey(cfg, channelId)
                refreshAll()
                _toastEvent.tryEmit("Webhook 密钥已重置")
            } catch (e: Exception) {
                _toastEvent.tryEmit("重置失败: ${e.message}")
            }
        }
    }

    fun deleteChannel(channelId: String) {
        val cfg = _uiState.value.config
        if (!cfg.isConfigured) return
        viewModelScope.launch {
            try {
                apiClient.deleteChannel(cfg, channelId)
                if (_uiState.value.activeChannelId == channelId) {
                    closeChannelChat()
                }
                refreshAll()
                _toastEvent.tryEmit("通道已删除")
            } catch (e: Exception) {
                _toastEvent.tryEmit("删除失败: ${e.message}")
            }
        }
    }

    fun createTemplate(req: CreateTemplateRequest) {
        val cfg = _uiState.value.config
        if (!cfg.isConfigured) return
        viewModelScope.launch {
            try {
                apiClient.createTemplate(cfg, req)
                refreshAll()
                _toastEvent.tryEmit("模板已保存")
            } catch (e: Exception) {
                _toastEvent.tryEmit("保存模板失败: ${e.message}")
            }
        }
    }

    fun deleteTemplate(id: String) {
        val cfg = _uiState.value.config
        if (!cfg.isConfigured) return
        viewModelScope.launch {
            try {
                apiClient.deleteTemplate(cfg, id)
                refreshAll()
                _toastEvent.tryEmit("模板已删除")
            } catch (e: Exception) {
                _toastEvent.tryEmit("删除模板失败: ${e.message}")
            }
        }
    }

    private fun applyUserProfile(profile: UserProfile, forceServices: Boolean = false) {
        val cur = _uiState.value.config
        val svc = profile.settings
        val merged = cur.copy(
            username = profile.username.ifBlank { cur.username },
            displayName = profile.displayName.ifBlank { profile.username.ifBlank { cur.displayName } },
            userRole = profile.role.ifBlank { cur.userRole },
            komariUrl = if (forceServices || cur.komariUrl.isBlank()) svc.komariUrl.ifBlank { cur.komariUrl } else cur.komariUrl,
            openListUrl = if (forceServices || cur.openListUrl.isBlank()) svc.openListUrl.ifBlank { cur.openListUrl } else cur.openListUrl,
            openListUsername = if (forceServices || cur.openListUsername.isBlank()) svc.openListUsername.ifBlank { cur.openListUsername } else cur.openListUsername,
            openListPassword = if (forceServices || cur.openListPassword.isBlank()) svc.openListPassword.ifBlank { cur.openListPassword } else cur.openListPassword
        )
        settingsStore.saveConfig(merged)

        val mergedPrefs = if (svc.channelPrefs.isNotEmpty()) {
            val combined = _uiState.value.channelPrefs.toMutableMap()
            for ((k, v) in svc.channelPrefs) {
                if (forceServices || k !in combined) {
                    combined[k] = v
                }
            }
            settingsStore.saveChannelPrefs(combined)
            combined
        } else {
            _uiState.value.channelPrefs
        }

        _uiState.update { it.copy(config = merged, channelPrefs = mergedPrefs) }
    }

    fun syncUserProfileFromServer(forceServices: Boolean = false) {
        val cfg = _uiState.value.config
        if (!cfg.isConfigured) return
        viewModelScope.launch {
            try {
                val profile = apiClient.getMe(cfg)
                if (profile != null) {
                    applyUserProfile(profile, forceServices = forceServices)
                    if (forceServices) _toastEvent.tryEmit("已从服务器同步账号配置")
                } else {
                    syncIntegratedServicesIfNeeded(force = forceServices)
                }
            } catch (_: Exception) {
                syncIntegratedServicesIfNeeded(force = forceServices)
            }
        }
    }

    private fun resolveServerUrl(input: String): String {
        val trimmed = input.trim().trimEnd('/')
        if (trimmed.isNotBlank()) return trimmed
        return BuildConfig.DEFAULT_SERVER_URL.trim().trimEnd('/')
    }

    fun loginWithAccount(
        serverUrl: String,
        username: String,
        password: String,
        deviceName: String,
        onSuccess: () -> Unit = {}
    ) {
        val cleanUrl = resolveServerUrl(serverUrl)
        if (cleanUrl.isBlank()) {
            _toastEvent.tryEmit("请先设置服务器地址")
            return
        }
        if (username.isBlank() || password.isBlank()) {
            _toastEvent.tryEmit("请输入用户名和密码")
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isAuthLoading = true) }
            try {
                val res = apiClient.login(cleanUrl, username, password)
                if (!res.ok || res.token.isBlank()) {
                    throw IllegalStateException(res.error ?: "登录失败")
                }
                val profile = res.user
                val bgEnabled = _uiState.value.config.backgroundServiceEnabled
                val newCfg = ServerConfig(
                    serverUrl = cleanUrl,
                    apiToken = res.token,
                    deviceName = deviceName.trim().ifBlank { "Android" },
                    backgroundServiceEnabled = bgEnabled,
                    username = profile?.username ?: username.trim(),
                    displayName = profile?.displayName ?: username.trim(),
                    userRole = profile?.role ?: "user",
                    komariUrl = profile?.settings?.komariUrl ?: "",
                    openListUrl = profile?.settings?.openListUrl ?: "",
                    openListUsername = profile?.settings?.openListUsername ?: "",
                    openListPassword = profile?.settings?.openListPassword ?: ""
                )
                settingsStore.saveConfig(newCfg)
                val serverPrefs = profile?.settings?.channelPrefs.orEmpty()
                settingsStore.saveChannelPrefs(serverPrefs)
                _uiState.update {
                    it.copy(
                        config = newCfg,
                        channelPrefs = serverPrefs,
                        isAuthLoading = false,
                        komariServers = emptyList(),
                        openListItems = emptyList(),
                        openListPath = "/"
                    )
                }
                if (bgEnabled) WebhookPushService.start(getApplication())
                refreshAll()
                checkForUpdate(silent = true, autoOpenDialog = false)
                _toastEvent.tryEmit("登录成功，已同步云端数据")
                onSuccess()
            } catch (e: Exception) {
                _uiState.update { it.copy(isAuthLoading = false) }
                _toastEvent.tryEmit("登录失败: ${e.message}")
            }
        }
    }

    fun registerAccount(
        serverUrl: String,
        username: String,
        password: String,
        displayName: String,
        deviceName: String,
        onSuccess: () -> Unit = {}
    ) {
        val cleanUrl = resolveServerUrl(serverUrl)
        if (cleanUrl.isBlank()) {
            _toastEvent.tryEmit("请先设置服务器地址")
            return
        }
        if (username.isBlank() || password.isBlank()) {
            _toastEvent.tryEmit("请输入用户名和密码")
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isAuthLoading = true) }
            try {
                val res = apiClient.register(cleanUrl, username, password, displayName)
                if (!res.ok || res.token.isBlank()) {
                    throw IllegalStateException(res.error ?: "注册失败")
                }
                val profile = res.user
                val bgEnabled = _uiState.value.config.backgroundServiceEnabled
                val newCfg = ServerConfig(
                    serverUrl = cleanUrl,
                    apiToken = res.token,
                    deviceName = deviceName.trim().ifBlank { "Android" },
                    backgroundServiceEnabled = bgEnabled,
                    username = profile?.username ?: username.trim(),
                    displayName = profile?.displayName ?: displayName.trim().ifBlank { username.trim() },
                    userRole = profile?.role ?: "user"
                )
                settingsStore.saveConfig(newCfg)
                settingsStore.saveChannelPrefs(emptyMap())
                _uiState.update {
                    it.copy(
                        config = newCfg,
                        channelPrefs = emptyMap(),
                        isAuthLoading = false,
                        komariServers = emptyList(),
                        openListItems = emptyList(),
                        openListPath = "/"
                    )
                }
                if (bgEnabled) WebhookPushService.start(getApplication())
                refreshAll()
                _toastEvent.tryEmit("注册成功！已生成你的专属推送链接")
                onSuccess()
            } catch (e: Exception) {
                _uiState.update { it.copy(isAuthLoading = false) }
                _toastEvent.tryEmit("注册失败: ${e.message}")
            }
        }
    }

    fun updateUserProfile(displayName: String, currentPassword: String, newPassword: String) {
        val cfg = _uiState.value.config
        if (!cfg.isConfigured) return
        viewModelScope.launch {
            try {
                val updated = apiClient.updateMe(
                    cfg,
                    UpdateProfileRequest(
                        displayName = displayName.trim().takeIf { it.isNotEmpty() },
                        currentPassword = currentPassword.takeIf { it.isNotEmpty() },
                        newPassword = newPassword.takeIf { it.isNotEmpty() }
                    )
                )
                if (updated != null) {
                    applyUserProfile(updated, forceServices = false)
                }
                _toastEvent.tryEmit(if (newPassword.isNotEmpty()) "资料与密码已更新" else "昵称已更新")
            } catch (e: Exception) {
                _toastEvent.tryEmit("更新失败: ${e.message}")
            }
        }
    }

    fun logoutAccount() {
        WebhookPushService.stop(getApplication())
        NotificationHelper.clearAllSmsConversations(getApplication())
        val cleared = settingsStore.clearSession()
        _uiState.update {
            HookBellUiState(
                config = cleared,
                connectionState = ConnectionState.DISCONNECTED,
                statusDetail = "已退出登录"
            )
        }
        _toastEvent.tryEmit("已退出当前账号")
    }

    fun saveAndConnect(serverUrl: String, apiToken: String, deviceName: String, bgEnabled: Boolean) {
        val resolvedUrl = resolveServerUrl(serverUrl)
        val updated = _uiState.value.config.copy(
            serverUrl = resolvedUrl,
            apiToken = apiToken.trim(),
            deviceName = deviceName.trim().ifBlank { "Android" },
            backgroundServiceEnabled = bgEnabled
        )
        settingsStore.saveConfig(updated)
        _uiState.update { it.copy(config = updated) }

        viewModelScope.launch {
            try {
                apiClient.getInfo(updated)
                if (bgEnabled) {
                    WebhookPushService.start(getApplication())
                } else {
                    WebhookPushService.stop(getApplication())
                }
                refreshAll()
                syncUserProfileFromServer(forceServices = false)
                _toastEvent.tryEmit("连接成功，已同步数据")
            } catch (e: Exception) {
                _toastEvent.tryEmit("连接测试失败: ${e.message}")
            }
        }
    }

    fun toggleBackgroundService(enabled: Boolean) {
        val updated = _uiState.value.config.copy(backgroundServiceEnabled = enabled)
        settingsStore.saveConfig(updated)
        _uiState.update { it.copy(config = updated) }
        if (enabled && updated.isConfigured) {
            WebhookPushService.start(getApplication())
            _toastEvent.tryEmit("已开启后台实时推送")
        } else {
            WebhookPushService.stop(getApplication())
            _toastEvent.tryEmit("已关闭后台推送服务")
        }
    }

    fun onAppForegrounded() {
        val cfg = _uiState.value.config
        if (!cfg.isConfigured) return
        val now = System.currentTimeMillis()
        if (now - lastAutoUpdateCheckAt < 30_000L) return
        lastAutoUpdateCheckAt = now
        checkForUpdate(silent = true, autoOpenDialog = false)
    }

    fun checkForUpdate(silent: Boolean = false, autoOpenDialog: Boolean = true) {
        val cfg = _uiState.value.config
        if (!cfg.isConfigured) {
            if (!silent) _toastEvent.tryEmit("请先配置中继服务器地址")
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isCheckingUpdate = true) }
            try {
                val latest = apiClient.getLatestAppRelease(cfg)
                val currentCode = AppUpdater.installedVersionCode(getApplication())
                lastAutoUpdateCheckAt = System.currentTimeMillis()
                if (latest != null && latest.versionCode.toLong() > currentCode) {
                    _uiState.update {
                        it.copy(
                            isCheckingUpdate = false,
                            availableUpdate = latest,
                            showUpdateDialog = autoOpenDialog || it.showUpdateDialog
                        )
                    }
                } else {
                    _uiState.update { it.copy(isCheckingUpdate = false, availableUpdate = null) }
                    if (!silent) _toastEvent.tryEmit("当前已是最新版本 (v${AppUpdater.installedVersionName(getApplication())})")
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(isCheckingUpdate = false) }
                if (!silent) _toastEvent.tryEmit("检查更新失败: ${e.message}")
            }
        }
    }

    fun openUpdateDialog() {
        // Always fetch latest release from server so stale cached versions are never installed
        checkForUpdate(silent = false, autoOpenDialog = true)
    }

    fun dismissUpdateDialog() {
        if (_uiState.value.updateDownloadProgress == null) {
            _uiState.update { it.copy(showUpdateDialog = false) }
        }
    }

    fun downloadAndInstallUpdate() {
        val cachedRelease = _uiState.value.availableUpdate ?: return
        if (_uiState.value.updateDownloadProgress != null) return
        val app = getApplication<Application>()
        val cfg = _uiState.value.config
        viewModelScope.launch {
            _uiState.update { it.copy(updateDownloadProgress = 0f) }
            try {
                // Re-verify latest release right before downloading so users jump straight to newest version
                val latestOnServer = if (cfg.isConfigured) {
                    try {
                        apiClient.getLatestAppRelease(cfg)
                    } catch (_: Exception) {
                        null
                    }
                } else null
                val release = if (latestOnServer != null && latestOnServer.versionCode > cachedRelease.versionCode) {
                    _uiState.update { it.copy(availableUpdate = latestOnServer) }
                    latestOnServer
                } else {
                    cachedRelease
                }

                val dest = AppUpdater.apkDestination(app, release.apkName)
                apiClient.downloadApk(release.downloadUrl, dest) { p ->
                    _uiState.update { it.copy(updateDownloadProgress = p) }
                }
                val verified = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    AppUpdater.verifyApkSha256(dest, release.sha256)
                }
                if (!verified) {
                    dest.delete()
                    _uiState.update { it.copy(updateDownloadProgress = null) }
                    _toastEvent.tryEmit("安装包 SHA-256 校验失败，已终止安装，请重试")
                    return@launch
                }
                _uiState.update { it.copy(updateDownloadProgress = null) }
                val started = AppUpdater.installApk(app, dest)
                if (started) {
                    _uiState.update { it.copy(showUpdateDialog = false) }
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(updateDownloadProgress = null) }
                _toastEvent.tryEmit("更新下载失败: ${e.message}")
            }
        }
    }

    // --- Integrated Services (Komari Monitor & OpenList) ---

    fun syncIntegratedServicesIfNeeded(force: Boolean = false) {
        val cfg = _uiState.value.config
        if (!cfg.isConfigured) return
        if (!force && cfg.komariUrl.isNotBlank() && cfg.openListUrl.isNotBlank()) return
        viewModelScope.launch {
            try {
                val remote = apiClient.getIntegratedServices(cfg) ?: return@launch
                val cur = _uiState.value.config
                val merged = cur.copy(
                    komariUrl = if (force || cur.komariUrl.isBlank()) remote.komariUrl else cur.komariUrl,
                    openListUrl = if (force || cur.openListUrl.isBlank()) remote.openListUrl else cur.openListUrl,
                    openListUsername = if (force || cur.openListUsername.isBlank()) remote.openListUsername else cur.openListUsername,
                    openListPassword = if (force || cur.openListPassword.isBlank()) remote.openListPassword else cur.openListPassword
                )
                if (merged != cur) {
                    settingsStore.saveConfig(merged)
                    _uiState.update { it.copy(config = merged) }
                }
            } catch (_: Exception) {
            }
        }
    }

    fun saveExternalServices(
        komariUrl: String,
        openListUrl: String,
        openListUsername: String,
        openListPassword: String
    ) {
        val updated = _uiState.value.config.copy(
            komariUrl = komariUrl.trim(),
            openListUrl = openListUrl.trim(),
            openListUsername = openListUsername.trim(),
            openListPassword = openListPassword
        )
        settingsStore.saveConfig(updated)
        _uiState.update {
            it.copy(
                config = updated,
                openListPath = "/",
                openListItems = emptyList(),
                openListError = null,
                komariError = null
            )
        }
        if (updated.isConfigured) {
            viewModelScope.launch {
                try {
                    apiClient.updateMe(
                        updated,
                        UpdateProfileRequest(
                            komariUrl = updated.komariUrl,
                            openListUrl = updated.openListUrl,
                            openListUsername = updated.openListUsername,
                            openListPassword = updated.openListPassword
                        )
                    )
                    _toastEvent.tryEmit("监控与网盘配置已保存并同步到服务器")
                } catch (_: Exception) {
                    _toastEvent.tryEmit("已保存到本地（云端同步稍后重试）")
                }
            }
        } else {
            _toastEvent.tryEmit("扩展服务配置已保存")
        }
    }

    fun refreshKomari(silent: Boolean = false) {
        val url = _uiState.value.config.komariUrl.trim()
        if (url.isBlank()) return
        viewModelScope.launch {
            if (!silent) _uiState.update { it.copy(komariLoading = true, komariError = null) }
            try {
                val list = externalClient.fetchKomariServers(url)
                _uiState.update { it.copy(komariServers = list, komariLoading = false, komariError = null) }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        komariLoading = false,
                        komariError = if (it.komariServers.isEmpty() || !silent) e.message else it.komariError
                    )
                }
            }
        }
    }

    fun loadOpenListDir(path: String = _uiState.value.openListPath, refresh: Boolean = false) {
        val cfg = _uiState.value.config
        if (cfg.openListUrl.isBlank()) return
        val normalized = path.ifBlank { "/" }
        viewModelScope.launch {
            _uiState.update { it.copy(openListPath = normalized, openListLoading = true, openListError = null) }
            try {
                val items = externalClient.listOpenListDir(
                    baseUrl = cfg.openListUrl,
                    username = cfg.openListUsername,
                    password = cfg.openListPassword,
                    path = normalized,
                    refresh = refresh
                )
                _uiState.update { it.copy(openListItems = items, openListLoading = false, openListError = null) }
            } catch (e: Exception) {
                _uiState.update { it.copy(openListLoading = false, openListError = e.message ?: "读取失败") }
            }
        }
    }

    fun navigateOpenListUp() {
        val cur = _uiState.value.openListPath.trimEnd('/')
        if (cur.isBlank() || cur == "/") return
        val parent = cur.substringBeforeLast('/', "").ifBlank { "/" }
        loadOpenListDir(parent, refresh = false)
    }

    fun openOpenListFile(item: OpenListFsItem) {
        val cfg = _uiState.value.config
        if (cfg.openListUrl.isBlank()) return
        val cur = _uiState.value.openListPath
        val fullPath = if (cur == "/") "/${item.name}" else "$cur/${item.name}"
        viewModelScope.launch {
            try {
                val detail = externalClient.getOpenListFile(
                    baseUrl = cfg.openListUrl,
                    username = cfg.openListUsername,
                    password = cfg.openListPassword,
                    path = fullPath
                )
                _uiState.update { it.copy(selectedOpenListFile = detail) }
            } catch (e: Exception) {
                _toastEvent.tryEmit("获取文件信息失败: ${e.message}")
            }
        }
    }

    fun dismissOpenListFile() {
        _uiState.update { it.copy(selectedOpenListFile = null) }
    }

    fun createOpenListFolder(name: String) {
        val cfg = _uiState.value.config
        if (cfg.openListUrl.isBlank() || name.isBlank()) return
        val cur = _uiState.value.openListPath
        val fullPath = if (cur == "/") "/$name" else "$cur/$name"
        viewModelScope.launch {
            try {
                externalClient.createOpenListFolder(
                    baseUrl = cfg.openListUrl,
                    username = cfg.openListUsername,
                    password = cfg.openListPassword,
                    fullPath = fullPath
                )
                _toastEvent.tryEmit("已新建文件夹: $name")
                loadOpenListDir(cur, refresh = true)
            } catch (e: Exception) {
                _toastEvent.tryEmit("新建失败: ${e.message}")
            }
        }
    }
}
