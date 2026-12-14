package app.primer.feature.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import app.primer.data.preferences.UserPreferencesRepository
import app.primer.data.repository.PrimerRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class OnboardingViewModel(
    private val preferencesRepository: UserPreferencesRepository,
    private val primerRepository: PrimerRepository,
) : ViewModel() {
    val onboardingCompleted: StateFlow<Boolean?> = preferencesRepository.onboardingCompleted.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = null,
    )

    val reminderPreferences = preferencesRepository.reminderPreferences.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = null,
    )

    fun saveWakeWindow(startHour: Int, startMinute: Int, endHour: Int, endMinute: Int) {
        viewModelScope.launch {
            preferencesRepository.setWakeWindow(startHour, startMinute, endHour, endMinute)
        }
    }

    fun setRemindersEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setRemindersEnabled(enabled)
        }
    }

    fun createStarterRoutine() {
        viewModelScope.launch {
            val routines = primerRepository.getRoutinesOnce()
            if (routines.isNotEmpty()) return@launch
            val routine = primerRepository.createRoutine("Morning routine")
            primerRepository.addStep(routine.id, "Bangun & minum air", isFirstAction = true)
            primerRepository.addStep(routine.id, "Mandi & siap-siap", isFirstAction = false)
            primerRepository.addStep(routine.id, "Sarapan", isFirstAction = false)
        }
    }

    fun completeOnboarding() {
        viewModelScope.launch {
            preferencesRepository.setOnboardingCompleted(true)
        }
    }

    companion object {
        fun factory(
            preferencesRepository: UserPreferencesRepository,
            primerRepository: PrimerRepository,
        ): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    require(modelClass.isAssignableFrom(OnboardingViewModel::class.java)) {
                        "Unknown ViewModel class: ${modelClass.name}"
                    }
                    return OnboardingViewModel(preferencesRepository, primerRepository) as T
                }
            }
    }
}
