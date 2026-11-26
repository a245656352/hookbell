package com.hookbell.app.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.Person
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.IconCompat
import com.hookbell.app.MainActivity
import com.hookbell.app.R
import com.hookbell.app.data.AppReleaseInfo
import com.hookbell.app.data.WebhookMessage
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs

object NotificationHelper {
    const val CHANNEL_SERVICE = "hookbell_service"
    // Fresh SMS-style channels so Android applies IMPORTANCE_HIGH heads-up + SMS sound/vibration cleanly
    const val CHANNEL_URGENT = "ruinotify_sms_urgent"
    const val CHANNEL_HIGH = "ruinotify_sms_high"
    const val CHANNEL_NORMAL = "ruinotify_sms_normal"
    const val CHANNEL_LOW = "ruinotify_sms_low"

    const val NOTIFICATION_ID_SERVICE = 1001
    const val NOTIFICATION_ID_UPDATE = 1002
    const val EXTRA_MESSAGE_ID = "extra_message_id"
    const val EXTRA_OPEN_UPDATE = "extra_open_update"

    private data class CachedSmsLine(
        val text: String,
        val timestamp: Long
    )

    // Keep recent messages per sender channel so consecutive alerts stack like a real SMS thread
    private val activeConversations = ConcurrentHashMap<String, MutableList<CachedSmsLine>>()

    private val SMS_AVATAR_COLORS = intArrayOf(
        0xFF007AFF.toInt(), // iOS Blue
        0xFF34C759.toInt(), // iOS Green
        0xFF5856D6.toInt(), // iOS Indigo
        0xFFFF9500.toInt(), // iOS Orange
        0xFF30B0C7.toInt(), // iOS Teal
        0xFFFF2D55.toInt(), // iOS Pink
        0xFFAF52DE.toInt()  // iOS Purple
    )

    fun createChannels(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val smsSound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val audioAttrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION_COMMUNICATION_INSTANT)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val serviceChannel = NotificationChannel(
            CHANNEL_SERVICE,
            "后台推送连接状态",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "保持与瑞通知中继服务器的实时推送连接"
            setShowBadge(false)
        }

        val urgentChannel = NotificationChannel(
            CHANNEL_URGENT,
            "紧急短信告警 (Urgent)",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "紧急监控告警、服务宕机等强提醒短信通知"
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 280, 120, 280, 120, 420)
            setSound(smsSound, audioAttrs)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            setShowBadge(true)
        }

        val highChannel = NotificationChannel(
            CHANNEL_HIGH,
            "重要短信通知 (High)",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "验证码、重要事件悬浮横幅短信提醒"
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 180, 90, 180)
            setSound(smsSound, audioAttrs)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            setShowBadge(true)
        }

        val normalChannel = NotificationChannel(
            CHANNEL_NORMAL,
            "普通短信通知 (Normal)",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "像系统短信一样顶部横幅弹出提醒"
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 150)
            setSound(smsSound, audioAttrs)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            setShowBadge(true)
        }

        val lowChannel = NotificationChannel(
            CHANNEL_LOW,
            "静默短信收纳 (Low)",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "无声收纳的低优先级通知"
            setShowBadge(false)
        }

        manager.createNotificationChannels(
            listOf(serviceChannel, urgentChannel, highChannel, normalChannel, lowChannel)
        )
    }

    fun buildServiceNotification(context: Context, statusText: String): Notification {
        val openIntent = Intent(context, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(context, CHANNEL_SERVICE)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("瑞通知 推送服务")
            .setContentText(statusText)
            .setOngoing(true)
            .setSilent(true)
            .setContentIntent(pendingIntent)
            .build()
    }

    fun conversationKey(channelId: String?, channelName: String): String {
        return channelId?.takeIf { it.isNotBlank() } ?: "_name_${channelName.ifBlank { "default" }}"
    }

    fun notificationIdForConversation(convKey: String): Int {
        return 3000 + (abs(convKey.hashCode()) % 50000)
    }

    fun clearChannelNotification(context: Context, convKey: String) {
        activeConversations.remove(convKey)
        NotificationManagerCompat.from(context).cancel(notificationIdForConversation(convKey))
    }

    fun clearAllSmsConversations(context: Context) {
        val keys = activeConversations.keys.toList()
        activeConversations.clear()
        val mgr = NotificationManagerCompat.from(context)
        for (k in keys) {
            mgr.cancel(notificationIdForConversation(k))
        }
    }

    private fun resolveSenderColor(name: String, convKey: String): Int {
        val lower = name.lowercase(Locale.getDefault())
        return when {
            lower.contains("验证") || lower.contains("otp") || lower.contains("短信") -> 0xFF34C759.toInt()
            lower.contains("github") || lower.contains("git") -> 0xFF5856D6.toInt()
            lower.contains("阿里") || lower.contains("服务器") || lower.contains("vps") -> 0xFF007AFF.toInt()
            lower.contains("监控") || lower.contains("告警") -> 0xFFFF3B30.toInt()
            lower.contains("车") -> 0xFF30B0C7.toInt()
            else -> SMS_AVATAR_COLORS[abs((convKey + name).hashCode()) % SMS_AVATAR_COLORS.size]
        }
    }

    private fun createSenderAvatarBitmap(name: String, convKey: String): Bitmap {
        val sizePx = 128
        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = resolveSenderColor(name, convKey)
            style = Paint.Style.FILL
        }
        canvas.drawCircle(sizePx / 2f, sizePx / 2f, sizePx / 2f, bgPaint)

        val initial = name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "瑞"
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 58f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val fm = textPaint.fontMetrics
        val textY = sizePx / 2f - (fm.ascent + fm.descent) / 2f
        canvas.drawText(initial, sizePx / 2f, textY, textPaint)
        return bmp
    }

    fun showWebhookNotification(context: Context, msg: WebhookMessage) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val channelId = when (msg.priority.lowercase()) {
            "urgent" -> CHANNEL_URGENT
            "high" -> CHANNEL_HIGH
            "low" -> CHANNEL_LOW
            else -> CHANNEL_NORMAL
        }

        val compatPriority = when (msg.priority.lowercase()) {
            "urgent" -> NotificationCompat.PRIORITY_MAX
            "high" -> NotificationCompat.PRIORITY_HIGH
            "low" -> NotificationCompat.PRIORITY_LOW
            else -> NotificationCompat.PRIORITY_HIGH
        }

        val senderName = msg.channelName.ifBlank { "瑞通知" }
        val convKey = conversationKey(msg.channelId, senderName)
        val notificationId = notificationIdForConversation(convKey)

        // Format SMS message text cleanly: "[标题] 正文" (avoid repeating senderName)
        val rawTitle = msg.parsedTitle.trim()
        val rawBody = msg.parsedBody.ifBlank { msg.rawBody.take(300) }.trim()
        val smsText = when {
            rawTitle.isBlank() || rawTitle == senderName -> rawBody.ifBlank { senderName }
            rawBody.isBlank() -> rawTitle
            else -> "【$rawTitle】$rawBody"
        }

        val ts = if (msg.createdAt > 0L) msg.createdAt else System.currentTimeMillis()
        val history = activeConversations.computeIfAbsent(convKey) { mutableListOf() }
        val snapshot = synchronized(history) {
            history.add(CachedSmsLine(smsText, ts))
            while (history.size > 5) {
                history.removeAt(0)
            }
            history.toList()
        }

        val avatarBmp = createSenderAvatarBitmap(senderName, convKey)
        val senderPerson = Person.Builder()
            .setKey(convKey)
            .setName(senderName)
            .setIcon(IconCompat.createWithBitmap(avatarBmp))
            .build()

        val mePerson = Person.Builder()
            .setKey("me")
            .setName("我")
            .build()

        val messagingStyle = NotificationCompat.MessagingStyle(mePerson)
            .setGroupConversation(false)
        for (line in snapshot) {
            messagingStyle.addMessage(line.text, line.timestamp, senderPerson)
        }

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_MESSAGE_ID, msg.id)
        }
        val contentIntent = PendingIntent.getActivity(
            context,
            notificationId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_notification)
            .setLargeIcon(avatarBmp)
            .setColor(0xFF007AFF.toInt())
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setStyle(messagingStyle)
            .setContentTitle(senderName)
            .setContentText(smsText)
            .setWhen(ts)
            .setShowWhen(true)
            .setPriority(compatPriority)
            .setDefaults(NotificationCompat.DEFAULT_LIGHTS)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)

        // Action 1: One-tap copy verification code (like native SMS OTP banner!)
        if (msg.copyText.isNotBlank()) {
            val copyIntent = Intent(context, NotificationActionReceiver::class.java).apply {
                action = NotificationActionReceiver.ACTION_COPY_TEXT
                putExtra(NotificationActionReceiver.EXTRA_COPY_TEXT, msg.copyText)
                putExtra(NotificationActionReceiver.EXTRA_NOTIFICATION_ID, notificationId)
                putExtra(NotificationActionReceiver.EXTRA_MESSAGE_ID, msg.id)
                putExtra(NotificationActionReceiver.EXTRA_CONV_KEY, convKey)
            }
            val copyPending = PendingIntent.getBroadcast(
                context,
                notificationId * 4 + 1,
                copyIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val label = if (msg.copyText.length <= 12) "复制 ${msg.copyText}" else "复制内容"
            builder.addAction(0, label, copyPending)
        }

        // Action 2: Mark as read right from notification shade (like native SMS!)
        val markReadIntent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = NotificationActionReceiver.ACTION_MARK_READ
            putExtra(NotificationActionReceiver.EXTRA_NOTIFICATION_ID, notificationId)
            putExtra(NotificationActionReceiver.EXTRA_MESSAGE_ID, msg.id)
            putExtra(NotificationActionReceiver.EXTRA_CONV_KEY, convKey)
        }
        val markReadPending = PendingIntent.getBroadcast(
            context,
            notificationId * 4 + 2,
            markReadIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        builder.addAction(0, "标为已读", markReadPending)

        // Action 3: One-tap open URL
        if (msg.actionUrl.startsWith("http://") || msg.actionUrl.startsWith("https://")) {
            val urlIntent = Intent(Intent.ACTION_VIEW, Uri.parse(msg.actionUrl)).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            val urlPending = PendingIntent.getActivity(
                context,
                notificationId * 4 + 3,
                urlIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(0, "打开链接", urlPending)
        }

        NotificationManagerCompat.from(context).notify(notificationId, builder.build())
    }

    fun showAppUpdateNotification(context: Context, release: AppReleaseInfo) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_UPDATE, true)
        }
        val contentIntent = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID_UPDATE,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val body = release.changelog.ifBlank { "点击打开瑞通知，立即在线下载安装新版本。" }
        val builder = NotificationCompat.Builder(context, CHANNEL_HIGH)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(0xFF007AFF.toInt())
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentTitle("瑞通知发现新版本 v${release.versionName}")
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)

        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID_UPDATE, builder.build())
    }
}
