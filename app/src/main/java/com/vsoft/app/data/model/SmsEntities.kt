package com.vsoft.app.data.model

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** Lifecycle of a bank SMS that was detected as a possible transaction. */
object SmsStatus {
    const val PENDING = "PENDING"
    const val CONFIRMED = "CONFIRMED"
    const val REJECTED = "REJECTED"
    val all: Set<String> = setOf(PENDING, CONFIRMED, REJECTED)
}

/**
 * A bank SMS that looks like a transaction and waits for the user to say what it was
 * (or that it is not a transaction at all). Only confirmed items become real [TransactionEntity] rows.
 * [amount] is already in the app unit (Toman).
 */
@Entity(tableName = "sms_inbox", indices = [Index(value = ["fingerprint"], unique = true)])
data class SmsInboxEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sender: String,
    val body: String,
    val receivedAtMillis: Long,
    val amount: Long,
    val isIncome: Boolean,
    val suggestedCategory: String? = null,
    val accountId: Long? = null,
    val cardLast4: String? = null,
    val bankName: String? = null,
    val balanceAfter: Long? = null,
    val status: String = SmsStatus.PENDING,
    val transactionId: Long? = null,
    val fingerprint: String,
    val createdAtMillis: Long
)
