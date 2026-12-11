package app.primer.feature.plan

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import app.primer.data.local.entity.RoutineEntity
import app.primer.data.local.entity.RoutineStepEntity
import app.primer.data.repository.PrimerRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

class PlanViewModel(
    private val repository: PrimerRepository,
) : ViewModel() {
    val routines: StateFlow<List<RoutineEntity>> = repository.observeRoutines()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val selectedRoutineId = MutableStateFlow<String?>(null)
    val selectedRoutineIdState: StateFlow<String?> = selectedRoutineId

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val selectedRoutineSteps: StateFlow<List<RoutineStepEntity>> =
        selectedRoutineId.flatMapLatest { id ->
            if (id == null) flowOf(emptyList()) else repository.observeRoutineSteps(id)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val targetDate = MutableStateFlow(LocalDate.now().plusDays(1))
    val targetDateState: StateFlow<LocalDate> = targetDate

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val planForTargetDate = targetDate.flatMapLatest { date ->
        repository.observeTodayPlan(date)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val tomorrowPlan = planForTargetDate

    fun selectRoutine(routineId: String?) {
        selectedRoutineId.value = routineId
    }

    fun createRoutine(name: String, category: String = "", activeDaysCsv: String = "") {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch { repository.createRoutine(trimmed, category, activeDaysCsv) }
    }

    fun deleteRoutine(routine: RoutineEntity) {
        viewModelScope.launch {
            repository.deleteRoutine(routine)
            if (selectedRoutineId.value == routine.id) selectedRoutineId.value = null
        }
    }

    fun renameRoutine(routine: RoutineEntity, name: String, category: String? = routine.category, activeDaysCsv: String? = routine.activeDaysCsv) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch { repository.renameRoutine(routine, trimmed, category, activeDaysCsv) }
    }

    fun setRoutineActive(routine: RoutineEntity, active: Boolean) {
        viewModelScope.launch { repository.setRoutineActive(routine, active) }
    }

    fun addStep(routineId: String, title: String, isFirstAction: Boolean, preferredLocalTime: String = "", durationMinutes: String = "") {
        val trimmed = title.trim()
        if (trimmed.isEmpty()) return
        val duration = durationMinutes.trim().toIntOrNull()
        viewModelScope.launch { repository.addStep(routineId, trimmed, isFirstAction, preferredLocalTime, duration) }
    }

    fun deleteStep(step: RoutineStepEntity) {
        viewModelScope.launch { repository.deleteStep(step) }
    }

    fun setFirstAction(routineId: String, stepId: String) {
        viewModelScope.launch { repository.setFirstAction(routineId, stepId) }
    }

    fun renameStep(step: RoutineStepEntity, title: String) {
        viewModelScope.launch { repository.renameStep(step, title) }
    }

    fun updateStepDetails(step: RoutineStepEntity, title: String, preferredLocalTime: String, durationMinutes: String) {
        val duration = durationMinutes.trim().toIntOrNull()
        viewModelScope.launch { repository.updateStepDetails(step, title, preferredLocalTime, duration) }
    }

    fun moveStep(step: RoutineStepEntity, delta: Int) {
        viewModelScope.launch { repository.moveStep(step.routineId, step.id, delta) }
    }

    fun setTargetDate(date: LocalDate) { targetDate.value = date }

    fun saveIntention(note: String, titles: List<String>, firstActionIndex: Int = 0) {
        val cleaned = titles.map { it.trim() }.filter { it.isNotEmpty() }
        if (cleaned.isEmpty() && note.trim().isEmpty()) return
        val date = targetDate.value
        viewModelScope.launch {
            repository.saveIntentionForDate(date, note, cleaned, firstActionIndex)
        }
    }

    fun saveTomorrowIntention(note: String, titles: List<String>, firstActionIndex: Int = 0) {
        saveIntention(note, titles, firstActionIndex)
    }

    fun prefillFromSelectedRoutine(onPrefill: (List<String>) -> Unit) {
        val titles = selectedRoutineSteps.value.sortedBy { it.position }.map { it.title }
        if (titles.isNotEmpty()) onPrefill(titles)
    }

    fun saveFromRoutine(note: String) {
        val routineId = selectedRoutineId.value ?: return
        val date = targetDate.value
        viewModelScope.launch { repository.saveIntentionForDateFromRoutine(date, routineId, note) }
    }

    fun saveTomorrowFromRoutine(note: String) { saveFromRoutine(note) }

    fun clearPlanForTargetDate() {
        val date = targetDate.value
        viewModelScope.launch { repository.clearPlanForDate(date) }
    }

    companion object {
        fun factory(repository: PrimerRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    require(modelClass.isAssignableFrom(PlanViewModel::class.java)) {
                        "Unknown ViewModel class: ${modelClass.name}"
                    }
                    return PlanViewModel(repository) as T
                }
            }
    }
}
