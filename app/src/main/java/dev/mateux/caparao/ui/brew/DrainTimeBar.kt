package dev.mateux.caparao.ui.brew

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.mateux.caparao.R
import dev.mateux.caparao.brew.RatioBand
import dev.mateux.caparao.ui.components.RingColors
import dev.mateux.caparao.ui.components.label
import dev.mateux.caparao.ui.components.readableOn
import dev.mateux.caparao.ui.components.ringStroke
import dev.mateux.caparao.ui.format.Format
import dev.mateux.caparao.ui.theme.Motion
import dev.mateux.caparao.ui.theme.Spacing
import dev.mateux.caparao.ui.theme.animationsOff

/** The filter recipe's ideal drain-time range, shown only after the guided pours finish. */
@Composable
fun DrainTimeBar(state: BrewUiState, modifier: Modifier = Modifier) {
    val window = state.drainWindow ?: return
    val min = state.recipe?.targetMinMs ?: return
    val max = state.recipe?.targetMaxMs ?: return
    val domain = max + maxOf(max - min, 15_000L)
    val progress = (state.elapsedMs.toFloat() / domain).coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        progress,
        Motion.standardOrSnap(animationsOff(), 120),
        label = "drainTimeProgress",
    )
    val still = animationsOff()
    val pulse = remember { Animatable(1f) }
    var previousWindow by remember { mutableStateOf(window) }
    LaunchedEffect(window, still) {
        if (!still && previousWindow == BrewUiState.Window.BEFORE && window == BrewUiState.Window.INSIDE) {
            pulse.snapTo(1f)
            pulse.animateTo(1.14f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium))
            pulse.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium))
        }
        previousWindow = window
    }
    val colors = MaterialTheme.colorScheme
    val ring = drainTimeRingColors(colors, window, isSystemInDarkTheme())
    val status = when (window) {
        BrewUiState.Window.BEFORE -> stringResource(R.string.drain_time_ideal_range, Format.timer((min / 1000).toInt()), Format.timer((max / 1000).toInt()))
        BrewUiState.Window.INSIDE -> stringResource(R.string.drain_time_in_range)
        BrewUiState.Window.PAST -> stringResource(
            R.string.drain_time_past_range,
            ((state.elapsedMs - max) / 1000).toInt(),
            stringResource(R.string.unit_seconds),
        )
    }
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.extraSmall)) {
        Canvas(Modifier.fillMaxWidth().height(14.dp).graphicsLayer { scaleY = pulse.value }.testTag("drain-time-progress")) {
            val radius = CornerRadius(size.height / 2)
            drawRoundRect(colors.surfaceContainerHighest, cornerRadius = radius)
            drawRoundRect(ring.stroke, size = Size(size.width * animatedProgress, size.height), cornerRadius = radius)
            val minX = size.width * (min.toFloat() / domain).coerceIn(0f, 1f)
            val maxX = size.width * (max.toFloat() / domain).coerceIn(0f, 1f)
            drawLine(colors.onSurfaceVariant, Offset(minX, 0f), Offset(minX, size.height), strokeWidth = 2.dp.toPx())
            drawLine(colors.onSurfaceVariant, Offset(maxX, 0f), Offset(maxX, size.height), strokeWidth = 2.dp.toPx())
            val dotRadius = 4.dp.toPx()
            val currentX = (size.width * animatedProgress).coerceIn(dotRadius, (size.width - dotRadius).coerceAtLeast(dotRadius))
            drawCircle(ring.text, radius = dotRadius, center = Offset(currentX, size.height / 2))
        }
        Text(
            status,
            Modifier.fillMaxWidth().testTag("drain-time-${window.name.lowercase()}"),
            style = MaterialTheme.typography.labelLarge,
            color = ring.text,
            textAlign = TextAlign.Center,
        )
    }
}

internal fun drainTimeRingColors(colors: ColorScheme, window: BrewUiState.Window, dark: Boolean): RingColors {
    val band = when (window) {
        BrewUiState.Window.BEFORE -> RatioBand.BELOW
        BrewUiState.Window.INSIDE -> RatioBand.AT
        BrewUiState.Window.PAST -> RatioBand.ABOVE
    }
    val stroke = colors.ringStroke(band, dark)
    return RingColors(stroke, stroke.readableOn(colors.surface))
}
