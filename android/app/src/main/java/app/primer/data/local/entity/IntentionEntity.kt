package app.primer.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "intentions",
    indices = [Index(value = ["targetLocalDate"])],
)
data class IntentionEntity(
    @PrimaryKey val id: String,
    val targetLocalDate: String,
    val note: String?,
    val createdAtEpochMillis: Long,
    val updatedAtEpochMillis: Long,
)
