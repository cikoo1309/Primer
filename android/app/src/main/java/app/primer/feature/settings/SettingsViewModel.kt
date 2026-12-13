package app.primer.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import app.primer.data.preferences.ReminderPreferences
import app.primer.data.preferences.UserPreferencesRepository
import app.primer.data.repository.PrimerRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val preferencesRepository: UserPreferencesRepository,
    private val primerRepository: PrimerRepository,
) : ViewModel() {
    val reminderPreferences: StateFlow<ReminderPreferences?> = preferencesRepository.reminderPreferences.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = null,
    )

    fun setWakeWindow(startHour: Int, startMinute: Int, endHour: Int, endMinute: Int) {
        viewModelScope.launch { preferencesRepository.setWakeWindow(startHour, startMinute, endHour, endMinute) }
    }

    fun setRemindersEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setRemindersEnabled(enabled) }
    }

    fun setSoundUri(uri: String?) {
        viewModelScope.launch { preferencesRepository.setSoundUri(uri) }
    }

    fun setFollowUpsEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setFollowUpsEnabled(enabled) }
    }

    fun setSmartWakeEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setSmartWakeEnabled(enabled) }
    }

    fun clearLocalData() {
        viewModelScope.launch {
            primerRepository.clearAllLocalData()
            preferencesRepository.clearAll()
        }
    }

    companion object {
        fun factory(
            preferencesRepository: UserPreferencesRepository,
            primerRepository: PrimerRepository,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                require(modelClass.isAssignableFrom(SettingsViewModel::class.java)) {
                    "Unknown ViewModel class: ${modelClass.name}"
                }
                return SettingsViewModel(preferencesRepository, primerRepository) as T
            }
        }
    }
}
