package app.primer.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val PrimerLightColorScheme = lightColorScheme(
    primary = PrimerPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCE6DD),
    onPrimaryContainer = Color(0xFF1F3324),
    secondary = Color(0xFF6E7A70),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE1E8E2),
    onSecondaryContainer = Color(0xFF232B25),
    tertiary = PrimerSuccess,
    onTertiary = Color.White,
    background = PrimerBackgroundLight,
    onBackground = PrimerTextPrimary,
    surface = PrimerSurfaceLight,
    onSurface = PrimerTextPrimary,
    surfaceVariant = Color(0xFFE7E9E2),
    onSurfaceVariant = PrimerTextSecondary,
    error = Color(0xFFB3261E),
    onError = Color.White,
    // >= 3:1 against the light background for component boundaries (WCAG 1.4.11).
    outline = Color(0xFF858D87),
)

private val PrimerDarkColorScheme = darkColorScheme(
    primary = Color(0xFF9CB8A1),
    onPrimary = Color(0xFF1F3324),
    primaryContainer = Color(0xFF3A5240),
    onPrimaryContainer = Color(0xFFDCE6DD),
    secondary = Color(0xFFB6C2B8),
    onSecondary = Color(0xFF222B25),
    secondaryContainer = Color(0xFF3A433C),
    onSecondaryContainer = Color(0xFFDCE6DD),
    tertiary = Color(0xFF8FD0A6),
    onTertiary = Color(0xFF0B2A16),
    background = PrimerBackgroundDark,
    onBackground = Color(0xFFE6EAE5),
    surface = PrimerSurfaceDark,
    onSurface = Color(0xFFE6EAE5),
    surfaceVariant = Color(0xFF2C3530),
    onSurfaceVariant = Color(0xFFA9B2AB),
    error = Color(0xFFF2B8B5),
    onError = Color(0xFF601410),
    // >= 3:1 against dark surfaces for component boundaries (WCAG 1.4.11).
    outline = Color(0xFF6E7A70),
)

@Composable
fun PrimerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) PrimerDarkColorScheme else PrimerLightColorScheme,
        typography = PrimerTypography,
        content = content,
    )
}
