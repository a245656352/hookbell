package com.hookbell.app

import android.app.Application
import com.hookbell.app.service.NotificationHelper

class HookBellApp : Application() {
    override fun onCreate() {
        super.onCreate()
        NotificationHelper.createChannels(this)
    }
}
