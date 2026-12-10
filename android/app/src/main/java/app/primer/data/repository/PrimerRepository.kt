package app.primer.data.repository

import app.primer.data.local.dao.IntentionDao
import app.primer.data.local.dao.RoutineDao
import app.primer.data.local.entity.DailyActivityEntity
import app.primer.data.local.entity.IntentionEntity
import app.primer.data.local.entity.RoutineEntity
import app.primer.data.local.entity.RoutineStepEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.LocalDate
import java.util.UUID

enum class DailyStatus {
    PENDING,
    IN_PROGRESS,
    COMPLETED,
    SKIPPED;

    companion object {
        fun fromRaw(raw: String): DailyStatus = entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

data class TodayPlan(
    val intention: IntentionEntity?,
    val activities: List<DailyActivityEntity>,
)

data class RoutineWithSteps(
    val routine: RoutineEntity,
    val steps: List<RoutineStepEntity>,
)

class PrimerRepository(
    private val routineDao: RoutineDao,
    private val intentionDao: IntentionDao,
) {
    fun observeRoutines(): Flow<List<RoutineEntity>> = routineDao.observeRoutines()

    fun observeRoutineSteps(routineId: String): Flow<List<RoutineStepEntity>> =
        routineDao.observeSteps(routineId)

    fun observeTodayPlan(date: LocalDate): Flow<TodayPlan> {
        val key = date.toString()
        return combine(
            intentionDao.observeIntentionForDate(key),
            intentionDao.observeActivitiesForDate(key),
        ) { intention, activities ->
            TodayPlan(intention = intention, activities = activities)
        }
    }

    suspend fun createRoutine(name: String) {
        val now = System.currentTimeMillis()
        routineDao.insertRoutine(
            RoutineEntity(
                id = UUID.randomUUID().toString(),
                name = name.trim(),
                createdAtEpochMillis = now,
            ),
        )
    }

    suspend fun renameRoutine(routine: RoutineEntity, name: String) {
        routineDao.updateRoutine(routine.copy(name = name.trim()))
    }

    suspend fun deleteRoutine(routine: RoutineEntity) {
        routineDao.deleteRoutine(routine)
    }

    suspend fun addStep(routineId: String, title: String, isFirstAction: Boolean) {
        val existing = routineDao.getSteps(routineId)
        val position = (existing.maxOfOrNull { it.position } ?: -1) + 1
        val step = RoutineStepEntity(
            id = UUID.randomUUID().toString(),
            routineId = routineId,
            title = title.trim(),
            position = position,
            isFirstAction = false,
        )
        routineDao.insertStep(step)
        val shouldBeFirst = isFirstAction || existing.none { it.isFirstAction }
        if (shouldBeFirst) {
            routineDao.setFirstAction(routineId, step.id)
        }
    }

    suspend fun deleteStep(step: RoutineStepEntity) {
        val routineId = step.routineId
        routineDao.deleteStep(step.id)
        val remaining = routineDao.getSteps(routineId)
        if (step.isFirstAction && remaining.isNotEmpty()) {
            routineDao.setFirstAction(routineId, remaining.first().id)
        }
    }

    suspend fun setFirstAction(routineId: String, stepId: String) {
        routineDao.setFirstAction(routineId, stepId)
    }

    suspend fun saveTomorrowIntention(targetDate: LocalDate, note: String, titles: List<String>) {
        val key = targetDate.toString()
        val now = System.currentTimeMillis()
        val intention = IntentionEntity(
            id = UUID.randomUUID().toString(),
            targetLocalDate = key,
            note = note.trim().ifBlank { null },
            createdAtEpochMillis = now,
            updatedAtEpochMillis = now,
        )
        val activities = titles.mapIndexed { index, title ->
            DailyActivityEntity(
                id = UUID.randomUUID().toString(),
                intentionId = intention.id,
                routineStepId = null,
                scheduledLocalDate = key,
                titleSnapshot = title.trim(),
                status = DailyStatus.PENDING.name,
                position = index,
                createdAtEpochMillis = now,
                completedAtEpochMillis = null,
            )
        }
        intentionDao.replacePlanForDate(intention, activities)
    }

    suspend fun addActivityForDate(date: LocalDate, title: String) {
        val key = date.toString()
        val now = System.currentTimeMillis()
        val position = intentionDao.maxPositionForDate(key) + 1
        intentionDao.insertActivities(
            listOf(
                DailyActivityEntity(
                    id = UUID.randomUUID().toString(),
                    intentionId = intentionDao.getIntentionForDate(key)?.id,
                    routineStepId = null,
                    scheduledLocalDate = key,
                    titleSnapshot = title.trim(),
                    status = DailyStatus.PENDING.name,
                    position = position,
                    createdAtEpochMillis = now,
                    completedAtEpochMillis = null,
                ),
            ),
        )
    }

    suspend fun updateActivityStatus(activity: DailyActivityEntity, status: DailyStatus) {
        val completedAt = if (status == DailyStatus.COMPLETED) System.currentTimeMillis() else null
        intentionDao.updateActivity(activity.copy(status = status.name, completedAtEpochMillis = completedAt))
    }

    suspend fun deleteActivity(activity: DailyActivityEntity) {
        intentionDao.deleteActivity(activity.id)
    }

    suspend fun getSteps(routineId: String): List<RoutineStepEntity> = routineDao.getSteps(routineId)
}
