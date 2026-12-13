package app.primer

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import app.primer.feature.onboarding.OnboardingViewModel
import app.primer.notification.ReminderChannels
import app.primer.notification.ReminderScheduler
import app.primer.notification.WakeDetection
import app.primer.notification.WakeSignal
import app.primer.ui.PrimerApp
import app.primer.ui.theme.PrimerTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val container = (application as PrimerApplication).container
        val userPreferencesRepository = container.userPreferencesRepository
        lifecycleScope.launch {
            val prefs = userPreferencesRepository.reminderPreferencesOnce()
            ReminderChannels.ensureCreated(this@MainActivity, prefs.soundUri)
            ReminderScheduler.scheduleMorning(this@MainActivity, prefs.wakeWindow, prefs.remindersEnabled)
            // Rekonsiliasi Usage Events: tangkap sinyal interaktif yang terlewat saat
            // proses sebelumnya tidak hidup. Fallback terjadwal tetap independen.
            WakeDetection.triggerSmartWakeEvaluation(this@MainActivity, WakeSignal.PROCESS_START)
        }

        setContent {
            PrimerTheme {
                val onboardingViewModel: OnboardingViewModel = viewModel(
                    factory = OnboardingViewModel.factory(userPreferencesRepository, container.repository),
                )
                PrimerApp(
                    onboardingViewModel = onboardingViewModel,
                    repository = container.repository,
                    rustCoreGateway = container.rustCoreGateway,
                    userPreferencesRepository = userPreferencesRepository,
                )
            }
        }
    }
}
