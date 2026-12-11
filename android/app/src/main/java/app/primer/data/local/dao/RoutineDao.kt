package app.primer.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import app.primer.data.local.entity.RoutineEntity
import app.primer.data.local.entity.RoutineStepEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface RoutineDao {
    @Query("SELECT * FROM routines WHERE isArchived = 0 ORDER BY createdAtEpochMillis DESC")
    fun observeRoutines(): Flow<List<RoutineEntity>>

    @Query("SELECT * FROM routines WHERE isArchived = 0 ORDER BY createdAtEpochMillis DESC")
    suspend fun getRoutines(): List<RoutineEntity>

    @Query("SELECT * FROM routine_steps WHERE routineId = :routineId ORDER BY position ASC")
    fun observeSteps(routineId: String): Flow<List<RoutineStepEntity>>

    @Query("SELECT * FROM routine_steps WHERE routineId = :routineId ORDER BY position ASC")
    suspend fun getSteps(routineId: String): List<RoutineStepEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRoutine(routine: RoutineEntity)

    @Update
    suspend fun updateRoutine(routine: RoutineEntity)

    @Delete
    suspend fun deleteRoutine(routine: RoutineEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStep(step: RoutineStepEntity)

    @Update
    suspend fun updateStep(step: RoutineStepEntity)

    @Update
    suspend fun updateSteps(steps: List<RoutineStepEntity>)

    @Query("DELETE FROM routine_steps WHERE id = :stepId")
    suspend fun deleteStep(stepId: String)

    @Query("DELETE FROM routine_steps WHERE routineId = :routineId")
    suspend fun deleteStepsForRoutine(routineId: String)

    @Query("UPDATE routine_steps SET isFirstAction = 0 WHERE routineId = :routineId")
    suspend fun clearFirstAction(routineId: String)

    @Query("UPDATE routine_steps SET isFirstAction = 1 WHERE id = :stepId")
    suspend fun markFirstAction(stepId: String)

    @Transaction
    suspend fun setFirstAction(routineId: String, stepId: String) {
        clearFirstAction(routineId)
        markFirstAction(stepId)
    }

    @Query("DELETE FROM routine_steps")
    suspend fun deleteAllSteps()

    @Query("DELETE FROM routines")
    suspend fun deleteAllRoutines()
}
