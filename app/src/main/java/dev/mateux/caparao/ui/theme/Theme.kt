package dev.mateux.caparao.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.State
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import dev.mateux.caparao.model.BrewMode

val LocalEnergyHues = staticCompositionLocalOf { energyHues(Palette.BRAND, dark = false) }

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    MaterialExpressiveTheme(
        colorScheme = colorScheme(Palette.BRAND, dark),
        motionScheme = MotionScheme.expressive(),
        shapes = AppShapes,
        typography = AppTypography,
    ) {
        CompositionLocalProvider(LocalEnergyHues provides energyHues(Palette.BRAND, dark), content = content)
    }
}

@Composable
fun ModeTheme(mode: BrewMode?, content: @Composable () -> Unit) {
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }
    val palette = if (entered) mode.palette() else Palette.BRAND
    val dark = isSystemInDarkTheme()
    val spec: AnimationSpec<Color> = if (animationsOff()) snap() else Motion.standard(Motion.MEDIUM_4)
    val target = colorScheme(palette, dark)
    val scheme = target.animated(spec)
    val hues = energyHues(palette, dark)
    val first = animateColorAsState(hues.first, spec, label = "hue-1")
    val second = animateColorAsState(hues.second, spec, label = "hue-2")
    val third = animateColorAsState(hues.third, spec, label = "hue-3")
    val liquid = animateColorAsState(hues.liquid, spec, label = "liquid")
    val grayscale = LocalChromeExperiment.current?.grayscale?.collectAsState()?.value == true && mode != null
    MaterialTheme(colorScheme = if (grayscale) scheme.grayscaleChrome() else scheme, shapes = AppShapes, typography = AppTypography) {
        CompositionLocalProvider(
            LocalEnergyHues provides EnergyHues(first.value, second.value, third.value, liquid.value),
            LocalAccentScheme provides scheme.takeIf { grayscale },
            content = content,
        )
    }
}

@Composable
private fun ColorScheme.animated(spec: AnimationSpec<Color>): ColorScheme {
    @Composable
    fun Color.shift(): State<Color> = animateColorAsState(this, spec, label = "scheme")
    val primary = primary.shift()
    val onPrimary = onPrimary.shift()
    val primaryContainer = primaryContainer.shift()
    val onPrimaryContainer = onPrimaryContainer.shift()
    val secondary = secondary.shift()
    val secondaryContainer = secondaryContainer.shift()
    val onSecondaryContainer = onSecondaryContainer.shift()
    val tertiary = tertiary.shift()
    val tertiaryContainer = tertiaryContainer.shift()
    val onTertiaryContainer = onTertiaryContainer.shift()
    val surface = surface.shift()
    val onSurface = onSurface.shift()
    val onSurfaceVariant = onSurfaceVariant.shift()
    val lowest = surfaceContainerLowest.shift()
    val low = surfaceContainerLow.shift()
    val container = surfaceContainer.shift()
    val high = surfaceContainerHigh.shift()
    val highest = surfaceContainerHighest.shift()
    val outline = outline.shift()
    val outlineVariant = outlineVariant.shift()
    return copy(
        primary = primary.value,
        onPrimary = onPrimary.value,
        primaryContainer = primaryContainer.value,
        onPrimaryContainer = onPrimaryContainer.value,
        inversePrimary = primaryContainer.value,
        surfaceTint = primary.value,
        secondary = secondary.value,
        secondaryContainer = secondaryContainer.value,
        onSecondaryContainer = onSecondaryContainer.value,
        tertiary = tertiary.value,
        tertiaryContainer = tertiaryContainer.value,
        onTertiaryContainer = onTertiaryContainer.value,
        background = surface.value,
        surface = surface.value,
        surfaceBright = surface.value,
        onSurface = onSurface.value,
        onBackground = onSurface.value,
        onSurfaceVariant = onSurfaceVariant.value,
        surfaceVariant = highest.value,
        surfaceContainerLowest = lowest.value,
        surfaceContainerLow = low.value,
        surfaceContainer = container.value,
        surfaceContainerHigh = high.value,
        surfaceContainerHighest = highest.value,
        outline = outline.value,
        outlineVariant = outlineVariant.value,
    )
}
