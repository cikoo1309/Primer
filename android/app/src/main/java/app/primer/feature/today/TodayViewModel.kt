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
    val nextActivityTitle: String? = null,
)

class TodayViewModel(
    private val repository: PrimerRepository,
    private val rustCoreGateway: RustCoreGateway,
) : ViewModel() {
    private var lastDeleted: DailyActivityEntity? = null
    val uiState: StateFlow<TodayUiState> = repository.observeTodayPlan(LocalDate.now())
        .map { plan ->
            val activities = plan.activities
            val completed = activities.count { it.status == DailyStatus.COMPLETED.name }
            // Skipped tetap aktivitas aktif (bukan completed) sesuai semantik Rust/core.
            val totalActive = activities.size
            val progress = rustCoreGateway.calculateDailyProgress(
                completed = completed.toUInt(),
                total = totalActive.toUInt(),
            )
            val next = activities.firstOrNull {
                val s = DailyStatus.fromRaw(it.status)
                s == DailyStatus.PENDING || s == DailyStatus.IN_PROGRESS
            }?.titleSnapshot
            TodayUiState(
                plan = plan,
                progressPercent = progress,
                completedCount = completed,
                totalCount = totalActive,
                nextActivityTitle = next,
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
