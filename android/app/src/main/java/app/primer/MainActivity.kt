package app.primer

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import app.primer.feature.onboarding.OnboardingViewModel
import app.primer.ui.PrimerApp
import app.primer.ui.theme.PrimerTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val container = (application as PrimerApplication).container
        val userPreferencesRepository = container.userPreferencesRepository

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
