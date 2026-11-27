package com.hookbell.app.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hookbell.app.BuildConfig
import com.hookbell.app.service.AppUpdater
import com.hookbell.app.service.ConnectionState
import com.hookbell.app.ui.theme.IosColors
import com.hookbell.app.ui.theme.IosIndigo
import com.hookbell.app.ui.theme.IosOrangeLight
import com.hookbell.app.ui.theme.IosRedLight

@Composable
fun SettingsScreen(
    uiState: HookBellUiState,
    onLogin: (serverUrl: String, username: String, password: String, deviceName: String) -> Unit,
    onRegister: (serverUrl: String, username: String, password: String, displayName: String, deviceName: String) -> Unit,
    onLogout: () -> Unit,
    onUpdateProfile: (displayName: String, currentPassword: String, newPassword: String) -> Unit,
    onSaveAndConnect: (serverUrl: String, apiToken: String, deviceName: String, bgEnabled: Boolean) -> Unit,
    onSaveExternalServices: (komariUrl: String, openListUrl: String, openListUser: String, openListPass: String) -> Unit,
    onSyncExternalServices: () -> Unit,
    onToggleBackground: (Boolean) -> Unit,
    onCheckUpdate: () -> Unit
) {
    val ios = IosColors
    val context = LocalContext.current
    val builtinDefaultUrl = BuildConfig.DEFAULT_SERVER_URL.trim().trimEnd('/')
    val hasBuiltinServer = builtinDefaultUrl.isNotBlank()
    val initialCustomUrl = remember(uiState.config.serverUrl) {
        val cur = uiState.config.serverUrl.trim().trimEnd('/')
        if (hasBuiltinServer && (cur.isBlank() || cur.equals(builtinDefaultUrl, ignoreCase = true))) {
            ""
        } else {
            cur
        }
    }
    var customServerUrl by remember(initialCustomUrl) { mutableStateOf(initialCustomUrl) }
    var showCustomServerField by remember { mutableStateOf(!hasBuiltinServer) }
    var apiToken by remember(uiState.config.apiToken) { mutableStateOf(uiState.config.apiToken) }
    var deviceName by remember(uiState.config.deviceName) { mutableStateOf(uiState.config.deviceName) }
    var komariUrl by remember(uiState.config.komariUrl) { mutableStateOf(uiState.config.komariUrl) }
    var openListUrl by remember(uiState.config.openListUrl) { mutableStateOf(uiState.config.openListUrl) }
    var openListUser by remember(uiState.config.openListUsername) { mutableStateOf(uiState.config.openListUsername) }
    var openListPass by remember(uiState.config.openListPassword) { mutableStateOf(uiState.config.openListPassword) }

    // Auth form state (when logged out)
    var authMode by remember { mutableIntStateOf(0) } // 0: 登录, 1: 注册, 2: Token
    var authUsername by remember { mutableStateOf("") }
    var authPassword by remember { mutableStateOf("") }
    var authDisplayName by remember { mutableStateOf("") }

    // Account management dialogs (when logged in)
    var showEditProfileDialog by remember { mutableStateOf(false) }
    var showLogoutConfirm by remember { mutableStateOf(false) }
    var showManualServerEditor by remember { mutableStateOf(false) }

    val statusColor = when (uiState.connectionState) {
        ConnectionState.CONNECTED -> ios.green
        ConnectionState.CONNECTING -> ios.orange
        ConnectionState.ERROR -> ios.red
        ConnectionState.DISCONNECTED -> ios.gray
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ios.groupedBackground)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Section 0 / 1: Native iOS Account Card OR Login/Register Flow
        if (!uiState.config.isConfigured) {
            Column {
                IosSectionHeader("账号登录 / 注册")
                IosSegmentedControl(
                    items = listOf("账号登录", "注册账号", "Token"),
                    selectedIndex = authMode,
                    onSelect = { authMode = it }
                )
                Spacer(Modifier.height(10.dp))
                IosGroupedCard {
                    if (showCustomServerField) {
                        IosLabeledInputRow(
                            label = "服务器",
                            value = customServerUrl,
                            onValueChange = { customServerUrl = it },
                            placeholder = if (hasBuiltinServer) "留空使用默认服务器" else "https://hook.yourdomain.com"
                        )
                        IosHairlineDivider(startPadding = 16.dp)
                    }
                    when (authMode) {
                        0 -> {
                            IosLabeledInputRow(
                                label = "用户名",
                                value = authUsername,
                                onValueChange = { authUsername = it },
                                placeholder = "输入账号用户名"
                            )
                            IosHairlineDivider(startPadding = 16.dp)
                            IosLabeledInputRow(
                                label = "密码",
                                value = authPassword,
                                onValueChange = { authPassword = it },
                                placeholder = "输入登录密码",
                                isPassword = true
                            )
                        }
                        1 -> {
                            IosLabeledInputRow(
                                label = "用户名",
                                value = authUsername,
                                onValueChange = { authUsername = it },
                                placeholder = "3~32位字母/数字/下划线"
                            )
                            IosHairlineDivider(startPadding = 16.dp)
                            IosLabeledInputRow(
                                label = "昵称",
                                value = authDisplayName,
                                onValueChange = { authDisplayName = it },
                                placeholder = "显示名称（可选）"
                            )
                            IosHairlineDivider(startPadding = 16.dp)
                            IosLabeledInputRow(
                                label = "密码",
                                value = authPassword,
                                onValueChange = { authPassword = it },
                                placeholder = "至少 6 位登录密码",
                                isPassword = true
                            )
                        }
                        else -> {
                            IosLabeledInputRow(
                                label = "Token",
                                value = apiToken,
                                onValueChange = { apiToken = it },
                                placeholder = "hb_... 或 hbu_..."
                            )
                        }
                    }
                    IosHairlineDivider(startPadding = 16.dp)
                    IosLabeledInputRow(
                        label = "设备名",
                        value = deviceName,
                        onValueChange = { deviceName = it },
                        placeholder = "Android Phone"
                    )
                }
                Spacer(Modifier.height(10.dp))
                IosPrimaryButton(
                    text = when {
                        uiState.isAuthLoading -> "正在处理..."
                        authMode == 0 -> "登录并同步云端数据"
                        authMode == 1 -> "注册并生成专属推送链接"
                        else -> "使用 Token 连接"
                    },
                    onClick = {
                        if (uiState.isAuthLoading) return@IosPrimaryButton
                        val targetUrl = customServerUrl.trim().ifBlank { builtinDefaultUrl }
                        when (authMode) {
                            0 -> onLogin(targetUrl, authUsername, authPassword, deviceName)
                            1 -> onRegister(targetUrl, authUsername, authPassword, authDisplayName, deviceName)
                            else -> onSaveAndConnect(
                                targetUrl,
                                apiToken,
                                deviceName,
                                uiState.config.backgroundServiceEnabled
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "每个账号独立隔离，消息与配置均保存在云端。",
                        fontSize = 12.sp,
                        color = ios.secondaryLabel,
                        modifier = Modifier.weight(1f)
                    )
                    if (hasBuiltinServer) {
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (showCustomServerField) "使用默认节点" else "自定义服务器",
                            fontSize = 12.sp,
                            color = ios.blue,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.clickable {
                                if (showCustomServerField) {
                                    customServerUrl = ""
                                    showCustomServerField = false
                                } else {
                                    showCustomServerField = true
                                }
                            }
                        )
                    }
                }
            }
        } else {
            // Apple ID style Profile Card
            val displayTitle = uiState.config.displayName.ifBlank {
                uiState.config.username.ifBlank { "瑞通知账号" }
            }
            val initial = displayTitle.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "瑞"
            val roleLabel = if (uiState.config.userRole == "admin") "管理员" else "用户"

            Column {
                IosSectionHeader("当前账号")
                IosGroupedCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showEditProfileDialog = true }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(50.dp)
                                .clip(CircleShape)
                                .background(ios.blue),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = initial,
                                color = Color.White,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(Modifier.width(13.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = displayTitle,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = ios.label,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(
                                            if (uiState.config.userRole == "admin") ios.orange.copy(alpha = 0.16f)
                                            else ios.blue.copy(alpha = 0.14f)
                                        )
                                        .padding(horizontal = 7.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = roleLabel,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (uiState.config.userRole == "admin") ios.orange else ios.blue
                                    )
                                }
                            }
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = buildString {
                                    if (uiState.config.username.isNotBlank()) append("@${uiState.config.username} · ")
                                    append("数据已保存在服务器")
                                },
                                fontSize = 12.5.sp,
                                color = ios.secondaryLabel
                            )
                        }
                        IosChevron()
                    }

                    IosHairlineDivider(startPadding = 16.dp)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(statusColor)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = uiState.statusDetail,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = ios.label
                            )
                            Text(
                                text = if (hasBuiltinServer && uiState.config.normalizedBaseUrl().equals(builtinDefaultUrl, ignoreCase = true)) {
                                    "瑞通知官方云节点"
                                } else {
                                    "自定义中继服务器"
                                },
                                fontSize = 12.sp,
                                color = ios.secondaryLabel,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = if (showManualServerEditor) "收起" else "连接配置",
                            fontSize = 13.sp,
                            color = ios.blue,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.clickable { showManualServerEditor = !showManualServerEditor }
                        )
                    }

                    IosHairlineDivider(startPadding = 16.dp)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                copyToClipboard(context, uiState.config.apiToken, "个人 API Token 已复制")
                            }
                            .padding(horizontal = 16.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "个人 Token",
                            fontSize = 14.5.sp,
                            color = ios.label,
                            modifier = Modifier.width(84.dp)
                        )
                        val maskedToken = if (uiState.config.apiToken.length > 10) {
                            uiState.config.apiToken.take(8) + "••••" + uiState.config.apiToken.takeLast(4)
                        } else {
                            "••••••"
                        }
                        Text(
                            text = maskedToken,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.5.sp,
                            color = ios.secondaryLabel,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = Icons.Default.ContentCopy,
                            contentDescription = "复制 Token",
                            tint = ios.blue,
                            modifier = Modifier.size(17.dp)
                        )
                    }

                    IosHairlineDivider(startPadding = 16.dp)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showLogoutConfirm = true }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IosIconTile(
                            icon = Icons.Default.Logout,
                            backgroundColor = IosRedLight
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = "退出登录 / 切换账号",
                            fontSize = 15.sp,
                            color = ios.red,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f)
                        )
                        IosChevron()
                    }
                }
            }

            if (showManualServerEditor) {
                Column {
                    IosSectionHeader("高级连接配置")
                    IosGroupedCard {
                        IosLabeledInputRow(
                            label = "服务器",
                            value = customServerUrl,
                            onValueChange = { customServerUrl = it },
                            placeholder = if (hasBuiltinServer) "留空使用默认云节点" else "https://hook.yourdomain.com"
                        )
                        IosHairlineDivider(startPadding = 16.dp)
                        IosLabeledInputRow(
                            label = "Token",
                            value = apiToken,
                            onValueChange = { apiToken = it },
                            placeholder = "hb_... 或 hbu_..."
                        )
                        IosHairlineDivider(startPadding = 16.dp)
                        IosLabeledInputRow(
                            label = "设备名",
                            value = deviceName,
                            onValueChange = { deviceName = it },
                            placeholder = "Android Phone"
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    IosPrimaryButton(
                        text = "保存配置并重连",
                        onClick = {
                            onSaveAndConnect(
                                customServerUrl.trim().ifBlank { builtinDefaultUrl },
                                apiToken,
                                deviceName,
                                uiState.config.backgroundServiceEnabled
                            )
                            showManualServerEditor = false
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // Section 2.5: Integrated Komari Monitor & OpenList (Server-synced per user)
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IosSectionHeader("服务监控与 OpenList（云端同步）")
                if (uiState.config.isConfigured) {
                    Text(
                        text = "从服务器同步",
                        color = ios.blue,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.clickable(onClick = onSyncExternalServices)
                    )
                }
            }
            IosGroupedCard {
                IosLabeledInputRow(
                    label = "监控地址",
                    value = komariUrl,
                    onValueChange = { komariUrl = it },
                    placeholder = "https://...:8444"
                )
                IosHairlineDivider(startPadding = 16.dp)
                IosLabeledInputRow(
                    label = "网盘地址",
                    value = openListUrl,
                    onValueChange = { openListUrl = it },
                    placeholder = "http://...:5244"
                )
                IosHairlineDivider(startPadding = 16.dp)
                IosLabeledInputRow(
                    label = "网盘账号",
                    value = openListUser,
                    onValueChange = { openListUser = it },
                    placeholder = "admin"
                )
                IosHairlineDivider(startPadding = 16.dp)
                IosLabeledInputRow(
                    label = "网盘密码",
                    value = openListPass,
                    onValueChange = { openListPass = it },
                    placeholder = "OpenList 密码",
                    isPassword = true
                )
            }
            Spacer(Modifier.height(10.dp))
            IosSecondaryButton(
                text = if (uiState.config.isConfigured) "保存并同步到服务器" else "保存监控与网盘配置",
                onClick = {
                    onSaveExternalServices(komariUrl, openListUrl, openListUser, openListPass)
                },
                modifier = Modifier.fillMaxWidth()
            )
        }

        // Section 3: Background Keep-Alive & Notifications
        Column {
            IosSectionHeader("后台保活与通知")
            IosGroupedCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IosIconTile(
                        icon = Icons.Default.NotificationsActive,
                        backgroundColor = ios.green
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "前台常驻实时推送",
                            fontSize = 15.5.sp,
                            color = ios.label
                        )
                        Text(
                            text = "熄屏/后台保持长连接秒级提醒",
                            fontSize = 12.sp,
                            color = ios.secondaryLabel
                        )
                    }
                    IosSwitch(
                        checked = uiState.config.backgroundServiceEnabled,
                        onCheckedChange = onToggleBackground
                    )
                }

                IosHairlineDivider(startPadding = 57.dp)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                                data = Uri.parse("package:${context.packageName}")
                            }
                            try {
                                context.startActivity(intent)
                            } catch (_: Exception) {
                                context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                            }
                        }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IosIconTile(
                        icon = Icons.Default.BatteryChargingFull,
                        backgroundColor = IosOrangeLight
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = "忽略电池优化（推荐）",
                        fontSize = 15.5.sp,
                        color = ios.label,
                        modifier = Modifier.weight(1f)
                    )
                    IosChevron()
                }

                IosHairlineDivider(startPadding = 57.dp)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                            }
                            context.startActivity(intent)
                        }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IosIconTile(
                        icon = Icons.Default.Tune,
                        backgroundColor = IosRedLight
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = "通知铃声与悬浮弹窗",
                        fontSize = 15.5.sp,
                        color = ios.label,
                        modifier = Modifier.weight(1f)
                    )
                    IosChevron()
                }
            }
        }

        // Section 4: About & Online Update
        Column {
            IosSectionHeader("关于与更新")
            IosGroupedCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onCheckUpdate)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IosIconTile(
                        icon = Icons.Default.SystemUpdate,
                        backgroundColor = ios.blue
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = if (uiState.isCheckingUpdate) "正在检查更新..." else "检查在线更新",
                        fontSize = 15.5.sp,
                        color = ios.label,
                        modifier = Modifier.weight(1f)
                    )
                    val upd = uiState.availableUpdate
                    if (upd != null) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(ios.red)
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "v${upd.versionName}",
                                color = Color.White,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Spacer(Modifier.width(4.dp))
                    }
                    IosChevron()
                }

                IosHairlineDivider(startPadding = 57.dp)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IosIconTile(
                        icon = Icons.Default.Info,
                        backgroundColor = IosIndigo
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = "瑞通知",
                        fontSize = 15.5.sp,
                        color = ios.label,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "v${AppUpdater.installedVersionName(context)}",
                        fontSize = 14.5.sp,
                        color = ios.secondaryLabel
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))
    }

    if (showEditProfileDialog) {
        var newDisplay by remember { mutableStateOf(uiState.config.displayName) }
        var curPass by remember { mutableStateOf("") }
        var newPass by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showEditProfileDialog = false },
            containerColor = ios.cardBackground,
            shape = RoundedCornerShape(16.dp),
            title = { Text("修改账号资料", fontWeight = FontWeight.Bold, fontSize = 17.sp, color = ios.label) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    IosGroupedCard {
                        IosLabeledInputRow(
                            label = "昵称",
                            value = newDisplay,
                            onValueChange = { newDisplay = it },
                            placeholder = "显示名称",
                            labelWidth = 64.dp
                        )
                        IosHairlineDivider(startPadding = 16.dp)
                        IosLabeledInputRow(
                            label = "旧密码",
                            value = curPass,
                            onValueChange = { curPass = it },
                            placeholder = "不改密码可留空",
                            labelWidth = 64.dp,
                            isPassword = true
                        )
                        IosHairlineDivider(startPadding = 16.dp)
                        IosLabeledInputRow(
                            label = "新密码",
                            value = newPass,
                            onValueChange = { newPass = it },
                            placeholder = "至少 6 位（留空不改）",
                            labelWidth = 64.dp,
                            isPassword = true
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onUpdateProfile(newDisplay, curPass, newPass)
                        showEditProfileDialog = false
                    }
                ) {
                    Text("保存", color = ios.blue, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditProfileDialog = false }) {
                    Text("取消", color = ios.secondaryLabel)
                }
            }
        )
    }

    if (showLogoutConfirm) {
        AlertDialog(
            onDismissRequest = { showLogoutConfirm = false },
            containerColor = ios.cardBackground,
            shape = RoundedCornerShape(16.dp),
            title = { Text("退出当前账号？", fontWeight = FontWeight.Bold, fontSize = 17.sp, color = ios.label) },
            text = {
                Text(
                    text = "退出后将停止本机实时推送并清除本地登录态；你的消息、专属链接和配置仍安全保存在服务器，随时可重新登录恢复。",
                    fontSize = 14.sp,
                    color = ios.secondaryLabel
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLogoutConfirm = false
                        onLogout()
                    }
                ) {
                    Text("确认退出", color = ios.red, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutConfirm = false }) {
                    Text("取消", color = ios.secondaryLabel)
                }
            }
        )
    }
}
