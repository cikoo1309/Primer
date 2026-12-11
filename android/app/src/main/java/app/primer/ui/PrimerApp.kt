package app.primer.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.primer.data.preferences.UserPreferencesRepository
import app.primer.data.repository.PrimerRepository
import app.primer.data.rust.RustCoreGateway
import app.primer.feature.onboarding.OnboardingScreen
import app.primer.feature.onboarding.OnboardingViewModel
import app.primer.navigation.PrimerMainScaffold
import app.primer.ui.components.LoadingScreen

@Composable
fun PrimerApp(
    onboardingViewModel: OnboardingViewModel,
    repository: PrimerRepository,
    rustCoreGateway: RustCoreGateway,
    userPreferencesRepository: UserPreferencesRepository,
) {
    val onboardingCompleted by onboardingViewModel.onboardingCompleted.collectAsStateWithLifecycle()

    when (onboardingCompleted) {
        null -> LoadingScreen()
        false -> OnboardingScreen(
            onSaveWakeWindow = onboardingViewModel::saveWakeWindow,
            onCreateStarterRoutine = onboardingViewModel::createStarterRoutine,
            onFinish = onboardingViewModel::completeOnboarding,
        )
        true -> PrimerMainScaffold(
            repository = repository,
            rustCoreGateway = rustCoreGateway,
            userPreferencesRepository = userPreferencesRepository,
        )
    }
}
