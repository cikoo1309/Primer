package app.primer.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import app.primer.data.local.dao.IntentionDao
import app.primer.data.local.dao.ReminderDao
import app.primer.data.local.dao.RoutineDao
import app.primer.data.local.entity.DailyActivityEntity
import app.primer.data.local.entity.IntentionEntity
import app.primer.data.local.entity.ReminderEventEntity
import app.primer.data.local.entity.RoutineEntity
import app.primer.data.local.entity.RoutineStepEntity

@Database(
    entities = [
        RoutineEntity::class,
        RoutineStepEntity::class,
        IntentionEntity::class,
        DailyActivityEntity::class,
        ReminderEventEntity::class,
    ],
    version = 8,
    exportSchema = false,
)
abstract class PrimerDatabase : RoomDatabase() {
    abstract fun routineDao(): RoutineDao
    abstract fun intentionDao(): IntentionDao
    abstract fun reminderDao(): ReminderDao
}
