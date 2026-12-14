package app.primer.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

val Context.userPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "user_preferences",
)

data class WakeWindowPreferences(
    val startHour: Int = 5,
    val startMinute: Int = 0,
    val endHour: Int = 9,
    val endMinute: Int = 0,
)

data class ReminderPreferences(
    val remindersEnabled: Boolean = false,
    val wakeWindow: WakeWindowPreferences = WakeWindowPreferences(),
    val snoozeUntilEpochMillis: Long = 0L,
    val soundUri: String? = null,
    val followUpsEnabled: Boolean = false,
    val smartWakeEnabled: Boolean = false,
)

class UserPreferencesRepository(
    private val dataStore: DataStore<Preferences>,
) {
    val onboardingCompleted: Flow<Boolean> = dataStore.data.map { preferences ->
        preferences[KeyOnboardingCompleted] ?: false
    }

    val reminderPreferences: Flow<ReminderPreferences> = dataStore.data.map { it.toReminderPreferences() }

    suspend fun reminderPreferencesOnce(): ReminderPreferences = dataStore.data.first().toReminderPreferences()

    private fun Preferences.toReminderPreferences(): ReminderPreferences = ReminderPreferences(
        remindersEnabled = this[KeyRemindersEnabled] ?: false,
        wakeWindow = WakeWindowPreferences(
            startHour = this[KeyWakeStartHour] ?: 5,
            startMinute = this[KeyWakeStartMinute] ?: 0,
            endHour = this[KeyWakeEndHour] ?: 9,
            endMinute = this[KeyWakeEndMinute] ?: 0,
        ),
        snoozeUntilEpochMillis = this[KeySnoozeUntilEpochMillis] ?: 0L,
        soundUri = this[KeySoundUri],
        followUpsEnabled = this[KeyFollowUpsEnabled] ?: false,
        smartWakeEnabled = this[KeySmartWakeEnabled] ?: false,
    )

    suspend fun setOnboardingCompleted(completed: Boolean) {
        dataStore.edit { preferences ->
            preferences[KeyOnboardingCompleted] = completed
        }
    }

    suspend fun setWakeWindow(startHour: Int, startMinute: Int, endHour: Int, endMinute: Int) {
        dataStore.edit { preferences ->
            preferences[KeyWakeStartHour] = startHour.coerceIn(0, 23)
            preferences[KeyWakeStartMinute] = startMinute.coerceIn(0, 59)
            preferences[KeyWakeEndHour] = endHour.coerceIn(0, 23)
            preferences[KeyWakeEndMinute] = endMinute.coerceIn(0, 59)
        }
    }

    suspend fun setRemindersEnabled(enabled: Boolean) {
        dataStore.edit { preferences ->
            preferences[KeyRemindersEnabled] = enabled
        }
    }

    suspend fun setSnoozeUntil(epochMillis: Long) {
        dataStore.edit { preferences ->
            preferences[KeySnoozeUntilEpochMillis] = epochMillis
        }
    }

    suspend fun setSoundUri(uri: String?) {
        dataStore.edit { preferences ->
            if (uri == null) preferences.remove(KeySoundUri) else preferences[KeySoundUri] = uri
        }
    }

    suspend fun setFollowUpsEnabled(enabled: Boolean) {
        dataStore.edit { preferences -> preferences[KeyFollowUpsEnabled] = enabled }
    }

    suspend fun setSmartWakeEnabled(enabled: Boolean) {
        dataStore.edit { preferences -> preferences[KeySmartWakeEnabled] = enabled }
    }

    suspend fun clearAll() {
        dataStore.edit { it.clear() }
    }

    private companion object {
        val KeyOnboardingCompleted = booleanPreferencesKey("onboarding_completed")
        val KeyRemindersEnabled = booleanPreferencesKey("reminders_enabled")
        val KeyWakeStartHour = intPreferencesKey("wake_window_start_hour")
        val KeyWakeStartMinute = intPreferencesKey("wake_window_start_minute")
        val KeyWakeEndHour = intPreferencesKey("wake_window_end_hour")
        val KeyWakeEndMinute = intPreferencesKey("wake_window_end_minute")
        val KeySnoozeUntilEpochMillis = androidx.datastore.preferences.core.longPreferencesKey("snooze_until_epoch_millis")
        val KeySoundUri = androidx.datastore.preferences.core.stringPreferencesKey("reminder_sound_uri")
        val KeyFollowUpsEnabled = booleanPreferencesKey("reminder_follow_ups_enabled")
        val KeySmartWakeEnabled = booleanPreferencesKey("smart_wake_enabled")
    }
}
