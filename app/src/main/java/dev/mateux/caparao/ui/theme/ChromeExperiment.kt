package dev.mateux.caparao.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.coroutines.flow.StateFlow

class ChromeExperiment(val grayscale: StateFlow<Boolean>, val setGrayscale: (Boolean) -> Unit)

val LocalChromeExperiment = staticCompositionLocalOf<ChromeExperiment?> { null }

val LocalAccentScheme = staticCompositionLocalOf<ColorScheme?> { null }

@Composable
fun accentScheme(): ColorScheme = LocalAccentScheme.current ?: MaterialTheme.colorScheme

fun ColorScheme.grayscaleChrome(): ColorScheme = copy(
    primary = onSurfaceVariant,
    onPrimary = surface,
    primaryContainer = surfaceContainerHighest,
    onPrimaryContainer = onSurface,
    inversePrimary = outline,
    secondary = onSurfaceVariant,
    onSecondary = surface,
    secondaryContainer = surfaceContainerHigh,
    onSecondaryContainer = onSurface,
    tertiary = onSurfaceVariant,
    onTertiary = surface,
    tertiaryContainer = surfaceContainerHigh,
    onTertiaryContainer = onSurface,
    surfaceTint = onSurfaceVariant,
)
