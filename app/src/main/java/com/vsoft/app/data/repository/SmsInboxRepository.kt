package com.vsoft.app.data.repository

import androidx.room.withTransaction
import com.vsoft.app.data.db.AccountDao
import com.vsoft.app.data.db.AppDatabase
import com.vsoft.app.data.db.SmsInboxDao
import com.vsoft.app.data.db.TransactionDao
import com.vsoft.app.data.model.AccountEntity
import com.vsoft.app.data.model.SmsInboxEntity
import com.vsoft.app.data.model.SmsStatus
import com.vsoft.app.data.model.TransactionEntity
import com.vsoft.app.sms.SmsParser
import com.vsoft.app.util.DAY_MS
import com.vsoft.app.util.toLatinDigits
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SmsInboxRepository @Inject constructor(
    private val db: AppDatabase,
    private val smsDao: SmsInboxDao,
    private val accountDao: AccountDao,
    private val transactionDao: TransactionDao
) {
    fun observePending(): Flow<List<SmsInboxEntity>> = smsDao.observePending()
    fun observeRejected(): Flow<List<SmsInboxEntity>> = smsDao.observeRejected()
    fun observePendingCount(): Flow<Int> = smsDao.observePendingCount()
    suspend fun pendingCount(): Int = smsDao.pendingCountOnce()

    /**
     * Called for every incoming SMS. Stores it only if it clearly looks like a bank transaction and has not
     * been stored before. Returns the new row, or null when ignored / duplicate.
     */
    suspend fun ingest(sender: String, body: String, timestampMillis: Long, amountsInRial: Boolean): SmsInboxEntity? {
        val parsed = SmsParser.parse(body, amountsInRial) ?: return null
        val now = System.currentTimeMillis()
        val received = if (timestampMillis > 0L && timestampMillis <= now + DAY_MS) timestampMillis else now
        val last4: String? = parsed.cardLast4
        val bank: String? = parsed.bankName
        val entity = SmsInboxEntity(
            sender = sender.trim().take(64),
            body = body.trim().take(1000),
            receivedAtMillis = received,
            amount = parsed.amount,
            isIncome = parsed.isIncome,
            suggestedCategory = parsed.suggestedCategory,
            accountId = matchAccount(last4, bank, accountDao.getAllOnce()),
            cardLast4 = last4,
            bankName = bank,
            balanceAfter = parsed.balance,
            fingerprint = SmsParser.fingerprint(sender, body, timestampMillis.coerceAtLeast(0L)),
            createdAtMillis = now
        )
        val id = smsDao.insertIgnore(entity)
        return if (id > 0L) entity.copy(id = id) else null
    }

    private fun matchAccount(last4: String?, bank: String?, accounts: List<AccountEntity>): Long? {
        if (last4 != null) {
            val byCard = accounts.filter { it.last4.toLatinDigits().trim() == last4 }
            if (byCard.size == 1) return byCard[0].id
            if (byCard.size > 1) return null
        }
        if (bank != null) {
            val byBank = accounts.filter { SmsParser.accountNameMatchesBank(it.name, bank) }
            if (byBank.size == 1) return byBank[0].id
        }
        return null
    }

    /**
     * Turns a pending SMS into a real transaction. Atomic and idempotent: a second call for the same item
     * returns false and creates nothing.
     */
    suspend fun confirm(id: Long, amount: Long, isIncome: Boolean, category: String, accountId: Long?, note: String): Boolean {
        require(amount in 1..MAX_AMOUNT) { "invalid amount" }
        require(category.isNotBlank()) { "category required" }
        return db.withTransaction {
            val item = smsDao.getById(id) ?: return@withTransaction false
            if (item.status != SmsStatus.PENDING) return@withTransaction false
            val validAccount = accountId?.takeIf { wanted -> accountDao.getAllOnce().any { it.id == wanted } }
            val title = note.trim().take(250).ifBlank { "$category (پیامک بانکی)" }
            val txId = transactionDao.upsert(
                TransactionEntity(
                    title = title,
                    amount = amount,
                    isIncome = isIncome,
                    category = category,
                    dateMillis = item.receivedAtMillis,
                    accountId = validAccount,
                    debtId = null
                )
            )
            val changed = smsDao.transition(id, SmsStatus.PENDING, SmsStatus.CONFIRMED, txId)
            if (changed != 1) throw IllegalStateException("SMS item changed concurrently")
            true
        }
    }

    suspend fun reject(id: Long): Boolean = smsDao.transition(id, SmsStatus.PENDING, SmsStatus.REJECTED, null) == 1
    suspend fun restore(id: Long): Boolean = smsDao.transition(id, SmsStatus.REJECTED, SmsStatus.PENDING, null) == 1

    /** Forget handled items older than 90 days; pending ones are never removed. */
    suspend fun purgeOld() {
        smsDao.purgeOlderThan(System.currentTimeMillis() - 90L * DAY_MS)
    }

    private companion object {
        const val MAX_AMOUNT = 9_999_999_999_999L
    }
}
