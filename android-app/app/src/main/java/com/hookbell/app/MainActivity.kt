package com.hookbell.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import com.hookbell.app.service.NotificationHelper
import com.hookbell.app.ui.HookBellScreen
import com.hookbell.app.ui.MainViewModel
import com.hookbell.app.ui.theme.HookBellTheme

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    private val requestNotificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { _ -> }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        askNotificationPermissionIfNeeded()
        handleDeepLinkIntent(intent)

        setContent {
            HookBellTheme {
                HookBellScreen(viewModel = viewModel)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.onAppForegrounded()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleDeepLinkIntent(intent)
    }

    private fun handleDeepLinkIntent(intent: Intent?) {
        val openUpdate = intent?.getBooleanExtra(NotificationHelper.EXTRA_OPEN_UPDATE, false) == true
        if (openUpdate) {
            viewModel.checkForUpdate(silent = false, autoOpenDialog = true)
            return
        }
        val messageId = intent?.getLongExtra(NotificationHelper.EXTRA_MESSAGE_ID, -1L) ?: -1L
        if (messageId > 0L) {
            viewModel.openMessageById(messageId)
        }
    }

    private fun askNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                requestNotificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
}
