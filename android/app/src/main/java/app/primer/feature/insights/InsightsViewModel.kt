package app.primer.feature.insights

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import app.primer.data.preferences.UserPreferencesRepository
import app.primer.data.preferences.WeeklyReflection
import app.primer.data.repository.PrimerRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.temporal.IsoFields

const val INSIGHTS_WINDOW_DAYS = 7

/** ISO week-based key like "2026-W51"; stable across week boundaries for a given date. */
fun isoWeekKey(date: LocalDate): String {
    val weekBasedYear = date.get(IsoFields.WEEK_BASED_YEAR)
    val week = date.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR)
    return "%d-W%02d".format(weekBasedYear, week)
}

data class InsightsUiState(
    val totalCompleted: Int = 0,
    val daysWithCompletion: Int = 0,
    val windowDays: Int = INSIGHTS_WINDOW_DAYS,
    val windowTotal: Int = 0,
    val windowCompleted: Int = 0,
    val windowSkipped: Int = 0,
    val weekKey: String = isoWeekKey(LocalDate.now()),
    val reflection: WeeklyReflection = WeeklyReflection(weekKey = isoWeekKey(LocalDate.now())),
    val reflectionLoaded: Boolean = false,
) {
    val windowRatePercent: Int? = InsightsSummary.completionRatePercent(windowCompleted, windowTotal)
    val hasAnyData: Boolean = totalCompleted > 0 || windowTotal > 0
}

class InsightsViewModel(
    private val repository: PrimerRepository,
    private val preferencesRepository: UserPreferencesRepository,
) : ViewModel() {
    private val today = MutableStateFlow(LocalDate.now())

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<InsightsUiState> = today
        .flatMapLatest { endDate ->
            val startDate = endDate.minusDays((INSIGHTS_WINDOW_DAYS - 1).toLong())
            val weekKey = isoWeekKey(endDate)
            combine(
                repository.observeAllTimeInsights(),
                repository.observeRangeInsights(startDate, endDate),
                preferencesRepository.observeWeeklyReflection(weekKey),
            ) { allTime, range, reflection ->
                InsightsUiState(
                    totalCompleted = allTime.completedCount,
                    daysWithCompletion = allTime.daysWithCompletion,
                    windowDays = INSIGHTS_WINDOW_DAYS,
                    windowTotal = range.totalCount,
                    windowCompleted = range.completedCount,
                    windowSkipped = range.skippedCount,
                    weekKey = weekKey,
                    reflection = reflection,
                    reflectionLoaded = true,
                )
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), InsightsUiState())

    fun saveReflection(easiestToStart: String, adjustNextWeek: String, realistic: String?) {
        val weekKey = isoWeekKey(today.value)
        viewModelScope.launch {
            preferencesRepository.saveWeeklyReflection(weekKey, easiestToStart, adjustNextWeek, realistic)
        }
    }

    /** Re-evaluates the window's end date after returning to the app so a midnight rollover is picked up. */
    fun refreshDate() {
        today.value = LocalDate.now()
    }

    companion object {
        fun factory(
            repository: PrimerRepository,
            preferencesRepository: UserPreferencesRepository,
        ): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    require(modelClass.isAssignableFrom(InsightsViewModel::class.java)) {
                        "Unknown ViewModel class: ${modelClass.name}"
                    }
                    return InsightsViewModel(repository, preferencesRepository) as T
                }
            }
    }
}
