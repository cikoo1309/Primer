package app.primer.feature.insights

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import app.primer.data.repository.PrimerRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate

const val INSIGHTS_WINDOW_DAYS = 7

data class InsightsUiState(
    val totalCompleted: Int = 0,
    val daysWithCompletion: Int = 0,
    val windowDays: Int = INSIGHTS_WINDOW_DAYS,
    val windowTotal: Int = 0,
    val windowCompleted: Int = 0,
    val windowSkipped: Int = 0,
) {
    val windowRatePercent: Int? = InsightsSummary.completionRatePercent(windowCompleted, windowTotal)
    val hasAnyData: Boolean = totalCompleted > 0 || windowTotal > 0
}

class InsightsViewModel(
    private val repository: PrimerRepository,
) : ViewModel() {
    private val today = MutableStateFlow(LocalDate.now())

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<InsightsUiState> = today
        .flatMapLatest { endDate ->
            val startDate = endDate.minusDays((INSIGHTS_WINDOW_DAYS - 1).toLong())
            combine(
                repository.observeAllTimeInsights(),
                repository.observeRangeInsights(startDate, endDate),
            ) { allTime, range ->
                InsightsUiState(
                    totalCompleted = allTime.completedCount,
                    daysWithCompletion = allTime.daysWithCompletion,
                    windowDays = INSIGHTS_WINDOW_DAYS,
                    windowTotal = range.totalCount,
                    windowCompleted = range.completedCount,
                    windowSkipped = range.skippedCount,
                )
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), InsightsUiState())

    /** Re-evaluates the window's end date after returning to the app so a midnight rollover is picked up. */
    fun refreshDate() {
        today.value = LocalDate.now()
    }

    companion object {
        fun factory(repository: PrimerRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    require(modelClass.isAssignableFrom(InsightsViewModel::class.java)) {
                        "Unknown ViewModel class: ${modelClass.name}"
                    }
                    return InsightsViewModel(repository) as T
                }
            }
    }
}
