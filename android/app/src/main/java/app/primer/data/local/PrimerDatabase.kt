package app.primer.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [RoutineEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class PrimerDatabase : RoomDatabase() {
    abstract fun routineDao(): RoutineDao
}
