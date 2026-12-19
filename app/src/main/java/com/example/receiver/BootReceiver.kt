package com.example.receiver

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import com.example.RelaySmsApplication
import com.example.service.RelayServiceController
import com.example.util.NotificationHelper

/**
 * Automatically restores RelaySMS background monitoring after device reboot or app update.
 * Uses ACTION_BOOT_COMPLETED (after first unlock) so Android Keystore and Room storage are ready.
 */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED &&
            action != Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            return
        }

        val app = context.applicationContext as? RelaySmsApplication ?: return
        val config = app.repository.smtpConfig.value

        if (!config.forwardingEnabled || !config.autoStartOnBoot) return

        val hasSmsPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECEIVE_SMS,
        ) == PackageManager.PERMISSION_GRANTED

        app.repository.recordRecoveryTimestamp(System.currentTimeMillis())

        if (!hasSmsPermission) {
            NotificationHelper.postForwardNotification(
                context = context,
                title = "RelaySMS needs SMS permission",
                content = "Open RelaySMS to grant Receive SMS access after reboot.",
                isError = true,
            )
            return
        }

        val started = if (config.keepAliveEnabled) {
            RelayServiceController.start(context)
        } else {
            false
        }

        val reason = if (action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            "app update"
        } else {
            "reboot"
        }
        val statusText = when {
            started -> "Background forwarding resumed automatically after $reason."
            config.keepAliveEnabled -> "SMS forwarding is ready after $reason. Open app if background status is paused."
            else -> "Automatic SMS forwarding is active after $reason."
        }

        NotificationHelper.postForwardNotification(
            context = context,
            title = "RelaySMS recovered",
            content = statusText,
            isError = false,
        )
    }
}
