package com.hookbell.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hookbell.app.data.KomariServerStatus
import com.hookbell.app.ui.theme.IosColors
import kotlinx.coroutines.delay
import java.util.Locale

@Composable
fun MonitorScreen(
    uiState: HookBellUiState,
    onRefresh: (Boolean) -> Unit,
    onGoSettings: () -> Unit
) {
    val ios = IosColors
    val context = LocalContext.current
    val komariUrl = uiState.config.komariUrl.trim()

    // Live polling every 6s while viewing Monitor tab
    LaunchedEffect(komariUrl) {
        if (komariUrl.isNotBlank()) {
            onRefresh(false)
            while (true) {
                delay(6_000L)
                onRefresh(true)
            }
        }
    }

    if (komariUrl.isBlank()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            IosGroupedCard(cornerRadius = 16.dp) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("📡", fontSize = 36.sp)
                    Spacer(Modifier.height(10.dp))
                    Text("尚未配置服务监控", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = ios.label)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "请先连接中继服务器自动同步配置，或在「设置 → 扩展服务」填入 Komari 监控地址。",
                        fontSize = 13.5.sp,
                        color = ios.secondaryLabel,
                        textAlign = TextAlign.Center,
                        lineHeight = 20.sp
                    )
                    Spacer(Modifier.height(16.dp))
                    IosPrimaryButton(
                        text = "前往设置",
                        onClick = onGoSettings,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
        return
    }

    val servers = uiState.komariServers
    val onlineCount = servers.count { it.isOnline }
    val totalUpRate = servers.filter { it.isOnline }.sumOf { it.latest?.network?.up ?: 0L }
    val totalDownRate = servers.filter { it.isOnline }.sumOf { it.latest?.network?.down ?: 0L }
    val totalUpBytes = servers.sumOf { it.latest?.network?.totalUp ?: 0L }
    val totalDownBytes = servers.sumOf { it.latest?.network?.totalDown ?: 0L }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ios.groupedBackground),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Overview summary card
        item(key = "monitor_summary") {
            IosGroupedCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("节点在线", fontSize = 12.sp, color = ios.secondaryLabel)
                        Spacer(Modifier.height(3.dp))
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = "$onlineCount",
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (onlineCount == servers.size && servers.isNotEmpty()) ios.green else ios.orange
                            )
                            Text(
                                text = " / ${servers.size}",
                                fontSize = 15.sp,
                                color = ios.secondaryLabel,
                                modifier = Modifier.padding(bottom = 2.dp)
                            )
                        }
                    }

                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "实时 ↑${formatRate(totalUpRate)}  ↓${formatRate(totalDownRate)}",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = ios.label
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "累计 ↑${formatBytes(totalUpBytes)}  ↓${formatBytes(totalDownBytes)}",
                            fontSize = 12.sp,
                            color = ios.secondaryLabel
                        )
                    }
                }

                IosHairlineDivider(startPadding = 16.dp)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { openExternalUrl(context, komariUrl) }
                        .padding(horizontal = 16.dp, vertical = 11.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.OpenInBrowser,
                            contentDescription = null,
                            tint = ios.blue,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "打开 Komari 网页完整面板",
                            color = ios.blue,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    IosChevron()
                }
            }
        }

        if (uiState.komariError != null && servers.isEmpty()) {
            item(key = "monitor_error") {
                IosGroupedCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "加载失败：${uiState.komariError}",
                            color = ios.red,
                            fontSize = 13.5.sp,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(12.dp))
                        IosSecondaryButton(
                            text = "重新加载",
                            onClick = { onRefresh(false) },
                            modifier = Modifier.width(140.dp)
                        )
                    }
                }
            }
        } else if (uiState.komariLoading && servers.isEmpty()) {
            item(key = "monitor_loading") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 40.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("正在拉取节点实时状态...", color = ios.secondaryLabel, fontSize = 14.sp)
                }
            }
        }

        items(servers, key = { it.meta.uuid }) { srv ->
            KomariServerCard(srv = srv)
        }
    }
}

@Composable
private fun KomariServerCard(srv: KomariServerStatus) {
    val ios = IosColors
    val meta = srv.meta
    val metric = srv.latest
    val statusColor = if (srv.isOnline) ios.green else ios.red

    val cpuPct = (metric?.cpu?.usage ?: 0.0).coerceIn(0.0, 100.0)
    val ramTotal = (metric?.ram?.total?.takeIf { it > 0 } ?: meta.memTotal).coerceAtLeast(1L)
    val ramUsed = (metric?.ram?.used ?: 0L).coerceAtLeast(0L)
    val ramPct = (ramUsed.toDouble() / ramTotal.toDouble() * 100.0).coerceIn(0.0, 100.0)

    val diskTotal = (metric?.disk?.total?.takeIf { it > 0 } ?: meta.diskTotal).coerceAtLeast(1L)
    val diskUsed = (metric?.disk?.used ?: 0L).coerceAtLeast(0L)
    val diskPct = (diskUsed.toDouble() / diskTotal.toDouble() * 100.0).coerceIn(0.0, 100.0)

    IosGroupedCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 15.dp, vertical = 13.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            // Header: Flag + Name + Status Pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    if (meta.region.isNotBlank()) {
                        Text(meta.region, fontSize = 18.sp)
                        Spacer(Modifier.width(7.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = meta.name,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = ios.label,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val spec = buildString {
                            if (meta.cpuCores > 0) append("${meta.cpuCores}核")
                            if (meta.arch.isNotBlank()) {
                                if (isNotEmpty()) append(" · ")
                                append(meta.arch)
                            }
                            val shortOs = meta.os.substringBefore(" (").take(18)
                            if (shortOs.isNotBlank()) {
                                if (isNotEmpty()) append(" · ")
                                append(shortOs)
                            }
                        }
                        if (spec.isNotBlank()) {
                            Text(
                                text = spec,
                                fontSize = 11.5.sp,
                                color = ios.secondaryLabel,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Spacer(Modifier.width(8.dp))
                Column(horizontalAlignment = Alignment.End) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(statusColor.copy(alpha = 0.13f))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(statusColor)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (srv.isOnline) "在线" else "离线",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = statusColor
                        )
                    }
                    if (srv.isOnline && (metric?.uptime ?: 0L) > 0L) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "运行 ${formatUptime(metric!!.uptime)}",
                            fontSize = 11.sp,
                            color = ios.secondaryLabel
                        )
                    }
                }
            }

            // Metrics bars (CPU / RAM / Disk)
            if (srv.isOnline && metric != null) {
                IosMetricBar(
                    label = "CPU",
                    valueText = String.format(Locale.US, "%.1f%%  ·  Load %.2f", cpuPct, metric.load.load1),
                    progress = (cpuPct / 100.0).toFloat()
                )
                IosMetricBar(
                    label = "内存",
                    valueText = "${formatBytes(ramUsed)} / ${formatBytes(ramTotal)} (${ramPct.toInt()}%)",
                    progress = (ramPct / 100.0).toFloat()
                )
                IosMetricBar(
                    label = "硬盘",
                    valueText = "${formatBytes(diskUsed)} / ${formatBytes(diskTotal)} (${diskPct.toInt()}%)",
                    progress = (diskPct / 100.0).toFloat()
                )

                IosHairlineDivider()

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "↑ ${formatRate(metric.network.up)}  ↓ ${formatRate(metric.network.down)}",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = ios.label.copy(alpha = 0.85f)
                    )
                    Text(
                        text = "总 ↑${formatBytes(metric.network.totalUp)} ↓${formatBytes(metric.network.totalDown)}",
                        fontSize = 11.5.sp,
                        color = ios.secondaryLabel
                    )
                }
            } else {
                Text(
                    text = "节点当前未上报实时数据",
                    fontSize = 13.sp,
                    color = ios.secondaryLabel
                )
            }
        }
    }
}

@Composable
private fun IosMetricBar(
    label: String,
    valueText: String,
    progress: Float
) {
    val ios = IosColors
    val clamped = progress.coerceIn(0f, 1f)
    val barColor = when {
        clamped >= 0.85f -> ios.red
        clamped >= 0.65f -> ios.orange
        else -> ios.blue
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = ios.secondaryLabel)
            Text(valueText, fontSize = 12.sp, color = ios.label)
        }
        LinearProgressIndicator(
            progress = { clamped },
            color = barColor,
            trackColor = ios.fillBackground,
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp)
                .clip(RoundedCornerShape(999.dp))
        )
    }
}

fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val kb = 1024.0
    val mb = kb * 1024.0
    val gb = mb * 1024.0
    val tb = gb * 1024.0
    return when {
        bytes >= tb -> String.format(Locale.US, "%.2f TB", bytes / tb)
        bytes >= gb -> String.format(Locale.US, "%.2f GB", bytes / gb)
        bytes >= mb -> String.format(Locale.US, "%.1f MB", bytes / mb)
        bytes >= kb -> String.format(Locale.US, "%.0f KB", bytes / kb)
        else -> "$bytes B"
    }
}

private fun formatRate(bytesPerSec: Long): String = "${formatBytes(bytesPerSec)}/s"

private fun formatUptime(sec: Long): String {
    val days = sec / 86400
    val hours = (sec % 86400) / 3600
    val mins = (sec % 3600) / 60
    return when {
        days > 0 -> "${days}天${hours}时"
        hours > 0 -> "${hours}时${mins}分"
        else -> "${mins}分"
    }
}
