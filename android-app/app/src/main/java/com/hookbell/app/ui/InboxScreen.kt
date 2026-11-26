package com.hookbell.app.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hookbell.app.ui.theme.HighColor
import com.hookbell.app.ui.theme.LowColor
import com.hookbell.app.ui.theme.NormalColor
import com.hookbell.app.ui.theme.UrgentColor
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun priorityColor(priority: String): Color = when (priority.lowercase()) {
    "urgent" -> UrgentColor
    "high" -> HighColor
    "low" -> LowColor
    else -> NormalColor
}

fun priorityLabel(priority: String): String = when (priority.lowercase()) {
    "urgent" -> "紧急"
    "high" -> "重要"
    "low" -> "静默"
    else -> "普通"
}

fun formatTimestamp(ms: Long): String {
    if (ms <= 0L) return ""
    val fmt = SimpleDateFormat("MM-dd HH:mm:ss", Locale.getDefault())
    return fmt.format(Date(ms))
}

fun prettyFormatJson(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return "(空 Payload)"
    return try {
        when {
            trimmed.startsWith("{") -> JSONObject(trimmed).toString(2)
            trimmed.startsWith("[") -> JSONArray(trimmed).toString(2)
            else -> trimmed
        }
    } catch (_: Exception) {
        trimmed
    }
}

fun copyToClipboard(context: Context, text: String, label: String = "已复制") {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText("瑞通知", text))
    Toast.makeText(context, label, Toast.LENGTH_SHORT).show()
}

fun openExternalUrl(context: Context, url: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    } catch (_: Exception) {
        Toast.makeText(context, "无法打开链接: $url", Toast.LENGTH_SHORT).show()
    }
}

@Composable
fun PriorityBadge(priority: String) {
    val color = priorityColor(priority)
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(color.copy(alpha = 0.13f))
            .padding(horizontal = 7.dp, vertical = 2.dp)
    ) {
        Text(
            text = priorityLabel(priority),
            color = color,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}
