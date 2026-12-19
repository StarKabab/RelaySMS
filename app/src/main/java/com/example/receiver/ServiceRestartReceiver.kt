package com.example.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.RelaySmsApplication
import com.example.service.RelayServiceController

/**
 * Private internal receiver invoked when the task is swiped away from Recents,
 * gently restarting RelayForegroundService if forwarding and keep-alive remain enabled.
 */
class ServiceRestartReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as? RelaySmsApplication ?: return
        val config = app.repository.smtpConfig.value
        if (config.forwardingEnabled && config.keepAliveEnabled) {
            RelayServiceController.start(context)
        }
    }
}
