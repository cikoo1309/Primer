package app.primer.feature.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import app.primer.data.local.entity.DailyActivityEntity
import app.primer.data.preferences.UserPreferencesRepository
import app.primer.data.preferences.WakeWindowPreferences
import app.primer.data.repository.DailyStatus
import app.primer.data.repository.PrimerRepository
import app.primer.data.repository.TodayPlan
import app.primer.data.repository.nextActionableActivity
import app.primer.data.rust.RustCoreGateway
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime

data class TodayUiState(
    val date: LocalDate = LocalDate.now(),
    val plan: TodayPlan? = null,
    val progressPercent: Double = 0.0,
    val completedCount: Int = 0,
    val totalCount: Int = 0,
    val nextActivityTitle: String? = null,
    val recoveryActivityId: String? = null,
    val recoveryActivityTitle: String? = null,
)

class TodayViewModel(
    private val repository: PrimerRepository,
    private val rustCoreGateway: RustCoreGateway,
    private val preferencesRepository: UserPreferencesRepository,
) : ViewModel() {
    private var lastDeleted: DailyActivityEntity? = null
    private val currentDate = MutableStateFlow(LocalDate.now())

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<TodayUiState> = currentDate
        .flatMapLatest { date ->
            combine(
                repository.observeTodayPlan(date),
                preferencesRepository.reminderPreferences,
            ) { plan, preferences ->
                date.toUiState(plan, preferences.wakeWindow)
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TodayUiState())

    private fun LocalDate.toUiState(plan: TodayPlan, wakeWindow: WakeWindowPreferences): TodayUiState {
        val activities = plan.activities
        val completed = activities.count { it.status == DailyStatus.COMPLETED.name }
        // Skipped tetap aktivitas aktif (bukan completed) sesuai semantik Rust/core.
        val totalActive = activities.size
        val progress = rustCoreGateway.calculateDailyProgress(
            completed = completed.toUInt(),
            total = totalActive.toUInt(),
        )
        val next = nextActionableActivity(activities)?.titleSnapshot
        val nowMinutesOfDay = LocalTime.now().let { it.hour * 60 + it.minute }
        val fallbackThreshold = wakeWindow.endHour * 60 + wakeWindow.endMinute
        val recovery = recoverySuggestion(activities, nowMinutesOfDay, fallbackThreshold)
        return TodayUiState(
            date = this,
            plan = plan,
            progressPercent = progress,
            completedCount = completed,
            totalCount = totalActive,
            nextActivityTitle = next,
            recoveryActivityId = recovery?.id,
            recoveryActivityTitle = recovery?.titleSnapshot,
        )
    }

    /** Re-evaluates the local date after returning to the app so a rollover past midnight is picked up. */
    fun refreshDate() {
        currentDate.value = LocalDate.now()
    }

    fun addQuickActivity(title: String) {
        val trimmed = title.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch { repository.addActivityForDate(currentDate.value, trimmed) }
    }

    fun setStatus(activity: DailyActivityEntity, status: DailyStatus) {
        viewModelScope.launch { repository.updateActivityStatus(activity, status) }
    }

    fun delete(activity: DailyActivityEntity) {
        lastDeleted = activity
        viewModelScope.launch { repository.deleteActivity(activity) }
    }

    fun undoDelete() {
        val item = lastDeleted ?: return
        viewModelScope.launch {
            repository.restoreActivity(item)
            lastDeleted = null
        }
    }

    fun rename(activity: DailyActivityEntity, title: String) {
        viewModelScope.launch { repository.renameActivity(activity, title) }
    }

    fun updateDetails(activity: DailyActivityEntity, title: String, time: String, duration: String) {
        val minutes = duration.trim().toIntOrNull()
        viewModelScope.launch { repository.updateActivityDetails(activity, title, time, minutes) }
    }

    fun move(activity: DailyActivityEntity, delta: Int) {
        viewModelScope.launch { repository.moveActivity(activity, delta) }
    }

    fun setFirstAction(activity: DailyActivityEntity) {
        viewModelScope.launch { repository.setFirstActivity(activity) }
    }

    companion object {
        fun factory(
            repository: PrimerRepository,
            rustCoreGateway: RustCoreGateway,
            preferencesRepository: UserPreferencesRepository,
        ): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    require(modelClass.isAssignableFrom(TodayViewModel::class.java)) {
                        "Unknown ViewModel class: ${modelClass.name}"
                    }
                    return TodayViewModel(repository, rustCoreGateway, preferencesRepository) as T
                }
            }
    }
}
