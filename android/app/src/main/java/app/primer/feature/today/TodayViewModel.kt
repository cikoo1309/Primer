package app.primer.feature.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import app.primer.data.local.entity.DailyActivityEntity
import app.primer.data.repository.DailyStatus
import app.primer.data.repository.PrimerRepository
import app.primer.data.repository.TodayPlan
import app.primer.data.rust.RustCoreGateway
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

data class TodayUiState(
    val plan: TodayPlan? = null,
    val progressPercent: Double = 0.0,
    val completedCount: Int = 0,
    val totalCount: Int = 0,
)

class TodayViewModel(
    private val repository: PrimerRepository,
    private val rustCoreGateway: RustCoreGateway,
) : ViewModel() {
    val uiState: StateFlow<TodayUiState> = repository.observeTodayPlan(LocalDate.now())
        .map { plan ->
            val activities = plan.activities
            val completed = activities.count { it.status == DailyStatus.COMPLETED.name }
            val total = activities.count { it.status != DailyStatus.SKIPPED.name }
            val progress = rustCoreGateway.calculateDailyProgress(
                completed = completed.toUInt(),
                total = total.toUInt(),
            )
            TodayUiState(
                plan = plan,
                progressPercent = progress,
                completedCount = completed,
                totalCount = activities.size,
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TodayUiState())

    fun addQuickActivity(title: String) {
        val trimmed = title.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch { repository.addActivityForDate(LocalDate.now(), trimmed) }
    }

    fun setStatus(activity: DailyActivityEntity, status: DailyStatus) {
        viewModelScope.launch { repository.updateActivityStatus(activity, status) }
    }

    fun delete(activity: DailyActivityEntity) {
        viewModelScope.launch { repository.deleteActivity(activity) }
    }

    companion object {
        fun factory(
            repository: PrimerRepository,
            rustCoreGateway: RustCoreGateway,
        ): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    require(modelClass.isAssignableFrom(TodayViewModel::class.java)) {
                        "Unknown ViewModel class: ${modelClass.name}"
                    }
                    return TodayViewModel(repository, rustCoreGateway) as T
                }
            }
    }
}
