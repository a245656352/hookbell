package com.hookbell.app.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.hookbell.app.data.SettingsStore

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED ||
            intent.action == Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            val config = SettingsStore(context).loadConfig()
            if (config.isConfigured && config.backgroundServiceEnabled) {
                WebhookPushService.start(context)
            }
        }
    }
}
