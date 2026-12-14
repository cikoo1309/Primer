package app.primer.data.repository

import app.primer.data.local.dao.AllTimeInsightsRow
import app.primer.data.local.dao.IntentionDao
import app.primer.data.local.dao.RangeInsightsRow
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

    fun observeAllTimeInsights(): Flow<AllTimeInsightsRow> =
        intentionDao.observeAllTimeInsights(DailyStatus.COMPLETED.name)

    fun observeRangeInsights(startDate: LocalDate, endDate: LocalDate): Flow<RangeInsightsRow> =
        intentionDao.observeRangeInsights(
            startDate = startDate.toString(),
            endDate = endDate.toString(),
            completedStatus = DailyStatus.COMPLETED.name,
            skippedStatus = DailyStatus.SKIPPED.name,
        )

    suspend fun getPlanOnce(date: LocalDate): TodayPlan {
        val key = date.toString()
        return TodayPlan(
            intention = intentionDao.getIntentionForDate(key),
            activities = intentionDao.getActivitiesForDate(key),
        )
    }

    suspend fun createRoutine(name: String, category: String? = null, activeDaysCsv: String? = null): RoutineEntity {
        val now = System.currentTimeMillis()
        val routine = RoutineEntity(
            id = UUID.randomUUID().toString(),
            name = name.trim(),
            category = category?.trim()?.ifBlank { null },
            activeDaysCsv = activeDaysCsv?.trim()?.ifBlank { null },
            createdAtEpochMillis = now,
        )
        routineDao.insertRoutine(routine)
        return routine
    }

    suspend fun getRoutinesOnce(): List<RoutineEntity> = routineDao.getRoutines()

    suspend fun renameRoutine(routine: RoutineEntity, name: String, category: String? = routine.category, activeDaysCsv: String? = routine.activeDaysCsv) {
        routineDao.updateRoutine(
            routine.copy(
                name = name.trim(),
                category = category?.trim()?.ifBlank { null },
                activeDaysCsv = activeDaysCsv?.trim()?.ifBlank { null },
            ),
        )
    }

    suspend fun setRoutineActive(routine: RoutineEntity, active: Boolean) {
        routineDao.updateRoutine(routine.copy(isActive = active))
    }

    suspend fun deleteRoutine(routine: RoutineEntity) {
        routineDao.deleteRoutine(routine)
    }

    suspend fun addStep(
        routineId: String,
        title: String,
        isFirstAction: Boolean,
        preferredLocalTime: String? = null,
        durationMinutes: Int? = null,
    ) {
        val existing = routineDao.getSteps(routineId)
        val position = (existing.maxOfOrNull { it.position } ?: -1) + 1
        val step = RoutineStepEntity(
            id = UUID.randomUUID().toString(),
            routineId = routineId,
            title = title.trim(),
            position = position,
            isFirstAction = false,
            preferredLocalTime = normalizeLocalTimeInput(preferredLocalTime),
            durationMinutes = durationMinutes?.takeIf { it > 0 },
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
        val remaining = routineDao.getSteps(routineId).sortedBy { it.position }
        if (remaining.isEmpty()) return
        routineDao.reindexSteps(routineId, remaining.map { it.id })
        if (step.isFirstAction) {
            routineDao.setFirstAction(routineId, remaining.first().id)
        }
    }

    suspend fun setFirstAction(routineId: String, stepId: String) {
        routineDao.setFirstAction(routineId, stepId)
    }

    suspend fun renameStep(step: RoutineStepEntity, title: String) {
        val trimmed = title.trim()
        if (trimmed.isEmpty()) return
        routineDao.updateStep(step.copy(title = trimmed))
    }

    suspend fun updateStepDetails(
        step: RoutineStepEntity,
        title: String,
        preferredLocalTime: String?,
        durationMinutes: Int?,
    ) {
        val trimmed = title.trim()
        if (trimmed.isEmpty()) return
        routineDao.updateStep(
            step.copy(
                title = trimmed,
                preferredLocalTime = app.primer.data.repository.normalizeLocalTimeInput(preferredLocalTime),
                durationMinutes = durationMinutes?.takeIf { it > 0 },
            ),
        )
    }

    suspend fun moveStep(routineId: String, stepId: String, delta: Int) {
        val steps = routineDao.getSteps(routineId).sortedBy { it.position }.toMutableList()
        val index = steps.indexOfFirst { it.id == stepId }
        val target = index + delta
        if (index < 0 || target !in steps.indices) return
        val moved = steps.removeAt(index)
        steps.add(target, moved)
        routineDao.reindexSteps(routineId, steps.map { it.id })
    }

    suspend fun saveIntentionForDateFromRoutine(targetDate: LocalDate, routineId: String, note: String) {
        val key = targetDate.toString()
        val now = System.currentTimeMillis()
        val steps = routineDao.getSteps(routineId).sortedBy { it.position }
        val cleanedNote = note.trim().ifBlank { null }
        if (steps.isEmpty() && cleanedNote == null) return
        val intention = IntentionEntity(
            id = UUID.randomUUID().toString(),
            targetLocalDate = key,
            note = cleanedNote,
            createdAtEpochMillis = now,
            updatedAtEpochMillis = now,
        )
        val activities = steps.mapIndexed { index, step ->
            DailyActivityEntity(
                id = UUID.randomUUID().toString(),
                intentionId = intention.id,
                routineStepId = step.id,
                scheduledLocalDate = key,
                titleSnapshot = step.title,
                status = DailyStatus.PENDING.name,
                position = index,
                isFirstAction = step.isFirstAction,
                scheduledLocalTime = step.preferredLocalTime,
                durationMinutes = step.durationMinutes,
                createdAtEpochMillis = now,
                completedAtEpochMillis = null,
            )
        }
        intentionDao.replacePlanForDate(intention, activities)
    }

    suspend fun saveTomorrowIntentionFromRoutine(targetDate: LocalDate, routineId: String, note: String) {
        saveIntentionForDateFromRoutine(targetDate, routineId, note)
    }

    suspend fun saveIntentionForDate(targetDate: LocalDate, note: String, titles: List<String>, firstActionIndex: Int = 0) {
        val key = targetDate.toString()
        val now = System.currentTimeMillis()
        val cleanedTitles = titles.map { it.trim() }.filter { it.isNotEmpty() }
        val cleanedNote = note.trim().ifBlank { null }
        if (cleanedTitles.isEmpty() && cleanedNote == null) return
        val intention = IntentionEntity(
            id = UUID.randomUUID().toString(),
            targetLocalDate = key,
            note = cleanedNote,
            createdAtEpochMillis = now,
            updatedAtEpochMillis = now,
        )
        val safeFirst = when {
            cleanedTitles.isEmpty() -> -1
            firstActionIndex in cleanedTitles.indices -> firstActionIndex
            else -> 0
        }
        val activities = cleanedTitles.mapIndexed { index, title ->
            DailyActivityEntity(
                id = UUID.randomUUID().toString(),
                intentionId = intention.id,
                routineStepId = null,
                scheduledLocalDate = key,
                titleSnapshot = title,
                status = DailyStatus.PENDING.name,
                position = index,
                isFirstAction = index == safeFirst,
                createdAtEpochMillis = now,
                completedAtEpochMillis = null,
            )
        }
        intentionDao.replacePlanForDate(intention, activities)
    }

    suspend fun saveTomorrowIntention(targetDate: LocalDate, note: String, titles: List<String>, firstActionIndex: Int = 0) {
        saveIntentionForDate(targetDate, note, titles, firstActionIndex)
    }

    suspend fun addActivityForDate(date: LocalDate, title: String, isFirstAction: Boolean = false) {
        val key = date.toString()
        val now = System.currentTimeMillis()
        val position = intentionDao.maxPositionForDate(key) + 1
        val existing = intentionDao.getActivitiesForDate(key)
        val shouldBeFirst = isFirstAction || existing.none { it.isFirstAction }
        if (shouldBeFirst && existing.isNotEmpty()) {
            intentionDao.updateActivities(existing.map { it.copy(isFirstAction = false) })
        }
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
                    isFirstAction = shouldBeFirst,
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
        val remaining = intentionDao.getActivitiesForDate(activity.scheduledLocalDate)
            .sortedBy { it.position }
            .mapIndexed { index, item -> item.copy(position = index) }
        if (remaining.isEmpty()) return
        val hasFirst = remaining.any { it.isFirstAction }
        val normalized = if (hasFirst) remaining else remaining.mapIndexed { i, item -> item.copy(isFirstAction = i == 0) }
        intentionDao.updateActivities(normalized)
    }

    suspend fun setFirstActivity(activity: DailyActivityEntity) {
        val items = intentionDao.getActivitiesForDate(activity.scheduledLocalDate)
        if (items.isEmpty()) return
        intentionDao.updateActivities(items.map { it.copy(isFirstAction = it.id == activity.id) })
    }

    suspend fun renameActivity(activity: DailyActivityEntity, title: String) {
        val trimmed = title.trim()
        if (trimmed.isEmpty()) return
        intentionDao.updateActivity(activity.copy(titleSnapshot = trimmed))
    }

    suspend fun updateActivityDetails(
        activity: DailyActivityEntity,
        title: String,
        scheduledLocalTime: String?,
        durationMinutes: Int?,
    ) {
        val trimmed = title.trim()
        if (trimmed.isEmpty()) return
        intentionDao.updateActivity(
            activity.copy(
                titleSnapshot = trimmed,
                scheduledLocalTime = normalizeLocalTimeInput(scheduledLocalTime),
                durationMinutes = durationMinutes?.takeIf { it > 0 },
            ),
        )
    }

    suspend fun moveActivity(activity: DailyActivityEntity, delta: Int) {
        val items = intentionDao.getActivitiesForDate(activity.scheduledLocalDate).sortedBy { it.position }.toMutableList()
        val index = items.indexOfFirst { it.id == activity.id }
        val target = index + delta
        if (index < 0 || target !in items.indices) return
        val moved = items.removeAt(index)
        items.add(target, moved)
        intentionDao.updateActivities(items.mapIndexed { i, item -> item.copy(position = i) })
    }

    suspend fun restoreActivity(activity: DailyActivityEntity) {
        val existing = intentionDao.getActivitiesForDate(activity.scheduledLocalDate)
        val position = (existing.maxOfOrNull { it.position } ?: -1) + 1
        val makeFirst = activity.isFirstAction || existing.isEmpty()
        if (makeFirst && existing.isNotEmpty()) {
            intentionDao.updateActivities(existing.map { it.copy(isFirstAction = false) })
        }
        intentionDao.insertActivities(listOf(activity.copy(position = position, isFirstAction = makeFirst)))
    }

    suspend fun getSteps(routineId: String): List<RoutineStepEntity> = routineDao.getSteps(routineId)

    suspend fun clearPlanForDate(date: LocalDate) {
        val key = date.toString()
        intentionDao.deleteActivitiesForDate(key)
        intentionDao.deleteIntentionForDate(key)
    }

    suspend fun clearAllLocalData() {
        intentionDao.deleteAllActivities()
        intentionDao.deleteAllIntentions()
        routineDao.deleteAllSteps()
        routineDao.deleteAllRoutines()
    }
}
