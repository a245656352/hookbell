package com.hookbell.app.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.hookbell.app.MainActivity
import com.hookbell.app.R
import com.hookbell.app.data.AppReleaseInfo
import com.hookbell.app.data.WebhookMessage

object NotificationHelper {
    const val CHANNEL_SERVICE = "hookbell_service"
    const val CHANNEL_URGENT = "hookbell_urgent"
    const val CHANNEL_HIGH = "hookbell_high"
    const val CHANNEL_NORMAL = "hookbell_normal"
    const val CHANNEL_LOW = "hookbell_low"

    const val NOTIFICATION_ID_SERVICE = 1001
    const val NOTIFICATION_ID_UPDATE = 1002
    const val EXTRA_MESSAGE_ID = "extra_message_id"
    const val EXTRA_OPEN_UPDATE = "extra_open_update"

    fun createChannels(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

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
            "紧急告警 (Urgent)",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "紧急监控告警、服务宕机等高优先级 Webhook"
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 350, 150, 350, 150, 500)
        }

        val highChannel = NotificationChannel(
            CHANNEL_HIGH,
            "重要提醒 (High)",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "验证码、重要业务事件悬浮弹窗提醒"
            enableVibration(true)
        }

        val normalChannel = NotificationChannel(
            CHANNEL_NORMAL,
            "普通通知 (Normal)",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "常规 Webhook 通知"
        }

        val lowChannel = NotificationChannel(
            CHANNEL_LOW,
            "静默消息 (Low)",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "无声收纳的低优先级通知"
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
            else -> NotificationCompat.PRIORITY_DEFAULT
        }

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_MESSAGE_ID, msg.id)
        }
        val contentIntent = PendingIntent.getActivity(
            context,
            (msg.id % Int.MAX_VALUE).toInt(),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = msg.parsedTitle.ifBlank { msg.channelName.ifBlank { "瑞通知" } }
        val body = msg.parsedBody.ifBlank { msg.rawBody.take(300) }
        val notificationId = 2000 + (msg.id % 100000).toInt()

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setSubText(msg.channelName)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(compatPriority)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)

        // Action 1: One-tap copy verification code / text directly from notification shade
        if (msg.copyText.isNotBlank()) {
            val copyIntent = Intent(context, NotificationActionReceiver::class.java).apply {
                action = NotificationActionReceiver.ACTION_COPY_TEXT
                putExtra(NotificationActionReceiver.EXTRA_COPY_TEXT, msg.copyText)
                putExtra(NotificationActionReceiver.EXTRA_NOTIFICATION_ID, notificationId)
            }
            val copyPending = PendingIntent.getBroadcast(
                context,
                notificationId * 3 + 1,
                copyIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val label = if (msg.copyText.length <= 12) "复制: ${msg.copyText}" else "复制内容"
            builder.addAction(0, label, copyPending)
        }

        // Action 2: One-tap open URL
        if (msg.actionUrl.startsWith("http://") || msg.actionUrl.startsWith("https://")) {
            val urlIntent = Intent(Intent.ACTION_VIEW, Uri.parse(msg.actionUrl)).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            val urlPending = PendingIntent.getActivity(
                context,
                notificationId * 3 + 2,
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
            .setContentTitle("瑞通知发现新版本 v${release.versionName}")
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)

        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID_UPDATE, builder.build())
    }
}
