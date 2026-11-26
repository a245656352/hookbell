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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Tune
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import com.hookbell.app.service.AppUpdater
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hookbell.app.service.ConnectionState
import com.hookbell.app.ui.theme.IosColors
import com.hookbell.app.ui.theme.IosIndigo
import com.hookbell.app.ui.theme.IosOrangeLight
import com.hookbell.app.ui.theme.IosRedLight

@Composable
fun SettingsScreen(
    uiState: HookBellUiState,
    onSaveAndConnect: (serverUrl: String, apiToken: String, deviceName: String, bgEnabled: Boolean) -> Unit,
    onSaveExternalServices: (komariUrl: String, openListUrl: String, openListUser: String, openListPass: String) -> Unit,
    onSyncExternalServices: () -> Unit,
    onToggleBackground: (Boolean) -> Unit,
    onCheckUpdate: () -> Unit
) {
    val ios = IosColors
    val context = LocalContext.current
    var serverUrl by remember(uiState.config.serverUrl) { mutableStateOf(uiState.config.serverUrl) }
    var apiToken by remember(uiState.config.apiToken) { mutableStateOf(uiState.config.apiToken) }
    var deviceName by remember(uiState.config.deviceName) { mutableStateOf(uiState.config.deviceName) }
    var komariUrl by remember(uiState.config.komariUrl) { mutableStateOf(uiState.config.komariUrl) }
    var openListUrl by remember(uiState.config.openListUrl) { mutableStateOf(uiState.config.openListUrl) }
    var openListUser by remember(uiState.config.openListUsername) { mutableStateOf(uiState.config.openListUsername) }
    var openListPass by remember(uiState.config.openListPassword) { mutableStateOf(uiState.config.openListPassword) }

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
        // Section 1: Live connection status
        Column {
            IosSectionHeader("连接状态")
            IosGroupedCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(statusColor)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "实时推送连接",
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = ios.label
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = uiState.statusDetail,
                            fontSize = 13.sp,
                            color = ios.secondaryLabel
                        )
                    }
                }
            }
        }

        // Section 2: Relay Server Credentials (Classic iOS grouped form rows)
        Column {
            IosSectionHeader("中继服务器")
            IosGroupedCard {
                IosLabeledInputRow(
                    label = "服务器",
                    value = serverUrl,
                    onValueChange = { serverUrl = it },
                    placeholder = "https://hook.yourdomain.com"
                )
                IosHairlineDivider(startPadding = 16.dp)
                IosLabeledInputRow(
                    label = "Token",
                    value = apiToken,
                    onValueChange = { apiToken = it },
                    placeholder = "hb_..."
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
                text = "保存配置并连接",
                onClick = {
                    onSaveAndConnect(
                        serverUrl,
                        apiToken,
                        deviceName,
                        uiState.config.backgroundServiceEnabled
                    )
                },
                modifier = Modifier.fillMaxWidth()
            )
        }

        // Section 2.5: Integrated Komari Monitor & OpenList
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IosSectionHeader("服务监控与 OpenList")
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
                    placeholder = "OpenList 密码"
                )
            }
            Spacer(Modifier.height(10.dp))
            IosSecondaryButton(
                text = "保存监控与网盘配置",
                onClick = {
                    onSaveExternalServices(komariUrl, openListUrl, openListUser, openListPass)
                },
                modifier = Modifier.fillMaxWidth()
            )
        }

        // Section 3: Background Keep-Alive & Notifications (Textbook iOS Settings rows)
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
}
