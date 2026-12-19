package com.example.service

import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.ServiceCompat
import com.example.RelaySmsApplication
import com.example.util.NotificationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * Sticky foreground service that keeps RelaySMS active in the background so incoming SMS
 * rules stay monitored reliably and the user always sees a quiet status notification with
 * a one-tap Pause control.
 */
class RelayForegroundService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var observerStarted = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val app = application as? RelaySmsApplication ?: run {
            stopSelf()
            return START_NOT_STICKY
        }

        when (intent?.action) {
            ACTION_STOP -> {
                stopForegroundSafely()
                stopSelf()
                return START_NOT_STICKY
            }

            ACTION_PAUSE_FORWARDING -> {
                app.repository.setForwardingEnabled(false)
                stopForegroundSafely()
                stopSelf()
                return START_NOT_STICKY
            }
        }

        val config = app.repository.smtpConfig.value
        if (!config.forwardingEnabled || !config.keepAliveEnabled) {
            stopForegroundSafely()
            stopSelf()
            return START_NOT_STICKY
        }

        val initialNotification = NotificationHelper.buildServiceNotification(
            context = this,
            activeRules = 0,
            activeRecipients = 0,
            smtpConfigured = config.isConfigured,
            pauseIntent = buildPausePendingIntent(),
        )

        try {
            val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            } else {
                0
            }
            ServiceCompat.startForeground(this, NOTIFICATION_ID, initialNotification, fgsType)
            _isRunning.value = true
        } catch (_: Exception) {
            _isRunning.value = false
            stopSelf()
            return START_NOT_STICKY
        }

        observeLiveCounts(app)
        return START_STICKY
    }

    private fun observeLiveCounts(app: RelaySmsApplication) {
        if (observerStarted) return
        observerStarted = true

        serviceScope.launch {
            combine(
                app.repository.rules,
                app.repository.recipients,
                app.repository.smtpConfig,
            ) { rules, recipients, cfg ->
                Triple(
                    rules.count { it.enabled },
                    recipients.count { it.enabled },
                    cfg,
                )
            }.collect { (activeRules, activeRecipients, cfg) ->
                if (!cfg.forwardingEnabled || !cfg.keepAliveEnabled) {
                    stopForegroundSafely()
                    stopSelf()
                    return@collect
                }
                val notification = NotificationHelper.buildServiceNotification(
                    context = this@RelayForegroundService,
                    activeRules = activeRules,
                    activeRecipients = activeRecipients,
                    smtpConfigured = cfg.isConfigured,
                    pauseIntent = buildPausePendingIntent(),
                )
                val manager = getSystemService(android.app.NotificationManager::class.java)
                manager?.notify(NOTIFICATION_ID, notification)
            }
        }
    }

    private fun buildPausePendingIntent(): PendingIntent {
        val pauseIntent = Intent(this, RelayForegroundService::class.java).apply {
            action = ACTION_PAUSE_FORWARDING
        }
        return PendingIntent.getService(
            this,
            101,
            pauseIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun stopForegroundSafely() {
        _isRunning.value = false
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val app = application as? RelaySmsApplication
        val config = app?.repository?.smtpConfig?.value
        if (config != null && config.forwardingEnabled && config.keepAliveEnabled) {
            scheduleRestart()
        }
        super.onTaskRemoved(rootIntent)
    }

    private fun scheduleRestart() {
        runCatching {
            val restartIntent = Intent(this, com.example.receiver.ServiceRestartReceiver::class.java)
            val pendingIntent = PendingIntent.getBroadcast(
                this,
                RESTART_REQUEST_CODE,
                restartIntent,
                PendingIntent.FLAG_ONE_SHOT or PendingIntent.FLAG_IMMUTABLE,
            )
            val alarmManager = getSystemService(android.app.AlarmManager::class.java) ?: return
            val triggerAt = android.os.SystemClock.elapsedRealtime() + RESTART_DELAY_MS
            alarmManager.setAndAllowWhileIdle(
                android.app.AlarmManager.ELAPSED_REALTIME_WAKEUP,
                triggerAt,
                pendingIntent,
            )
        }
    }

    override fun onDestroy() {
        _isRunning.value = false
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.example.relaysms.action.START_SERVICE"
        const val ACTION_STOP = "com.example.relaysms.action.STOP_SERVICE"
        const val ACTION_PAUSE_FORWARDING = "com.example.relaysms.action.PAUSE_FORWARDING"
        private const val NOTIFICATION_ID = 4201
        private const val RESTART_REQUEST_CODE = 4202
        private const val RESTART_DELAY_MS = 2_000L

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()
    }
}
