package app.primer.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import app.primer.data.local.entity.ReminderEventEntity

@Dao
interface ReminderDao {
    @Query("SELECT * FROM reminder_events WHERE idempotencyKey = :key LIMIT 1")
    suspend fun getByKey(key: String): ReminderEventEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(event: ReminderEventEntity): Long

    @Query("UPDATE reminder_events SET status = :status, sentAtEpochMillis = :sentAt WHERE idempotencyKey = :key")
    suspend fun markStatus(key: String, status: String, sentAt: Long?)

    @Query("SELECT * FROM reminder_events WHERE localDate = :date ORDER BY scheduledAtEpochMillis ASC")
    suspend fun getForDate(date: String): List<ReminderEventEntity>

    @Query("SELECT COUNT(*) FROM reminder_events WHERE localDate = :date AND triggerType = :type AND status = 'SENT'")
    suspend fun countSentByType(date: String, type: String): Int

    @Query("SELECT MAX(sentAtEpochMillis) FROM reminder_events WHERE localDate = :date AND status = 'SENT'")
    suspend fun lastSentAt(date: String): Long?

    @Query("DELETE FROM reminder_events WHERE localDate < :beforeDate")
    suspend fun deleteOlderThan(beforeDate: String)

    @Query("DELETE FROM reminder_events")
    suspend fun deleteAll()
}
