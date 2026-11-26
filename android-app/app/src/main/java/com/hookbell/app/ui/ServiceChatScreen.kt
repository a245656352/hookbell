package com.hookbell.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hookbell.app.data.WebhookMessage
import com.hookbell.app.ui.theme.IosColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ServiceChatScreen(
    contact: ServiceContact,
    messages: List<WebhookMessage>,
    selectedMessage: WebhookMessage?,
    onBack: () -> Unit,
    onSelectMessage: (WebhookMessage?) -> Unit,
    onDeleteMessage: (Long) -> Unit,
    onSendTest: (String) -> Unit,
    onTogglePin: (String) -> Unit,
    onToggleMute: (String) -> Unit,
    onChangeEmoji: (String, String) -> Unit
) {
    val ios = IosColors
    val context = LocalContext.current
    val listState = rememberLazyListState()
    var showSettingsDialog by remember { mutableStateOf(false) }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.scrollToItem(messages.size - 1)
        }
    }

    Scaffold(
        containerColor = ios.groupedBackground,
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ios.barBackground)
                    .statusBarsPadding()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .padding(horizontal = 8.dp)
                ) {
                    // Authentic iOS Back button: < 瑞通知
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onBack)
                            .padding(horizontal = 4.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = "返回",
                            tint = ios.blue,
                            modifier = Modifier.size(26.dp)
                        )
                        Text(
                            text = "瑞通知",
                            color = ios.blue,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Normal
                        )
                    }

                    // Centered iOS title + subtle subtitle
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(horizontal = 92.dp)
                    ) {
                        Text(
                            text = contact.name,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 16.sp,
                            color = ios.label,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = buildString {
                                append("${messages.size} 条通知")
                                if (contact.pinned) append(" · 置顶")
                                if (contact.muted) append(" · 免打扰")
                            },
                            fontSize = 11.sp,
                            color = ios.secondaryLabel
                        )
                    }

                    // Right more icon in iOS Blue
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { showSettingsDialog = true }
                            .padding(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.MoreHoriz,
                            contentDescription = "服务设置",
                            tint = ios.blue,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
                IosHairlineDivider()
            }
        },
        bottomBar = {
            val ch = contact.channel
            if (ch != null) {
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
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        IosSecondaryButton(
                            text = "复制 Webhook",
                            icon = Icons.Default.ContentCopy,
                            onClick = { copyToClipboard(context, ch.webhookUrl, "Webhook URL 已复制") },
                            modifier = Modifier.weight(1f)
                        )
                        IosPrimaryButton(
                            text = "发一条测试",
                            icon = Icons.Default.Send,
                            onClick = { onSendTest(ch.id) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        if (messages.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(28.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    ServiceAvatar(contact.name, contact.channelId, contact.customEmoji, size = 56.dp)
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "「${contact.name}」暂无通知",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 16.sp,
                        color = ios.label
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "复制下方 Webhook 地址接入你的服务，或点击「发一条测试」立即验证推送。",
                        fontSize = 13.5.sp,
                        lineHeight = 20.sp,
                        color = ios.secondaryLabel,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                itemsIndexed(messages, key = { _, m -> m.id }) { idx, msg ->
                    val prev = messages.getOrNull(idx - 1)
                    val showTimeDivider = prev == null || (msg.createdAt - prev.createdAt) > 5 * 60_000L

                    Column(modifier = Modifier.fillMaxWidth()) {
                        if (showTimeDivider && msg.createdAt > 0L) {
                            Text(
                                text = formatChatDividerTime(msg.createdAt),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = ios.secondaryLabel,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 2.dp, bottom = 10.dp)
                            )
                        }

                        IosNotificationCard(
                            contact = contact,
                            msg = msg,
                            onClick = { onSelectMessage(msg) },
                            onCopyCode = { copyToClipboard(context, it, "已复制: $it") },
                            onOpenUrl = { openExternalUrl(context, it) }
                        )
                    }
                }
            }
        }
    }

    // Raw Payload & Headers Detail Dialog
    selectedMessage?.let { msg ->
        AlertDialog(
            onDismissRequest = { onSelectMessage(null) },
            containerColor = ios.cardBackground,
            shape = RoundedCornerShape(16.dp),
            title = {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        PriorityBadge(msg.priority)
                        Spacer(Modifier.width(8.dp))
                        Text("#${msg.id} · ${msg.method}", fontSize = 12.5.sp, color = ios.secondaryLabel)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        msg.parsedTitle.ifBlank { "通知详情" },
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = ios.label
                    )
                }
            },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text(
                        msg.parsedBody.ifBlank { msg.rawBody },
                        fontSize = 14.5.sp,
                        lineHeight = 21.sp,
                        color = ios.label
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "${formatTimestamp(msg.createdAt)} · IP: ${msg.sourceIp.ifBlank { "-" }}",
                        fontSize = 12.sp,
                        color = ios.secondaryLabel
                    )

                    Spacer(Modifier.height(12.dp))
                    IosHairlineDivider()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp, bottom = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("原始 Payload", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = ios.label)
                        Text(
                            text = "复制",
                            color = ios.blue,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.clickable { copyToClipboard(context, msg.rawBody, "已复制原始数据") }
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(ios.groupedBackground)
                            .padding(10.dp)
                    ) {
                        Text(
                            text = prettyFormatJson(msg.rawBody),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.5.sp,
                            color = ios.label
                        )
                    }

                    if (msg.headers.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        Text("HTTP Headers", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = ios.label)
                        Spacer(Modifier.height(4.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(ios.groupedBackground)
                                .padding(10.dp)
                        ) {
                            Text(
                                text = msg.headers.entries.joinToString("\n") { "${it.key}: ${it.value}" },
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                                color = ios.secondaryLabel
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { onSelectMessage(null) }) {
                    Text("关闭", color = ios.blue, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { onDeleteMessage(msg.id) }) {
                    Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp), tint = ios.red)
                    Spacer(Modifier.width(4.dp))
                    Text("删除", color = ios.red)
                }
            }
        )
    }

    // Contact Settings Dialog
    if (showSettingsDialog) {
        AlertDialog(
            onDismissRequest = { showSettingsDialog = false },
            containerColor = ios.cardBackground,
            shape = RoundedCornerShape(16.dp),
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ServiceAvatar(contact.name, contact.channelId, contact.customEmoji, size = 34.dp)
                    Spacer(Modifier.width(10.dp))
                    Text("${contact.name} 设置", fontWeight = FontWeight.SemiBold, fontSize = 17.sp, color = ios.label)
                }
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        IosSecondaryButton(
                            text = if (contact.pinned) "取消置顶" else "置顶服务",
                            onClick = {
                                onTogglePin(contact.channelId)
                                showSettingsDialog = false
                            },
                            modifier = Modifier.weight(1f)
                        )
                        IosSecondaryButton(
                            text = if (contact.muted) "恢复提醒" else "免打扰",
                            onClick = {
                                onToggleMute(contact.channelId)
                                showSettingsDialog = false
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    contact.channel?.let { ch ->
                        Text("Webhook 地址", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = ios.secondaryLabel)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(ios.groupedBackground)
                                .clickable { copyToClipboard(context, ch.webhookUrl, "Webhook URL 已复制") }
                                .padding(10.dp)
                        ) {
                            Text(
                                text = ch.webhookUrl,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.5.sp,
                                color = ios.label
                            )
                        }
                        IosSecondaryButton(
                            text = "复制 curl 接入命令",
                            onClick = {
                                val secretHeader = if (ch.secret.isNotBlank()) " -H \"X-HookBell-Token: ${ch.secret}\"" else ""
                                val curl = """curl -X POST "${ch.webhookUrl}" -H "Content-Type: application/json"$secretHeader -d '{"title":"测试提醒","body":"验证码 849201","priority":"high"}'"""
                                copyToClipboard(context, curl, "curl 调用示例已复制")
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Text("更换服务图标", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = ios.secondaryLabel)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PRESET_SERVICE_EMOJIS.forEach { em ->
                            val isSelected = resolveServiceEmoji(contact.name, contact.customEmoji) == em
                            Surface(
                                color = if (isSelected) ios.blue.copy(alpha = 0.14f) else ios.fillBackground,
                                shape = RoundedCornerShape(10.dp),
                                border = if (isSelected) BorderStroke(1.5.dp, ios.blue) else null,
                                onClick = {
                                    onChangeEmoji(contact.channelId, em)
                                    showSettingsDialog = false
                                }
                            ) {
                                Box(modifier = Modifier.size(38.dp), contentAlignment = Alignment.Center) {
                                    Text(em, fontSize = 18.sp)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSettingsDialog = false }) {
                    Text("完成", color = ios.blue, fontWeight = FontWeight.SemiBold)
                }
            }
        )
    }
}

@Composable
private fun IosNotificationCard(
    contact: ServiceContact,
    msg: WebhookMessage,
    onClick: () -> Unit,
    onCopyCode: (String) -> Unit,
    onOpenUrl: (String) -> Unit
) {
    val ios = IosColors
    val hasActionUrl = msg.actionUrl.startsWith("http://") || msg.actionUrl.startsWith("https://")

    IosGroupedCard(
        cornerRadius = 14.dp,
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 15.dp, vertical = 13.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // iOS Notification Header: small squircle avatar + title + priority pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    ServiceAvatar(
                        name = contact.name,
                        channelId = contact.channelId,
                        customEmoji = contact.customEmoji,
                        size = 24.dp
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = msg.parsedTitle.ifBlank { contact.name },
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                        color = ios.label,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (msg.priority.lowercase() in listOf("urgent", "high")) {
                    Spacer(Modifier.width(8.dp))
                    PriorityBadge(msg.priority)
                }
            }

            // Body text
            val bodyText = msg.parsedBody.ifBlank { msg.rawBody }
            if (bodyText.isNotBlank()) {
                Text(
                    text = bodyText,
                    fontSize = 14.5.sp,
                    lineHeight = 21.sp,
                    color = ios.label.copy(alpha = 0.85f)
                )
            }

            // Highlighted Verification Code / Copy Text box (flat iOS fill)
            if (msg.copyText.isNotBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(ios.groupedBackground)
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = msg.copyText,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp,
                        color = ios.label,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(10.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(ios.blue)
                            .clickable { onCopyCode(msg.copyText) }
                            .padding(horizontal = 12.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = "复制",
                            color = Color.White,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        // Clean iOS hairline action row at bottom of card
        if (hasActionUrl) {
            IosHairlineDivider(startPadding = 15.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenUrl(msg.actionUrl) }
                    .padding(horizontal = 15.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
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
                        text = "打开关联链接",
                        color = ios.blue,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
                IosChevron()
            }
        }
    }
}
