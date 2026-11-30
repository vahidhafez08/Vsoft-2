package com.vsoft.app.sms

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import com.vsoft.app.data.model.SmsInboxEntity
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

/**
 * Receives incoming SMS (RECEIVE_SMS only: the app never reads the SMS inbox). Messages that do not look like a
 * bank transaction are dropped immediately and never stored.
 */
class SmsReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent == null || intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        val app = context.applicationContext
        if (!SmsSettings.isEnabled(app)) return

        val messages = try {
            Telephony.Sms.Intents.getMessagesFromIntent(intent)
        } catch (_: Exception) {
            null
        }
        if (messages == null || messages.isEmpty()) return

        // A long SMS arrives as several parts from the same sender: stitch them back together.
        val bodies = LinkedHashMap<String, StringBuilder>()
        val stamps = HashMap<String, Long>()
        for (message in messages) {
            if (message == null) continue
            val sender = message.originatingAddress ?: message.displayOriginatingAddress ?: ""
            bodies.getOrPut(sender) { StringBuilder() }.append(message.messageBody ?: "")
            if (!stamps.containsKey(sender)) stamps[sender] = message.timestampMillis
        }
        if (bodies.isEmpty()) return

        val inRial = SmsSettings.amountsInRial(app)
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                withTimeout(8_000L) {
                    val repo = EntryPointAccessors.fromApplication(app, SmsEntryPoint::class.java).smsInboxRepository()
                    var latest: SmsInboxEntity? = null
                    for ((sender, body) in bodies) {
                        val stored = repo.ingest(sender, body.toString(), stamps[sender] ?: 0L, inRial)
                        if (stored != null) latest = stored
                    }
                    val newest = latest
                    if (newest != null) SmsNotifier.notifyPending(app, repo.pendingCount(), newest)
                }
            } catch (_: Exception) {
                // Never crash the broadcast; the message is simply not captured.
            } finally {
                pending?.finish()
            }
        }
    }
}
