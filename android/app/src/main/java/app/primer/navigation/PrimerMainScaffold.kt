package app.primer.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import app.primer.data.preferences.UserPreferencesRepository
import app.primer.data.repository.PrimerRepository
import app.primer.data.rust.RustCoreGateway
import app.primer.feature.insights.InsightsScreen
import app.primer.feature.insights.InsightsViewModel
import app.primer.feature.plan.PlanScreen
import app.primer.feature.plan.PlanViewModel
import app.primer.feature.settings.SettingsScreen
import app.primer.feature.settings.SettingsViewModel
import app.primer.feature.today.TodayScreen
import app.primer.feature.today.TodayViewModel

@Composable
fun PrimerMainScaffold(
    repository: PrimerRepository,
    rustCoreGateway: RustCoreGateway,
    userPreferencesRepository: UserPreferencesRepository,
) {
    val navController = rememberNavController()
    val currentBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = currentBackStackEntry?.destination?.route

    Scaffold(
        bottomBar = {
            NavigationBar {
                Destination.entries.forEach { destination ->
                    NavigationBarItem(
                        selected = currentRoute == destination.route,
                        onClick = {
                            navController.navigate(destination.route) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = {
                            Icon(
                                imageVector = destination.icon,
                                contentDescription = null,
                            )
                        },
                        label = { Text(destination.label) },
                    )
                }
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Destination.Today.route,
            modifier = Modifier.padding(innerPadding),
        ) {
            composable(Destination.Today.route) {
                val vm: TodayViewModel = viewModel(
                    factory = TodayViewModel.factory(repository, rustCoreGateway, userPreferencesRepository),
                )
                TodayScreen(viewModel = vm)
            }
            composable(Destination.Plan.route) {
                val vm: PlanViewModel = viewModel(factory = PlanViewModel.factory(repository))
                PlanScreen(viewModel = vm)
            }
            composable(Destination.Insights.route) {
                val vm: InsightsViewModel = viewModel(
                    factory = InsightsViewModel.factory(repository, userPreferencesRepository),
                )
                InsightsScreen(viewModel = vm)
            }
            composable(Destination.Settings.route) {
                val vm: SettingsViewModel = viewModel(
                    factory = SettingsViewModel.factory(
                        preferencesRepository = userPreferencesRepository,
                        primerRepository = repository,
                    ),
                )
                SettingsScreen(viewModel = vm)
            }
        }
    }
}
