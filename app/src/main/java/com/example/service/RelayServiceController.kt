package com.example.service

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.example.data.model.SmtpConfig
import java.util.Locale

/**
 * Safely coordinates starting/stopping RelayForegroundService across Android versions
 * and provides zero-permission battery optimization, App Info, and OEM autostart links.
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
            openAppDetailsSettings(context)
        }
    }

    fun openAppDetailsSettings(context: Context) {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching {
            context.startActivity(intent)
        }.onFailure {
            runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }
        }
    }

    /**
     * Attempts to open OEM-specific Autostart / Background Activity settings when present.
     * Falls back cleanly to standard Android App Info settings if unavailable.
     */
    fun openOemBackgroundSettings(context: Context) {
        val manufacturer = Build.MANUFACTURER.lowercase(Locale.ROOT)
        val candidates = when {
            manufacturer.contains("xiaomi") || manufacturer.contains("redmi") || manufacturer.contains("poco") -> listOf(
                ComponentName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"),
            )
            manufacturer.contains("oppo") || manufacturer.contains("realme") || manufacturer.contains("oneplus") -> listOf(
                ComponentName("com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity"),
                ComponentName("com.oppo.safe", "com.oppo.safe.permission.startup.StartupAppListActivity"),
                ComponentName("com.oplus.battery", "com.oplus.powermanager.fuelgaue.PowerUsageModelActivity"),
            )
            manufacturer.contains("vivo") || manufacturer.contains("iqoo") -> listOf(
                ComponentName("com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"),
                ComponentName("com.iqoo.secure", "com.iqoo.secure.ui.phoneoptimize.AddWhiteListActivity"),
            )
            manufacturer.contains("huawei") || manufacturer.contains("honor") -> listOf(
                ComponentName("com.huawei.systemmanager", "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity"),
                ComponentName("com.huawei.systemmanager", "com.huawei.systemmanager.optimize.process.ProtectActivity"),
            )
            manufacturer.contains("asus") -> listOf(
                ComponentName("com.asus.mobilemanager", "com.asus.mobilemanager.autostart.AutoStartActivity"),
            )
            manufacturer.contains("samsung") -> listOf(
                ComponentName("com.samsung.android.lool", "com.samsung.android.sm.battery.ui.BatteryActivity"),
            )
            else -> emptyList()
        }

        for (component in candidates) {
            val started = runCatching {
                val intent = Intent().apply {
                    this.component = component
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                true
            }.getOrDefault(false)
            if (started) return
        }
        openAppDetailsSettings(context)
    }

    fun manufacturerHint(): String {
        val m = Build.MANUFACTURER.lowercase(Locale.ROOT)
        return when {
            m.contains("xiaomi") || m.contains("redmi") || m.contains("poco") ->
                "On Xiaomi/Redmi/POCO: enable Autostart, set Battery saver to \"No restrictions\", and lock RelaySMS in Recents."
            m.contains("oppo") || m.contains("realme") || m.contains("oneplus") ->
                "On OPPO/Realme/OnePlus: enable Auto-launch and \"Allow background activity\", and lock RelaySMS in Recents."
            m.contains("vivo") || m.contains("iqoo") ->
                "On Vivo/iQOO: enable Autostart and High background power usage, and lock RelaySMS in Recents."
            m.contains("samsung") ->
                "On Samsung: set Battery to \"Unrestricted\" and add RelaySMS to \"Never sleeping apps\"."
            m.contains("huawei") || m.contains("honor") ->
                "On Huawei/Honor: switch App Launch to Manual and enable Auto-launch and Run in background."
            else ->
                "Set Battery usage to \"Unrestricted\" in App Info and lock RelaySMS in your Recent Apps screen if supported."
        }
    }
}
