package app.primer.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface RoutineDao {
    @Query("SELECT * FROM routines ORDER BY name ASC")
    fun observeAll(): Flow<List<RoutineEntity>>

    @Upsert
    suspend fun upsert(routine: RoutineEntity)

    @Delete
    suspend fun delete(routine: RoutineEntity)
}
