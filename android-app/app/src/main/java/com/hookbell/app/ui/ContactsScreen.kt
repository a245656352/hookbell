package com.hookbell.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.RemoveCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hookbell.app.ui.theme.IosColors

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun ContactsScreen(
    uiState: HookBellUiState,
    isEditing: Boolean,
    onSearchChange: (String) -> Unit,
    onFilterChange: (String) -> Unit,
    onOpenContact: (String) -> Unit,
    onTogglePin: (String) -> Unit,
    onToggleMute: (String) -> Unit,
    onChangeEmoji: (String, String) -> Unit,
    onClearChannelMessages: (String) -> Unit,
    onDeleteChannel: (String) -> Unit,
    onClearAllMessages: () -> Unit,
    onGoSettings: () -> Unit,
    onGoServices: () -> Unit
) {
    val ios = IosColors

    if (!uiState.config.isConfigured) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            IosGroupedCard(cornerRadius = 16.dp) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(ios.blue),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("🔔", fontSize = 32.sp)
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = "欢迎使用瑞通知",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = ios.label
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "前往「设置」填写中继服务器地址与 API Token，即可实时接收各服务通道的推送消息。",
                        color = ios.secondaryLabel,
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(20.dp))
                    IosPrimaryButton(
                        text = "前往配置服务器",
                        onClick = onGoSettings,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
        return
    }

    var menuContact by remember { mutableStateOf<ServiceContact?>(null) }
    var confirmClearContact by remember { mutableStateOf<ServiceContact?>(null) }
    var confirmDeleteChannelContact by remember { mutableStateOf<ServiceContact?>(null) }
    var confirmClearAll by remember { mutableStateOf(false) }

    val allContacts = uiState.serviceContacts
    val query = uiState.searchQuery.trim().lowercase()
    val filteredContacts = remember(allContacts, uiState.contactFilter, query) {
        allContacts.filter { c ->
            val matchFilter = when (uiState.contactFilter) {
                "unread" -> c.unreadCount > 0
                "urgent" -> c.highestPriority.equals("urgent", true) || c.highestPriority.equals("high", true)
                else -> true
            }
            val matchSearch = if (query.isEmpty()) true else {
                c.name.lowercase().contains(query) ||
                    (c.latestMessage?.parsedTitle?.lowercase()?.contains(query) == true) ||
                    (c.latestMessage?.parsedBody?.lowercase()?.contains(query) == true)
            }
            matchFilter && matchSearch
        }
    }

    val pinnedContacts = remember(filteredContacts) { filteredContacts.filter { it.pinned } }
    val regularContacts = remember(filteredContacts) { filteredContacts.filterNot { it.pinned } }

    val filterKeys = listOf("all", "unread", "urgent")
    val filterIndex = filterKeys.indexOf(uiState.contactFilter).coerceAtLeast(0)
    val filterLabels = listOf(
        "全部 (${allContacts.size})",
        if (uiState.unreadCount > 0) "未读 (${uiState.unreadCount})" else "未读",
        "高优告警"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ios.groupedBackground)
    ) {
        // Pure flat iOS Search + Segmented Control (or Edit Mode Bulk Clear Bar)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (isEditing) {
                IosGroupedCard(cornerRadius = 11.dp) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "点左侧红标可清空或删除对应服务",
                            fontSize = 13.sp,
                            color = ios.secondaryLabel
                        )
                        if (uiState.messages.isNotEmpty()) {
                            Text(
                                text = "清空全部",
                                color = ios.red,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.clickable { confirmClearAll = true }
                            )
                        }
                    }
                }
            } else {
                IosSearchBar(
                    value = uiState.searchQuery,
                    onValueChange = onSearchChange,
                    placeholder = "搜索服务或通知"
                )
                IosSegmentedControl(
                    items = filterLabels,
                    selectedIndex = filterIndex,
                    onSelect = { onFilterChange(filterKeys[it]) }
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        if (filteredContacts.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = when {
                            uiState.isLoading -> "正在同步通知..."
                            allContacts.isEmpty() -> "暂无服务通道\n前往「服务」页新建一个 Webhook 通道"
                            else -> "当前筛选条件下没有消息"
                        },
                        color = ios.secondaryLabel,
                        fontSize = 14.5.sp,
                        textAlign = TextAlign.Center,
                        lineHeight = 21.sp
                    )
                    if (allContacts.isEmpty() && !uiState.isLoading) {
                        Spacer(Modifier.height(14.dp))
                        IosSecondaryButton(
                            text = "前往新建通道",
                            onClick = onGoServices,
                            modifier = Modifier.width(160.dp)
                        )
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (pinnedContacts.isNotEmpty()) {
                    item(key = "section_pinned") {
                        Column {
                            IosSectionHeader("置顶服务")
                            IosGroupedCard {
                                pinnedContacts.forEachIndexed { idx, contact ->
                                    IosContactRow(
                                        contact = contact,
                                        isEditing = isEditing,
                                        onClick = { onOpenContact(contact.channelId) },
                                        onLongClick = { menuContact = contact },
                                        onEditDeleteClick = { confirmClearContact = contact }
                                    )
                                    if (idx < pinnedContacts.lastIndex) {
                                        IosHairlineDivider(startPadding = if (isEditing) 104.dp else 72.dp)
                                    }
                                }
                            }
                        }
                    }
                }

                if (regularContacts.isNotEmpty()) {
                    item(key = "section_regular") {
                        Column {
                            if (pinnedContacts.isNotEmpty()) {
                                IosSectionHeader("所有服务")
                            }
                            IosGroupedCard {
                                regularContacts.forEachIndexed { idx, contact ->
                                    IosContactRow(
                                        contact = contact,
                                        isEditing = isEditing,
                                        onClick = { onOpenContact(contact.channelId) },
                                        onLongClick = { menuContact = contact },
                                        onEditDeleteClick = { confirmClearContact = contact }
                                    )
                                    if (idx < regularContacts.lastIndex) {
                                        IosHairlineDivider(startPadding = if (isEditing) 104.dp else 72.dp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Long-press quick options dialog (Pin / Mute / Clear Messages / Delete Channel / Icon)
    menuContact?.let { c ->
        AlertDialog(
            onDismissRequest = { menuContact = null },
            containerColor = ios.cardBackground,
            shape = RoundedCornerShape(16.dp),
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ServiceAvatar(c.name, c.channelId, c.customEmoji, size = 34.dp)
                    Spacer(Modifier.width(10.dp))
                    Text(c.name, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, color = ios.label)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        IosSecondaryButton(
                            text = if (c.pinned) "取消置顶" else "置顶服务",
                            onClick = {
                                onTogglePin(c.channelId)
                                menuContact = null
                            },
                            modifier = Modifier.weight(1f)
                        )
                        IosSecondaryButton(
                            text = if (c.muted) "恢复提醒" else "免打扰",
                            onClick = {
                                onToggleMute(c.channelId)
                                menuContact = null
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        IosSecondaryButton(
                            text = "清空消息",
                            textColor = ios.red,
                            icon = Icons.Default.DeleteOutline,
                            onClick = {
                                menuContact = null
                                confirmClearContact = c
                            },
                            modifier = Modifier.weight(1f)
                        )
                        if (c.channel != null) {
                            IosSecondaryButton(
                                text = "删除通道",
                                textColor = ios.red,
                                onClick = {
                                    menuContact = null
                                    confirmDeleteChannelContact = c
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Text("更换服务图标", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = ios.secondaryLabel)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PRESET_SERVICE_EMOJIS.forEach { em ->
                            val isSelected = resolveServiceEmoji(c.name, c.customEmoji) == em
                            Surface(
                                color = if (isSelected) ios.blue.copy(alpha = 0.14f) else ios.fillBackground,
                                shape = RoundedCornerShape(10.dp),
                                border = if (isSelected) BorderStroke(1.5.dp, ios.blue) else null,
                                onClick = {
                                    onChangeEmoji(c.channelId, em)
                                    menuContact = null
                                }
                            ) {
                                Box(
                                    modifier = Modifier.size(38.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(em, fontSize = 18.sp)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { menuContact = null }) {
                    Text("完成", color = ios.blue, fontWeight = FontWeight.SemiBold)
                }
            }
        )
    }

    // Confirm clear messages of a single service (or delete channel directly from edit mode)
    confirmClearContact?.let { c ->
        AlertDialog(
            onDismissRequest = { confirmClearContact = null },
            containerColor = ios.cardBackground,
            shape = RoundedCornerShape(16.dp),
            title = {
                Text("管理「${c.name}」", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = ios.label)
            },
            text = {
                Text(
                    text = if (c.channel != null) {
                        "你可以仅清空该服务的历史消息（保留 Webhook 通道），或彻底删除该通道。"
                    } else {
                        "将永久删除「${c.name}」下的全部历史消息，此操作无法撤销。"
                    },
                    fontSize = 14.sp,
                    color = ios.secondaryLabel,
                    lineHeight = 20.sp
                )
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (c.channel != null) {
                        TextButton(
                            onClick = {
                                confirmClearContact = null
                                confirmDeleteChannelContact = c
                            }
                        ) {
                            Text("删除通道", color = ios.red)
                        }
                    }
                    TextButton(
                        onClick = {
                            onClearChannelMessages(c.channelId)
                            confirmClearContact = null
                        }
                    ) {
                        Text("清空消息", color = ios.red, fontWeight = FontWeight.SemiBold)
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearContact = null }) {
                    Text("取消", color = ios.secondaryLabel)
                }
            }
        )
    }

    // Confirm delete channel
    confirmDeleteChannelContact?.let { c ->
        AlertDialog(
            onDismissRequest = { confirmDeleteChannelContact = null },
            containerColor = ios.cardBackground,
            shape = RoundedCornerShape(16.dp),
            title = {
                Text("删除通道「${c.name}」？", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = ios.label)
            },
            text = {
                Text(
                    "删除后该通道的 Webhook 地址将立即失效。",
                    fontSize = 14.sp,
                    color = ios.secondaryLabel
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteChannel(c.channelId)
                        confirmDeleteChannelContact = null
                    }
                ) {
                    Text("删除", color = ios.red, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteChannelContact = null }) {
                    Text("取消", color = ios.secondaryLabel)
                }
            }
        )
    }

    // Confirm clear all messages
    if (confirmClearAll) {
        AlertDialog(
            onDismissRequest = { confirmClearAll = false },
            containerColor = ios.cardBackground,
            shape = RoundedCornerShape(16.dp),
            title = {
                Text("清空全部消息？", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = ios.label)
            },
            text = {
                Text(
                    "将删除所有服务下的历史推送记录（不会删除已创建的 Webhook 通道）。",
                    fontSize = 14.sp,
                    color = ios.secondaryLabel
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onClearAllMessages()
                        confirmClearAll = false
                    }
                ) {
                    Text("全部清空", color = ios.red, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearAll = false }) {
                    Text("取消", color = ios.secondaryLabel)
                }
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun IosContactRow(
    contact: ServiceContact,
    isEditing: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onEditDeleteClick: () -> Unit
) {
    val ios = IosColors
    val latest = contact.latestMessage
    val badgeColor = when {
        contact.muted -> ios.gray
        contact.highestPriority.equals("urgent", true) -> ios.red
        contact.highestPriority.equals("high", true) -> ios.orange
        else -> ios.blue
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = if (isEditing) onEditDeleteClick else onClick,
                onLongClick = onLongClick
            )
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (isEditing) {
            Icon(
                imageVector = Icons.Default.RemoveCircle,
                contentDescription = "删除或清空",
                tint = ios.red,
                modifier = Modifier
                    .size(22.dp)
                    .clickable(onClick = onEditDeleteClick)
            )
            Spacer(Modifier.width(10.dp))
        }

        ServiceAvatar(
            name = contact.name,
            channelId = contact.channelId,
            customEmoji = contact.customEmoji,
            size = 46.dp
        )

        Spacer(Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = contact.name,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 16.sp,
                        color = ios.label,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (contact.pinned) {
                        Spacer(Modifier.width(5.dp))
                        Icon(
                            Icons.Default.PushPin,
                            contentDescription = "置顶",
                            tint = ios.orange,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }

                Spacer(Modifier.width(8.dp))
                if (isEditing) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(7.dp))
                            .background(ios.red)
                            .clickable(onClick = onEditDeleteClick)
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "删除",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = formatContactTime(contact.lastActivityAt),
                            fontSize = 13.sp,
                            color = ios.secondaryLabel
                        )
                        IosChevron()
                    }
                }
            }

            Spacer(Modifier.height(3.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val previewText = buildAnnotatedString {
                    if (latest == null) {
                        append("暂无消息，点击进入测试")
                    } else {
                        when (latest.priority.lowercase()) {
                            "urgent" -> withStyle(SpanStyle(color = ios.red, fontWeight = FontWeight.SemiBold)) {
                                append("[紧急] ")
                            }
                            "high" -> withStyle(SpanStyle(color = ios.orange, fontWeight = FontWeight.SemiBold)) {
                                append("[重要] ")
                            }
                        }
                        val title = latest.parsedTitle.trim()
                        val body = latest.parsedBody.ifBlank { latest.rawBody }.replace("\n", " ").trim()
                        if (title.isNotEmpty() && title != contact.name) {
                            append("$title：$body")
                        } else {
                            append(body.ifEmpty { title })
                        }
                    }
                }

                Text(
                    text = previewText,
                    fontSize = 13.5.sp,
                    color = ios.secondaryLabel,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                Spacer(Modifier.width(8.dp))

                when {
                    !isEditing && contact.unreadCount > 0 -> {
                        Box(
                            modifier = Modifier
                                .defaultMinSize(minWidth = 20.dp, minHeight = 20.dp)
                                .clip(CircleShape)
                                .background(badgeColor)
                                .padding(horizontal = 6.dp, vertical = 1.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (contact.unreadCount > 99) "99+" else "${contact.unreadCount}",
                                color = Color.White,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    !isEditing && contact.muted -> {
                        Icon(
                            Icons.Default.NotificationsOff,
                            contentDescription = "免打扰",
                            tint = ios.tertiaryLabel,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
        }
    }
}
