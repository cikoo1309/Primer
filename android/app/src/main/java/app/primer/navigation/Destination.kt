package app.primer.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Settings
import androidx.compose.ui.graphics.vector.ImageVector

enum class Destination(
    val route: String,
    val label: String,
    val icon: ImageVector,
) {
    Today("today", "Today", Icons.Filled.Home),
    Plan("plan", "Plan", Icons.Filled.DateRange),
    Insights("insights", "Insights", Icons.Filled.Info),
    Settings("settings", "Settings", Icons.Filled.Settings),
}
