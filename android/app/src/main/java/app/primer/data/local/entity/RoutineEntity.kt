package app.primer.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "routines")
data class RoutineEntity(
    @PrimaryKey val id: String,
    val name: String,
    val category: String? = null,
    val activeDaysCsv: String? = null,
    val isActive: Boolean = true,
    val createdAtEpochMillis: Long,
    val isArchived: Boolean = false,
)
