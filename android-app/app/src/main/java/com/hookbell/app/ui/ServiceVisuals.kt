package com.hookbell.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hookbell.app.ui.theme.IosBlueLight
import com.hookbell.app.ui.theme.IosGreenLight
import com.hookbell.app.ui.theme.IosIndigo
import com.hookbell.app.ui.theme.IosOrangeLight
import com.hookbell.app.ui.theme.IosPink
import com.hookbell.app.ui.theme.IosPurple
import com.hookbell.app.ui.theme.IosTeal
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

val PRESET_SERVICE_EMOJIS = listOf(
    "🔔", "🖥️", "🔐", "🐙", "🐉", "📡",
    "🚀", "⚡", "🛡️", "📦", "💳", "🤖",
    "📊", "🌐", "📧", "🏠", "🧪", "🛠️"
)

// Pure flat iOS system icon palette (no heavy gradients)
private val IOS_FLAT_AVATAR_COLORS = listOf(
    IosBlueLight,
    IosGreenLight,
    IosIndigo,
    IosOrangeLight,
    IosTeal,
    IosPink,
    IosPurple,
    Color(0xFF636366)
)

fun resolveServiceEmoji(name: String, customEmoji: String): String {
    if (customEmoji.isNotBlank()) return customEmoji
    val lower = name.lowercase(Locale.getDefault())
    return when {
        lower.contains("验证") || lower.contains("otp") || lower.contains("短信") || lower.contains("code") -> "🔐"
        lower.contains("github") || lower.contains("git") || lower.contains("action") -> "🐙"
        lower.contains("阿里") || lower.contains("腾讯") || lower.contains("服务器") || lower.contains("ssh") || lower.contains("vps") || lower.contains("linux") -> "🖥️"
        lower.contains("青龙") || lower.contains("脚本") || lower.contains("定时") || lower.contains("cron") -> "🐉"
        lower.contains("uptime") || lower.contains("kuma") || lower.contains("监控") || lower.contains("告警") || lower.contains("grafana") -> "📡"
        lower.contains("ai") || lower.contains("bot") || lower.contains("gpt") || lower.contains("claude") || lower.contains("gemini") -> "🤖"
        lower.contains("支付") || lower.contains("订单") || lower.contains("账单") || lower.contains("pay") -> "💳"
        lower.contains("nas") || lower.contains("群晖") || lower.contains("下载") || lower.contains("家") -> "🏠"
        else -> "🔔"
    }
}

fun resolveServiceFlatColor(name: String, channelId: String): Color {
    val lower = name.lowercase(Locale.getDefault())
    return when {
        lower.contains("验证") || lower.contains("otp") || lower.contains("短信") -> IosGreenLight
        lower.contains("github") || lower.contains("git") -> IosIndigo
        lower.contains("阿里") || lower.contains("服务器") || lower.contains("vps") -> IosBlueLight
        lower.contains("青龙") || lower.contains("脚本") -> IosOrangeLight
        lower.contains("uptime") || lower.contains("kuma") || lower.contains("监控") -> IosTeal
        lower.contains("支付") || lower.contains("告警") -> IosPink
        lower.contains("默认") -> IosBlueLight
        else -> IOS_FLAT_AVATAR_COLORS[abs((channelId + name).hashCode()) % IOS_FLAT_AVATAR_COLORS.size]
    }
}

@Composable
fun ServiceAvatar(
    name: String,
    channelId: String,
    customEmoji: String = "",
    size: Dp = 44.dp
) {
    val emoji = resolveServiceEmoji(name, customEmoji)
    val bgColor = resolveServiceFlatColor(name, channelId)
    val corner = (size.value * 0.26f).dp
    val fontSize = (size.value * 0.45f).sp

    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(corner))
            .background(bgColor),
        contentAlignment = Alignment.Center
    ) {
        Text(text = emoji, fontSize = fontSize)
    }
}

fun formatContactTime(ms: Long): String {
    if (ms <= 0L) return ""
    val now = Calendar.getInstance()
    val target = Calendar.getInstance().apply { timeInMillis = ms }

    val diffMs = now.timeInMillis - ms
    if (diffMs in 0..59_999L) return "刚刚"

    val sameDay = now.get(Calendar.YEAR) == target.get(Calendar.YEAR) &&
        now.get(Calendar.DAY_OF_YEAR) == target.get(Calendar.DAY_OF_YEAR)
    if (sameDay) {
        return SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(ms))
    }

    val yesterday = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
    val isYesterday = yesterday.get(Calendar.YEAR) == target.get(Calendar.YEAR) &&
        yesterday.get(Calendar.DAY_OF_YEAR) == target.get(Calendar.DAY_OF_YEAR)
    if (isYesterday) {
        return "昨天"
    }

    return if (now.get(Calendar.YEAR) == target.get(Calendar.YEAR)) {
        SimpleDateFormat("M月d日", Locale.getDefault()).format(Date(ms))
    } else {
        SimpleDateFormat("yy/M/d", Locale.getDefault()).format(Date(ms))
    }
}

fun formatChatDividerTime(ms: Long): String {
    if (ms <= 0L) return ""
    val now = Calendar.getInstance()
    val target = Calendar.getInstance().apply { timeInMillis = ms }
    val sameDay = now.get(Calendar.YEAR) == target.get(Calendar.YEAR) &&
        now.get(Calendar.DAY_OF_YEAR) == target.get(Calendar.DAY_OF_YEAR)
    return if (sameDay) {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(ms))
    } else {
        SimpleDateFormat("M月d日 HH:mm", Locale.getDefault()).format(Date(ms))
    }
}
