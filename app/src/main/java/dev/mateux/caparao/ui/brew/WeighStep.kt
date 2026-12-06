package dev.mateux.caparao.ui.brew

import androidx.compose.animation.core.animateFloatAsState
import dev.mateux.caparao.ui.theme.Spacing
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.text.style.TextOverflow
import dev.mateux.caparao.R
import dev.mateux.caparao.model.BrewMode
import dev.mateux.caparao.ui.format.Format
import dev.mateux.caparao.model.BrewLimits
import dev.mateux.caparao.ui.components.label

import dev.mateux.caparao.ui.theme.Motion
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import dev.mateux.caparao.ui.theme.TabularFlex
import dev.mateux.caparao.ui.theme.animationsOff
import dev.mateux.caparao.ui.theme.flex
import kotlinx.coroutines.launch

fun weighedDose(connected: Boolean, readingGrams: Double, plannedDose: Double): Double =
    if (connected && readingGrams in BrewLimits.DOSE_GRAMS) readingGrams else plannedDose

@Composable
internal fun ScaleConnection(state: BrewUiState, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    if (state.connected) return
    if (!state.scaleTimedOut) {
        Text(
            stringResource(R.string.scale_connecting),
            modifier.fillMaxWidth(),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        return
    }
    Card(
        modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
    ) {
        Column(Modifier.padding(Spacing.large), verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
            Text(stringResource(R.string.error_not_found), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onErrorContainer)
            Text(stringResource(R.string.hint_not_found), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onErrorContainer)
            TextButton(shapes = ButtonDefaults.shapes(), onClick = onRetry) { Text(stringResource(R.string.retry)) }
        }
    }
}

@Composable
fun WeighStep(state: BrewUiState, onTare: () -> Unit, onNext: (Double) -> Unit, vibrate: Boolean) {
    val locale = LocalConfiguration.current.locales[0]
    val dose = state.dose ?: 0.0
    val progress by animateFloatAsState(if (dose > 0) (state.weightGrams / dose).coerceIn(0.0, 1.0).toFloat() else 0f, Motion.standard(), label = "beans")
    val espresso = state.mode == BrewMode.ESPRESSO
    val reached = dose > 0 && state.weightGrams >= dose
    val pulse = rememberReachedPulse(reached, armed = espresso, vibrate = vibrate)
    BoxWithConstraints(Modifier.fillMaxSize().padding(Spacing.extraLarge)) {
        val compact = maxHeight < 500.dp
        val ringSize = minOf(260.dp, maxHeight * 0.4f)
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.weight(1f))
            WeighRing(
                progress, ringSize, 18.dp, pulse,
                weight = "${Format.grams(state.weightGrams, locale)} ${stringResource(R.string.unit_grams)}",
                weightStyle = MaterialTheme.typography.displayMedium,
                connected = state.connected,
                caption = stringResource(R.string.weigh_of, Format.grams(dose, locale)),
                captionStyle = MaterialTheme.typography.titleMedium,
            )
            state.bags.firstOrNull { it.id == state.bagId }?.takeIf { state.adjustedDose }?.let { bag ->
                Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = CircleShape, modifier = Modifier.padding(top = Spacing.medium).testTag("weigh-dose-source")) {
                    Text(
                        stringResource(R.string.weigh_dose_for, bag.name),
                        Modifier.padding(horizontal = Spacing.medium, vertical = Spacing.small),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            GuideHeader(GuideStage.BEANS, Modifier.padding(top = if (compact) Spacing.large else Spacing.huge))
            TareButton(onTare, state.connected, Modifier.padding(top = if (compact) Spacing.small else Spacing.large))
            Spacer(Modifier.weight(1f))
            Button(
                onClick = { onNext(weighedDose(state.connected, state.weightGrams, dose)) },
                modifier = Modifier.testTag("weigh-step-next").fillMaxWidth().height(ButtonDefaults.MediumContainerHeight)
                    .scaledBy(pulse.button),
                shapes = ButtonDefaults.shapes(),
            ) {
                Text(stringResource(R.string.next), style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

internal class ReachedPulse(val ring: Animatable<Float, AnimationVector1D>, val button: Animatable<Float, AnimationVector1D>)

internal fun Modifier.scaledBy(scale: Animatable<Float, AnimationVector1D>) = graphicsLayer { scaleX = scale.value; scaleY = scale.value }

@Composable
internal fun rememberReachedPulse(reached: Boolean, armed: Boolean, vibrate: Boolean, peak: Float = 1.06f): ReachedPulse {
    val still = animationsOff()
    val haptic = LocalHapticFeedback.current
    val openedReached = remember { reached }
    var latched by remember { mutableStateOf(false) }
    LaunchedEffect(reached) { if (reached) latched = true }
    val pulse = remember { ReachedPulse(Animatable(1f), Animatable(1f)) }
    LaunchedEffect(latched) {
        if (!latched || !armed || openedReached) return@LaunchedEffect
        if (vibrate) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        if (still) return@LaunchedEffect
        val bounce = spring<Float>(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium)
        launch {
            pulse.ring.animateTo(peak, bounce)
            pulse.ring.animateTo(1f, bounce)
        }
        pulse.button.snapTo(peak)
        pulse.button.animateTo(1f, bounce)
    }
    return pulse
}

@Composable
internal fun WeighRing(
    progress: Float,
    size: Dp,
    stroke: Dp,
    pulse: ReachedPulse,
    weight: String,
    weightStyle: TextStyle,
    connected: Boolean,
    caption: String,
    captionStyle: TextStyle,
    modifier: Modifier = Modifier,
    weightModifier: Modifier = Modifier,
) {
    Box(modifier.size(size).scaledBy(pulse.ring), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(
            progress = { progress },
            modifier = Modifier.fillMaxSize(),
            strokeWidth = stroke,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            strokeCap = StrokeCap.Round,
            gapSize = 0.dp,
        )
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                weight,
                weightModifier,
                style = weightStyle.merge(TabularFlex).merge(flex(800)),
                color = if (connected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(caption, style = captionStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
internal fun TareButton(onClick: () -> Unit, enabled: Boolean, modifier: Modifier = Modifier) {
    FilledTonalButton(onClick = onClick, modifier.height(56.dp), enabled = enabled) {
        Icon(painterResource(R.drawable.ic_tare), null, Modifier.padding(end = Spacing.small))
        Text(stringResource(R.string.tare))
    }
}
