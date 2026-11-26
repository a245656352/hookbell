package com.hookbell.app.service

import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.core.app.NotificationManagerCompat

class NotificationActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_COPY_TEXT) {
            val text = intent.getStringExtra(EXTRA_COPY_TEXT).orEmpty()
            if (text.isNotBlank()) {
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("HookBell", text))
                Toast.makeText(context, "已复制: $text", Toast.LENGTH_SHORT).show()
            }
            val notifId = intent.getIntExtra(EXTRA_NOTIFICATION_ID, -1)
            if (notifId > 0) {
                NotificationManagerCompat.from(context).cancel(notifId)
            }
        }
    }

    companion object {
        const val ACTION_COPY_TEXT = "com.hookbell.app.ACTION_COPY_TEXT"
        const val EXTRA_COPY_TEXT = "extra_copy_text"
        const val EXTRA_NOTIFICATION_ID = "extra_notification_id"
    }
}
