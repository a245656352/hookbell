package com.hookbell.app.service

import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.core.app.NotificationManagerCompat
import com.hookbell.app.data.ApiClient
import com.hookbell.app.data.SettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class NotificationActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val notifId = intent.getIntExtra(EXTRA_NOTIFICATION_ID, -1)
        val msgId = intent.getLongExtra(EXTRA_MESSAGE_ID, -1L)
        val convKey = intent.getStringExtra(EXTRA_CONV_KEY).orEmpty()

        when (intent.action) {
            ACTION_COPY_TEXT -> {
                val text = intent.getStringExtra(EXTRA_COPY_TEXT).orEmpty()
                if (text.isNotBlank()) {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    clipboard.setPrimaryClip(ClipData.newPlainText("瑞通知", text))
                    Toast.makeText(context, "已复制: $text", Toast.LENGTH_SHORT).show()
                }
                dismissAndMarkRead(context, notifId, msgId, convKey)
            }
            ACTION_MARK_READ -> {
                dismissAndMarkRead(context, notifId, msgId, convKey)
            }
        }
    }

    private fun dismissAndMarkRead(context: Context, notifId: Int, msgId: Long, convKey: String) {
        if (convKey.isNotBlank()) {
            NotificationHelper.clearChannelNotification(context, convKey)
        } else if (notifId > 0) {
            NotificationManagerCompat.from(context).cancel(notifId)
        }
        if (msgId > 0L) {
            val pending = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val cfg = SettingsStore(context).loadConfig()
                    if (cfg.isConfigured) {
                        ApiClient().markMessageRead(cfg, msgId)
                    }
                } catch (_: Exception) {
                } finally {
                    pending.finish()
                }
            }
        }
    }

    companion object {
        const val ACTION_COPY_TEXT = "com.hookbell.app.ACTION_COPY_TEXT"
        const val ACTION_MARK_READ = "com.hookbell.app.ACTION_MARK_READ"
        const val EXTRA_COPY_TEXT = "extra_copy_text"
        const val EXTRA_NOTIFICATION_ID = "extra_notification_id"
        const val EXTRA_MESSAGE_ID = "extra_message_id"
        const val EXTRA_CONV_KEY = "extra_conv_key"
    }
}
