package app.primer.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "daily_activities",
    foreignKeys = [
        ForeignKey(
            entity = IntentionEntity::class,
            parentColumns = ["id"],
            childColumns = ["intentionId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = RoutineStepEntity::class,
            parentColumns = ["id"],
            childColumns = ["routineStepId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [
        Index(value = ["intentionId"]),
        Index(value = ["routineStepId"]),
        Index(value = ["scheduledLocalDate", "position"]),
    ],
)
data class DailyActivityEntity(
    @PrimaryKey val id: String,
    val intentionId: String?,
    val routineStepId: String?,
    val scheduledLocalDate: String,
    val titleSnapshot: String,
    val status: String,
    val position: Int,
    val isFirstAction: Boolean = false,
    val scheduledLocalTime: String? = null,
    val durationMinutes: Int? = null,
    val createdAtEpochMillis: Long,
    val completedAtEpochMillis: Long?,
)
