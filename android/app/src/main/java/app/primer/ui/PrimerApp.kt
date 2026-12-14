package app.primer.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.primer.data.preferences.UserPreferencesRepository
import app.primer.data.repository.PrimerRepository
import app.primer.data.rust.RustCoreGateway
import app.primer.feature.onboarding.OnboardingScreen
import app.primer.feature.onboarding.OnboardingViewModel
import app.primer.navigation.PrimerMainScaffold
import app.primer.notification.ReminderChannels
import app.primer.notification.ReminderScheduler
import app.primer.ui.components.LoadingScreen
import kotlinx.coroutines.launch

@Composable
fun PrimerApp(
    onboardingViewModel: OnboardingViewModel,
    repository: PrimerRepository,
    rustCoreGateway: RustCoreGateway,
    userPreferencesRepository: UserPreferencesRepository,
) {
    val onboardingCompleted by onboardingViewModel.onboardingCompleted.collectAsStateWithLifecycle()
    val onboardingPrefs by onboardingViewModel.reminderPreferences.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    when (onboardingCompleted) {
        null -> LoadingScreen()
        false -> OnboardingScreen(
            remindersEnabled = onboardingPrefs?.remindersEnabled == true,
            onSaveWakeWindow = onboardingViewModel::saveWakeWindow,
            onCreateStarterRoutine = onboardingViewModel::createStarterRoutine,
            onEnableReminders = {
                onboardingViewModel.setRemindersEnabled(true)
                scope.launch {
                    val prefs = userPreferencesRepository.reminderPreferencesOnce()
                    ReminderChannels.ensureCreated(context, prefs.soundUri)
                    ReminderScheduler.scheduleMorning(context, prefs.wakeWindow, true)
                }
            },
            onFinish = onboardingViewModel::completeOnboarding,
        )
        true -> PrimerMainScaffold(
            repository = repository,
            rustCoreGateway = rustCoreGateway,
            userPreferencesRepository = userPreferencesRepository,
        )
    }
}
