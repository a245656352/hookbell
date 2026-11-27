package com.hookbell.app.ui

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hookbell.app.ui.theme.IosColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChannelsScreen(
    uiState: HookBellUiState,
    showCreateDialog: Boolean,
    onDismissCreateDialog: () -> Unit,
    onRequestCreate: () -> Unit,
    onCreateChannel: (name: String, priority: String, templateId: String?, secret: String) -> Unit,
    onSendTest: (String) -> Unit,
    onRotateKey: (String) -> Unit,
    onDeleteChannel: (String) -> Unit
) {
    val ios = IosColors
    val context = LocalContext.current
    var confirmRotateChannel by remember { mutableStateOf<com.hookbell.app.data.ChannelItem?>(null) }
    var confirmDeleteChannel by remember { mutableStateOf<com.hookbell.app.data.ChannelItem?>(null) }

    if (uiState.channels.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    "暂无 Webhook 通道",
                    color = ios.secondaryLabel,
                    fontSize = 15.sp
                )
                if (uiState.config.isConfigured) {
                    Spacer(Modifier.height(14.dp))
                    IosPrimaryButton(
                        text = "新建通道",
                        onClick = onRequestCreate,
                        modifier = Modifier.width(148.dp)
                    )
                }
            }
        }
    } else {
        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(uiState.channels, key = { it.id }) { ch ->
                IosGroupedCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 15.dp, vertical = 13.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                ServiceAvatar(
                                    name = ch.name,
                                    channelId = ch.id,
                                    size = 34.dp
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = ch.name,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 16.sp,
                                            color = ios.label,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        PriorityBadge(ch.defaultPriority)
                                    }
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = "${ch.templateName ?: "智能默认"} · ${ch.messageCount} 条${if (ch.secret.isNotBlank()) " · 密钥校验" else ""}",
                                        fontSize = 12.sp,
                                        color = ios.secondaryLabel
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(10.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(9.dp))
                                .background(ios.groupedBackground)
                                .clickable { copyToClipboard(context, ch.webhookUrl, "专属 Webhook URL 已复制") }
                                .padding(horizontal = 11.dp, vertical = 9.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "专属 Webhook 链接（点击复制）",
                                    fontSize = 11.sp,
                                    color = ios.secondaryLabel
                                )
                                Text(
                                    text = ch.webhookUrl,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.5.sp,
                                    color = ios.label
                                )
                            }
                        }
                        val scUrl = ch.serverChanUrl.ifBlank {
                            if (ch.channelKey.isNotBlank() && uiState.config.serverUrl.isNotBlank()) {
                                "${uiState.config.normalizedBaseUrl()}/${ch.channelKey}.send"
                            } else ""
                        }
                        if (scUrl.isNotBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(ios.groupedBackground)
                                    .clickable { copyToClipboard(context, scUrl, "专属 Server酱 链接已复制") }
                                    .padding(horizontal = 11.dp, vertical = 8.dp)
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "Server酱 兼容链接（点击复制）",
                                        fontSize = 11.sp,
                                        color = ios.secondaryLabel
                                    )
                                    Text(
                                        text = scUrl,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 11.sp,
                                        color = ios.blue
                                    )
                                }
                            }
                        }
                    }

                    IosHairlineDivider()

                    // Crisp flat iOS action strip
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(42.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IosCardActionCell(
                            text = "复制 URL",
                            color = ios.blue,
                            onClick = { copyToClipboard(context, ch.webhookUrl, "Webhook URL 已复制") },
                            modifier = Modifier.weight(1f)
                        )
                        IosVerticalHairline()
                        IosCardActionCell(
                            text = "curl",
                            color = ios.blue,
                            onClick = {
                                val secretHeader = if (ch.secret.isNotBlank()) " -H \"X-HookBell-Token: ${ch.secret}\"" else ""
                                val curl = """curl -X POST "${ch.webhookUrl}" -H "Content-Type: application/json"$secretHeader -d '{"title":"测试提醒","body":"验证码 849201","priority":"high"}'"""
                                copyToClipboard(context, curl, "curl 命令已复制")
                            },
                            modifier = Modifier.weight(0.75f)
                        )
                        IosVerticalHairline()
                        IosCardActionCell(
                            text = "测试",
                            color = ios.blue,
                            onClick = { onSendTest(ch.id) },
                            modifier = Modifier.weight(0.75f)
                        )
                        IosVerticalHairline()
                        IosCardActionCell(
                            text = "重置",
                            color = ios.orange,
                            onClick = { confirmRotateChannel = ch },
                            modifier = Modifier.weight(0.75f)
                        )
                        IosVerticalHairline()
                        IosCardActionCell(
                            text = "删除",
                            color = ios.red,
                            onClick = { confirmDeleteChannel = ch },
                            modifier = Modifier.weight(0.75f)
                        )
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        var name by remember { mutableStateOf("") }
        var priority by remember { mutableStateOf("normal") }
        var secret by remember { mutableStateOf("") }
        var selectedTemplateId by remember {
            mutableStateOf(uiState.templates.firstOrNull()?.id ?: "tpl_smart_default")
        }

        AlertDialog(
            onDismissRequest = onDismissCreateDialog,
            containerColor = ios.cardBackground,
            shape = RoundedCornerShape(16.dp),
            title = { Text("新建 Webhook 通道", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = ios.label) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(ios.groupedBackground)
                    ) {
                        Column {
                            IosLabeledInputRow(
                                label = "名称",
                                value = name,
                                onValueChange = { name = it },
                                placeholder = "如：服务器监控 / 验证码",
                                labelWidth = 52.dp
                            )
                            IosHairlineDivider(startPadding = 16.dp)
                            IosLabeledInputRow(
                                label = "密钥",
                                value = secret,
                                onValueChange = { secret = it },
                                placeholder = "可选，留空不校验",
                                labelWidth = 52.dp
                            )
                        }
                    }

                    Text("默认优先级", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = ios.secondaryLabel)
                    val priorities = listOf("urgent" to "紧急", "high" to "重要", "normal" to "普通", "low" to "静默")
                    IosSegmentedControl(
                        items = priorities.map { it.second },
                        selectedIndex = priorities.indexOfFirst { it.first == priority }.coerceAtLeast(2),
                        onSelect = { priority = priorities[it].first }
                    )

                    Text("绑定解析模板", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = ios.secondaryLabel)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        uiState.templates.forEach { tpl ->
                            val selected = selectedTemplateId == tpl.id
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (selected) ios.blue else ios.fillBackground)
                                    .clickable { selectedTemplateId = tpl.id }
                                    .padding(horizontal = 11.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = tpl.name,
                                    color = if (selected) Color.White else ios.label,
                                    fontSize = 13.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (name.isNotBlank()) {
                            onCreateChannel(name, priority, selectedTemplateId, secret)
                            onDismissCreateDialog()
                        }
                    }
                ) {
                    Text("创建", color = ios.blue, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissCreateDialog) {
                    Text("取消", color = ios.secondaryLabel)
                }
            }
        )
    }

    // Confirm rotate channel key
    confirmRotateChannel?.let { ch ->
        AlertDialog(
            onDismissRequest = { confirmRotateChannel = null },
            containerColor = ios.cardBackground,
            shape = RoundedCornerShape(16.dp),
            title = {
                Text("重置「${ch.name}」的密钥？", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = ios.label)
            },
            text = {
                Text(
                    "重置后会生成新的 Webhook 地址，旧的推送地址将立即失效，已接入的服务需要同步更新。",
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    color = ios.secondaryLabel
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onRotateKey(ch.id)
                        confirmRotateChannel = null
                    }
                ) {
                    Text("确认重置", color = ios.orange, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmRotateChannel = null }) {
                    Text("取消", color = ios.secondaryLabel)
                }
            }
        )
    }

    // Confirm delete channel
    confirmDeleteChannel?.let { ch ->
        AlertDialog(
            onDismissRequest = { confirmDeleteChannel = null },
            containerColor = ios.cardBackground,
            shape = RoundedCornerShape(16.dp),
            title = {
                Text("删除通道「${ch.name}」？", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = ios.label)
            },
            text = {
                Text(
                    "删除后该通道的 Webhook 地址将立即失效，且无法恢复。",
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    color = ios.secondaryLabel
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteChannel(ch.id)
                        confirmDeleteChannel = null
                    }
                ) {
                    Text("确认删除", color = ios.red, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteChannel = null }) {
                    Text("取消", color = ios.secondaryLabel)
                }
            }
        )
    }
}

@Composable
private fun IosCardActionCell(
    text: String,
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .height(42.dp)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = color,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1
        )
    }
}

@Composable
private fun IosVerticalHairline() {
    Box(
        modifier = Modifier
            .width(0.5.dp)
            .height(22.dp)
            .background(IosColors.separator)
    )
}
