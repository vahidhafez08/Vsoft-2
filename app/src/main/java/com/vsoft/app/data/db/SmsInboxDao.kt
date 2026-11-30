package com.vsoft.app.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.vsoft.app.data.model.SmsInboxEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SmsInboxDao {
    @Query("SELECT * FROM sms_inbox WHERE status = 'PENDING' ORDER BY receivedAtMillis DESC, id DESC")
    fun observePending(): Flow<List<SmsInboxEntity>>

    @Query("SELECT * FROM sms_inbox WHERE status = 'REJECTED' ORDER BY receivedAtMillis DESC, id DESC LIMIT 100")
    fun observeRejected(): Flow<List<SmsInboxEntity>>

    @Query("SELECT COUNT(*) FROM sms_inbox WHERE status = 'PENDING'")
    fun observePendingCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM sms_inbox WHERE status = 'PENDING'")
    suspend fun pendingCountOnce(): Int

    @Query("SELECT * FROM sms_inbox WHERE id = :id")
    suspend fun getById(id: Long): SmsInboxEntity?

    /** Returns -1 when an item with the same fingerprint already exists (duplicate delivery). */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(item: SmsInboxEntity): Long

    /** Atomic compare-and-set on the status; returns the number of rows changed (0 or 1). */
    @Query("UPDATE sms_inbox SET status = :toStatus, transactionId = :transactionId WHERE id = :id AND status = :fromStatus")
    suspend fun transition(id: Long, fromStatus: String, toStatus: String, transactionId: Long?): Int

    @Query("DELETE FROM sms_inbox WHERE status != 'PENDING' AND createdAtMillis < :before")
    suspend fun purgeOlderThan(before: Long): Int

    @Query("SELECT * FROM sms_inbox")
    suspend fun getAllOnce(): List<SmsInboxEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllRaw(items: List<SmsInboxEntity>)

    @Query("DELETE FROM sms_inbox")
    suspend fun deleteAllRaw()
}
