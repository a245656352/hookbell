package com.hookbell.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hookbell.app.service.AppUpdater
import com.hookbell.app.service.ConnectionState
import com.hookbell.app.ui.theme.IosColors

@Composable
fun HookBellScreen(viewModel: MainViewModel) {
    val uiState by viewModel.uiState.collectAsState()
    val ios = IosColors
    // 0: 消息, 1: 监控 (Komari), 2: 网盘 (OpenList), 3: 服务 (通道与模板), 4: 设置
    var selectedTab by rememberSaveable { mutableIntStateOf(if (uiState.config.isConfigured) 0 else 4) }
    var servicesSubTab by rememberSaveable { mutableIntStateOf(0) } // 0: 通道, 1: 模板
    var isEditingContacts by remember { mutableStateOf(false) }
    var showCreateChannelDialog by remember { mutableStateOf(false) }
    var showCreateTemplateDialog by remember { mutableStateOf(false) }
    var showCreateFolderDialog by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.toastEvent.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    // Full-screen single-service SMS stream
    val activeChannelId = uiState.activeChannelId
    if (activeChannelId != null) {
        BackHandler { viewModel.closeChannelChat() }
        val activeContact = uiState.serviceContacts.firstOrNull { it.channelId == activeChannelId }
            ?: ServiceContact(
                channelId = activeChannelId,
                name = "服务消息",
                channel = null,
                latestMessage = null,
                unreadCount = 0,
                highestPriority = "normal",
                lastActivityAt = 0L,
                pinned = false,
                muted = false,
                customEmoji = ""
            )

        ServiceChatScreen(
            contact = activeContact,
            messages = uiState.activeChannelMessages,
            selectedMessage = uiState.selectedMessage,
            onBack = { viewModel.closeChannelChat() },
            onSelectMessage = { viewModel.selectMessage(it) },
            onDeleteMessage = { viewModel.deleteMessage(it) },
            onClearMessages = { viewModel.clearChannelMessages(activeContact.channelId) },
            onSendTest = { viewModel.sendTestWebhook(it) },
            onTogglePin = { viewModel.toggleChannelPinned(it) },
            onToggleMute = { viewModel.toggleChannelMuted(it) },
            onChangeEmoji = { cid, em -> viewModel.setChannelEmoji(cid, em) }
        )
        return
    }

    val statusColor = when (uiState.connectionState) {
        ConnectionState.CONNECTED -> ios.green
        ConnectionState.CONNECTING -> ios.orange
        ConnectionState.ERROR -> ios.red
        ConnectionState.DISCONNECTED -> ios.gray
    }
    val statusText = when (uiState.connectionState) {
        ConnectionState.CONNECTED -> "在线"
        ConnectionState.CONNECTING -> "连接中"
        ConnectionState.ERROR -> "重连中"
        ConnectionState.DISCONNECTED -> "离线"
    }

    Scaffold(
        containerColor = ios.groupedBackground,
        snackbarHost = {
            SnackbarHost(snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = if (ios.isDark) Color(0xFF2C2C2E) else Color(0xFF1C1C1E),
                    contentColor = Color.White,
                    shape = RoundedCornerShape(12.dp)
                )
            }
        },
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ios.groupedBackground)
                    .statusBarsPadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp)
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(statusColor.copy(alpha = 0.13f))
                            .padding(horizontal = 9.dp, vertical = 4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(statusColor)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = statusText,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = statusColor
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        when (selectedTab) {
                            0 -> if (uiState.config.isConfigured) {
                                if (uiState.serviceContacts.isNotEmpty()) {
                                    Text(
                                        text = if (isEditingContacts) "完成" else "编辑",
                                        color = ios.blue,
                                        fontSize = 15.sp,
                                        fontWeight = if (isEditingContacts) FontWeight.SemiBold else FontWeight.Medium,
                                        modifier = Modifier.clickable { isEditingContacts = !isEditingContacts }
                                    )
                                }
                                if (!isEditingContacts && uiState.unreadCount > 0) {
                                    Text(
                                        text = "全部已读",
                                        color = ios.blue,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier.clickable { viewModel.markAllRead() }
                                    )
                                }
                                if (!isEditingContacts) {
                                    Icon(
                                        imageVector = Icons.Default.Refresh,
                                        contentDescription = "刷新",
                                        tint = ios.blue,
                                        modifier = Modifier
                                            .size(22.dp)
                                            .clickable { viewModel.refreshAll() }
                                    )
                                }
                            }
                            1 -> if (uiState.config.komariUrl.isNotBlank()) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = "刷新监控",
                                    tint = ios.blue,
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clickable { viewModel.refreshKomari(silent = false) }
                                )
                            }
                            2 -> if (uiState.config.openListUrl.isNotBlank()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.clickable { showCreateFolderDialog = true }
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = "新建文件夹", tint = ios.blue, modifier = Modifier.size(21.dp))
                                    Text("新建", color = ios.blue, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                                }
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = "强刷目录",
                                    tint = ios.blue,
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clickable { viewModel.loadOpenListDir(uiState.openListPath, refresh = true) }
                                )
                            }
                            3 -> if (uiState.config.isConfigured) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.clickable {
                                        if (servicesSubTab == 0) showCreateChannelDialog = true
                                        else showCreateTemplateDialog = true
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Add,
                                        contentDescription = "新建",
                                        tint = ios.blue,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Spacer(Modifier.width(2.dp))
                                    Text(
                                        text = if (servicesSubTab == 0) "新建通道" else "新建模板",
                                        color = ios.blue,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                }

                // Authentic iOS Large Title
                Text(
                    text = when (selectedTab) {
                        0 -> "瑞通知"
                        1 -> "服务监控"
                        2 -> "OpenList"
                        3 -> "Webhook"
                        else -> "设置"
                    },
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.5).sp,
                    color = ios.label,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 8.dp)
                )
            }
        },
        bottomBar = {
            IosBottomTabBar(
                selectedTab = selectedTab,
                unreadCount = uiState.unreadCount,
                hasUpdate = uiState.availableUpdate != null,
                onSelect = {
                    if (it != 0) isEditingContacts = false
                    selectedTab = it
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
        ) {
            when (selectedTab) {
                0 -> ContactsScreen(
                    uiState = uiState,
                    isEditing = isEditingContacts,
                    onSearchChange = { viewModel.updateSearchQuery(it) },
                    onFilterChange = { viewModel.updateContactFilter(it) },
                    onOpenContact = {
                        isEditingContacts = false
                        viewModel.openChannelChat(it)
                    },
                    onTogglePin = { viewModel.toggleChannelPinned(it) },
                    onToggleMute = { viewModel.toggleChannelMuted(it) },
                    onChangeEmoji = { cid, em -> viewModel.setChannelEmoji(cid, em) },
                    onClearChannelMessages = { viewModel.clearChannelMessages(it) },
                    onDeleteChannel = { viewModel.deleteChannel(it) },
                    onClearAllMessages = {
                        viewModel.clearAllMessages()
                        isEditingContacts = false
                    },
                    onGoSettings = { selectedTab = 4 },
                    onGoServices = { selectedTab = 3 }
                )
                1 -> MonitorScreen(
                    uiState = uiState,
                    onRefresh = { silent -> viewModel.refreshKomari(silent) },
                    onGoSettings = { selectedTab = 4 }
                )
                2 -> OpenListScreen(
                    uiState = uiState,
                    showCreateFolderDialog = showCreateFolderDialog,
                    onDismissCreateFolder = { showCreateFolderDialog = false },
                    onLoadPath = { path, refresh -> viewModel.loadOpenListDir(path, refresh) },
                    onNavigateUp = { viewModel.navigateOpenListUp() },
                    onSelectFile = { viewModel.openOpenListFile(it) },
                    onDismissFileDialog = { viewModel.dismissOpenListFile() },
                    onCreateFolder = { viewModel.createOpenListFolder(it) },
                    onGoSettings = { selectedTab = 4 }
                )
                3 -> Column(modifier = Modifier.fillMaxSize()) {
                    IosSegmentedControl(
                        items = listOf(
                            "Webhook 通道 (${uiState.channels.size})",
                            "解析模板 (${uiState.templates.size})"
                        ),
                        selectedIndex = servicesSubTab,
                        onSelect = { servicesSubTab = it },
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                    )
                    Box(modifier = Modifier.weight(1f)) {
                        if (servicesSubTab == 0) {
                            ChannelsScreen(
                                uiState = uiState,
                                showCreateDialog = showCreateChannelDialog,
                                onDismissCreateDialog = { showCreateChannelDialog = false },
                                onRequestCreate = { showCreateChannelDialog = true },
                                onCreateChannel = { n, p, t, s -> viewModel.createChannel(n, p, t, s) },
                                onSendTest = { viewModel.sendTestWebhook(it) },
                                onRotateKey = { viewModel.rotateChannelKey(it) },
                                onDeleteChannel = { viewModel.deleteChannel(it) }
                            )
                        } else {
                            TemplatesScreen(
                                uiState = uiState,
                                showCreateDialog = showCreateTemplateDialog,
                                onDismissCreateDialog = { showCreateTemplateDialog = false },
                                onCreateTemplate = { viewModel.createTemplate(it) },
                                onDeleteTemplate = { viewModel.deleteTemplate(it) }
                            )
                        }
                    }
                }
                else -> SettingsScreen(
                    uiState = uiState,
                    onLogin = { url, user, pass, dev ->
                        viewModel.loginWithAccount(url, user, pass, dev) {
                            selectedTab = 0
                        }
                    },
                    onRegister = { url, user, pass, display, dev ->
                        viewModel.registerAccount(url, user, pass, display, dev) {
                            selectedTab = 3
                        }
                    },
                    onLogout = { viewModel.logoutAccount() },
                    onUpdateProfile = { display, curP, newP ->
                        viewModel.updateUserProfile(display, curP, newP)
                    },
                    onSaveAndConnect = { url, tk, dev, bg ->
                        viewModel.saveAndConnect(url, tk, dev, bg)
                    },
                    onSaveExternalServices = { komari, olUrl, olUser, olPass ->
                        viewModel.saveExternalServices(komari, olUrl, olUser, olPass)
                    },
                    onSyncExternalServices = { viewModel.syncUserProfileFromServer(forceServices = true) },
                    onToggleBackground = { viewModel.toggleBackgroundService(it) },
                    onCheckUpdate = { viewModel.openUpdateDialog() }
                )
            }
        }
    }

    // Global iOS Flat OTA Update Modal
    val updateInfo = uiState.availableUpdate
    if (uiState.showUpdateDialog && updateInfo != null) {
        val progress = uiState.updateDownloadProgress
        val isDownloading = progress != null
        AlertDialog(
            onDismissRequest = { viewModel.dismissUpdateDialog() },
            containerColor = ios.cardBackground,
            shape = RoundedCornerShape(16.dp),
            title = {
                Column {
                    Text(
                        text = "发现新版本 v${updateInfo.versionName}",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = ios.label
                    )
                    if (updateInfo.size > 0L) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "安装包大小：${AppUpdater.formatFileSize(updateInfo.size)}",
                            fontSize = 12.5.sp,
                            color = ios.secondaryLabel
                        )
                    }
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = updateInfo.changelog.ifBlank { "包含体验优化与新功能，建议立即更新。" },
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                        color = ios.label.copy(alpha = 0.88f)
                    )
                    if (isDownloading) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            LinearProgressIndicator(
                                progress = { progress.coerceIn(0f, 1f) },
                                color = ios.blue,
                                trackColor = ios.fillBackground,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(999.dp))
                            )
                            Text(
                                text = "正在下载安装包 ${(progress * 100).toInt()}%...",
                                fontSize = 12.5.sp,
                                color = ios.secondaryLabel
                            )
                        }
                    }
                }
            },
            confirmButton = {
                if (!isDownloading) {
                    TextButton(onClick = { viewModel.downloadAndInstallUpdate() }) {
                        Text("立即更新", color = ios.blue, fontWeight = FontWeight.SemiBold)
                    }
                }
            },
            dismissButton = {
                if (!isDownloading) {
                    TextButton(onClick = { viewModel.dismissUpdateDialog() }) {
                        Text("稍后再说", color = ios.secondaryLabel)
                    }
                }
            }
        )
    }
}

@Composable
private fun IosBottomTabBar(
    selectedTab: Int,
    unreadCount: Int,
    hasUpdate: Boolean,
    onSelect: (Int) -> Unit
) {
    val ios = IosColors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(ios.barBackground)
            .navigationBarsPadding()
    ) {
        IosHairlineDivider()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IosTabItem(
                label = "消息",
                selected = selectedTab == 0,
                selectedIcon = Icons.Filled.ChatBubble,
                unselectedIcon = Icons.Outlined.ChatBubbleOutline,
                badgeCount = unreadCount,
                onClick = { onSelect(0) },
                modifier = Modifier.weight(1f)
            )
            IosTabItem(
                label = "监控",
                selected = selectedTab == 1,
                selectedIcon = Icons.Filled.Dns,
                unselectedIcon = Icons.Outlined.Dns,
                badgeCount = 0,
                onClick = { onSelect(1) },
                modifier = Modifier.weight(1f)
            )
            IosTabItem(
                label = "网盘",
                selected = selectedTab == 2,
                selectedIcon = Icons.Filled.Cloud,
                unselectedIcon = Icons.Outlined.Cloud,
                badgeCount = 0,
                onClick = { onSelect(2) },
                modifier = Modifier.weight(1f)
            )
            IosTabItem(
                label = "服务",
                selected = selectedTab == 3,
                selectedIcon = Icons.Filled.GridView,
                unselectedIcon = Icons.Outlined.GridView,
                badgeCount = 0,
                onClick = { onSelect(3) },
                modifier = Modifier.weight(1f)
            )
            IosTabItem(
                label = "设置",
                selected = selectedTab == 4,
                selectedIcon = Icons.Filled.Settings,
                unselectedIcon = Icons.Outlined.Settings,
                badgeCount = if (hasUpdate) 1 else 0,
                onClick = { onSelect(4) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun IosTabItem(
    label: String,
    selected: Boolean,
    selectedIcon: ImageVector,
    unselectedIcon: ImageVector,
    badgeCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ios = IosColors
    val tint = if (selected) ios.blue else ios.gray
    Column(
        modifier = modifier
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(contentAlignment = Alignment.TopEnd) {
            Icon(
                imageVector = if (selected) selectedIcon else unselectedIcon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(23.dp)
            )
            if (badgeCount > 0) {
                Box(
                    modifier = Modifier
                        .offset(x = 9.dp, y = (-4).dp)
                        .defaultMinSize(minWidth = 17.dp, minHeight = 17.dp)
                        .clip(CircleShape)
                        .background(ios.red)
                        .padding(horizontal = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (badgeCount > 99) "99+" else "$badgeCount",
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            fontSize = 10.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = tint
        )
    }
}
