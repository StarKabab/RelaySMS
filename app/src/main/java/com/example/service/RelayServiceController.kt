package com.example.service

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.example.data.model.SmtpConfig

/**
 * Safely coordinates starting/stopping RelayForegroundService across Android versions
 * and provides zero-permission battery optimization checks and settings links.
 */
object RelayServiceController {

    fun sync(context: Context, config: SmtpConfig): Boolean {
        val shouldRun = config.forwardingEnabled && config.keepAliveEnabled
        return if (shouldRun) {
            start(context)
        } else {
            stop(context)
            false
        }
    }

    fun start(context: Context): Boolean {
        val appContext = context.applicationContext
        val intent = Intent(appContext, RelayForegroundService::class.java).apply {
            action = RelayForegroundService.ACTION_START
        }
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                ContextCompat.startForegroundService(appContext, intent)
            } else {
                appContext.startService(intent)
            }
            true
        } catch (_: Exception) {
            // Android 12+/14+ may defer FGS start in strict background contexts;
            // manifest-registered SmsReceiver continues to process incoming SMS broadcasts.
            false
        }
    }

    fun stop(context: Context) {
        val appContext = context.applicationContext
        runCatching {
            appContext.stopService(Intent(appContext, RelayForegroundService::class.java))
        }
    }

    fun isIgnoringBatteryOptimizations(context: Context): Boolean {
        val powerManager = context.getSystemService(PowerManager::class.java) ?: return false
        return powerManager.isIgnoringBatteryOptimizations(context.packageName)
    }

    fun openBatteryOptimizationSettings(context: Context) {
        val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching {
            context.startActivity(intent)
        }.onFailure {
            val fallback = Intent(Settings.ACTION_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(fallback) }
        }
    }
}
