package com.example.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import com.example.RelaySmsApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Listens for incoming SMS broadcasts (protected by android.permission.BROADCAST_SMS in manifest),
 * merges multi-part PDUs per sender, evaluates keyword filter rules, and dispatches via SMTP.
 */
class SmsReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return

        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
        if (messages.isNullOrEmpty()) return

        // Group multipart SMS chunks by originating address while preserving timestamp
        val grouped = LinkedHashMap<String, Pair<StringBuilder, Long>>()
        for (sms in messages) {
            val sender = sms.displayOriginatingAddress ?: sms.originatingAddress ?: "Unknown"
            val entry = grouped.getOrPut(sender) {
                StringBuilder() to (sms.timestampMillis.takeIf { it > 0 } ?: System.currentTimeMillis())
            }
            entry.first.append(sms.messageBody.orEmpty())
        }

        val app = context.applicationContext as? RelaySmsApplication ?: return
        val repository = app.repository
        val pendingResult = goAsync()

        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                for ((sender, contentPair) in grouped) {
                    val body = contentPair.first.toString()
                    val timestamp = contentPair.second
                    repository.processIncomingSms(
                        sender = sender,
                        body = body,
                        timestampMillis = timestamp,
                        forceWhenPaused = false,
                    )
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
