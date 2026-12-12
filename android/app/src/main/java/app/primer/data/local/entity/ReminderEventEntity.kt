package app.primer.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "reminder_events",
    indices = [Index(value = ["idempotencyKey"], unique = true), Index(value = ["localDate"])],
)
data class ReminderEventEntity(
    @PrimaryKey val id: String,
    val idempotencyKey: String,
    val localDate: String,
    val triggerType: String,
    val status: String,
    val scheduledAtEpochMillis: Long?,
    val sentAtEpochMillis: Long?,
)
