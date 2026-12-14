package app.primer.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import app.primer.data.local.entity.DailyActivityEntity
import app.primer.data.local.entity.IntentionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface IntentionDao {
    @Query("SELECT * FROM intentions WHERE targetLocalDate = :date LIMIT 1")
    fun observeIntentionForDate(date: String): Flow<IntentionEntity?>

    @Query("SELECT * FROM intentions WHERE targetLocalDate = :date LIMIT 1")
    suspend fun getIntentionForDate(date: String): IntentionEntity?

    @Query("SELECT * FROM daily_activities WHERE scheduledLocalDate = :date ORDER BY position ASC")
    fun observeActivitiesForDate(date: String): Flow<List<DailyActivityEntity>>

    @Query("SELECT * FROM daily_activities WHERE scheduledLocalDate = :date ORDER BY position ASC")
    suspend fun getActivitiesForDate(date: String): List<DailyActivityEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertIntention(intention: IntentionEntity)

    @Update
    suspend fun updateIntention(intention: IntentionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertActivities(activities: List<DailyActivityEntity>)

    @Update
    suspend fun updateActivity(activity: DailyActivityEntity)

    @Update
    suspend fun updateActivities(activities: List<DailyActivityEntity>)

    @Query("DELETE FROM daily_activities WHERE id = :activityId")
    suspend fun deleteActivity(activityId: String)

    @Query("SELECT COALESCE(MAX(position), -1) FROM daily_activities WHERE scheduledLocalDate = :date")
    suspend fun maxPositionForDate(date: String): Int

    @Transaction
    suspend fun replacePlanForDate(
        intention: IntentionEntity,
        activities: List<DailyActivityEntity>,
    ) {
        val existing = getIntentionForDate(intention.targetLocalDate)
        val resolvedIntention = if (existing != null) {
            deleteActivitiesForDate(intention.targetLocalDate)
            intention.copy(
                id = existing.id,
                createdAtEpochMillis = existing.createdAtEpochMillis,
            )
        } else {
            intention
        }
        upsertIntention(resolvedIntention)
        insertActivities(activities.map { it.copy(intentionId = resolvedIntention.id) })
    }

    @Query("DELETE FROM daily_activities WHERE scheduledLocalDate = :date")
    suspend fun deleteActivitiesForDate(date: String)

    @Query("DELETE FROM daily_activities")
    suspend fun deleteAllActivities()

    @Query("DELETE FROM intentions")
    suspend fun deleteAllIntentions()

    @Query("DELETE FROM intentions WHERE targetLocalDate = :date")
    suspend fun deleteIntentionForDate(date: String)

    @Query(
        "SELECT " +
            "(SELECT COUNT(*) FROM daily_activities WHERE status = :completedStatus) AS completedCount, " +
            "(SELECT COUNT(DISTINCT scheduledLocalDate) FROM daily_activities WHERE status = :completedStatus) AS daysWithCompletion",
    )
    fun observeAllTimeInsights(completedStatus: String): Flow<AllTimeInsightsRow>

    @Query(
        "SELECT COUNT(*) AS totalCount, " +
            "COALESCE(SUM(CASE WHEN status = :completedStatus THEN 1 ELSE 0 END), 0) AS completedCount, " +
            "COALESCE(SUM(CASE WHEN status = :skippedStatus THEN 1 ELSE 0 END), 0) AS skippedCount " +
            "FROM daily_activities WHERE scheduledLocalDate BETWEEN :startDate AND :endDate",
    )
    fun observeRangeInsights(
        startDate: String,
        endDate: String,
        completedStatus: String,
        skippedStatus: String,
    ): Flow<RangeInsightsRow>
}

data class AllTimeInsightsRow(
    val completedCount: Int,
    val daysWithCompletion: Int,
)

data class RangeInsightsRow(
    val totalCount: Int,
    val completedCount: Int,
    val skippedCount: Int,
)
