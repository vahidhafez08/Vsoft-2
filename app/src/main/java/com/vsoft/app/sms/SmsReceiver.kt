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

        val parts = groupSmsParts(messages.mapNotNull { message ->
            message?.let {
                SmsPartInput(
                    sender = it.originatingAddress ?: it.displayOriginatingAddress ?: "",
                    body = it.messageBody ?: "",
                    timestamp = it.timestampMillis
                )
            }
        })
        if (parts.isEmpty()) return

        val inRial = SmsSettings.amountsInRial(app)
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                withTimeout(15_000L) {
                    val repo = EntryPointAccessors.fromApplication(app, SmsEntryPoint::class.java).smsInboxRepository()
                    var latest: SmsInboxEntity? = null
                    for (part in parts) {
                        val stored = repo.ingest(part.sender, part.body, part.timestamp, inRial)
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

internal data class SmsPartInput(val sender: String, val body: String, val timestamp: Long)
internal data class SmsGroupedPart(val sender: String, val body: String, val timestamp: Long)
internal fun groupSmsParts(messages: List<SmsPartInput>): List<SmsGroupedPart> {
    val result = ArrayList<SmsGroupedPart>()
    var lastLength = 0
    for (message in messages) {
        val previous = result.lastOrNull()
        val continues = previous != null && previous.sender == message.sender &&
            lastLength >= FULL_SEGMENT_MIN && previous.timestamp == message.timestamp
        if (continues) {
            result[result.lastIndex] = previous!!.copy(body = previous.body + message.body)
        } else {
            result.add(SmsGroupedPart(message.sender, message.body, message.timestamp))
        }
        lastLength = message.body.length
    }
    return result
}
private const val FULL_SEGMENT_MIN = 60
