package dev.mateux.caparao.ui.brew

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import dev.mateux.caparao.ui.theme.Spacing
import dev.mateux.caparao.ui.theme.animationsOff
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import kotlinx.coroutines.launch
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.text.style.TextOverflow
import dev.mateux.caparao.R
import dev.mateux.caparao.model.BrewMode
import dev.mateux.caparao.ui.format.Format
import dev.mateux.caparao.model.BrewLimits
import dev.mateux.caparao.ui.components.label

import dev.mateux.caparao.ui.theme.Motion
import dev.mateux.caparao.ui.theme.TabularFlex
import dev.mateux.caparao.ui.theme.flex

/**
 * The beans actually weighed, when the reading is a dose; otherwise the planned one. Beans left on the scale (0.1 g) or
 * a cup (150 g) don't become the dose (#195).
 */
fun weighedDose(connected: Boolean, readingGrams: Double, plannedDose: Double): Double =
    if (connected && readingGrams in BrewLimits.DOSE_GRAMS) readingGrams else plannedDose

/**
 * The scale before the brew starts (#182): a quiet line while it connects, and after ten seconds the not-found card
 * with Retry. The app keeps listening either way, so a scale that arrives later goes on by itself.
 */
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

/**
 * Weighing the beans before grinding: a ring fills toward the dose around the live weight.
 * The ring and gaps adapt on short screens so Next stays reachable. It takes what was weighed, or the planned dose when
 * the scale shows nothing or the weight is outside the dose limits.
 */
@Composable
fun WeighStep(state: BrewUiState, onTare: () -> Unit, onNext: (Double) -> Unit, vibrate: Boolean) {
    val locale = LocalConfiguration.current.locales[0]
    val dose = state.dose ?: 0.0
    val progress by animateFloatAsState(if (dose > 0) (state.weightGrams / dose).coerceIn(0.0, 1.0).toFloat() else 0f, Motion.standard(), label = "beans")
    val espresso = state.mode == BrewMode.ESPRESSO
    val reached = dose > 0 && state.weightGrams >= dose
    val still = animationsOff()
    val haptic = LocalHapticFeedback.current
    // Espresso's ring pulses, Next springs once and the phone buzzes (if Settings allows) when the weight first reaches the
    // dose in this visit (#198). The latch keeps a scale that jitters around the dose from firing again; a screen opened
    // already there stays quiet.
    val openedAtDose = remember { reached }
    var latched by remember { mutableStateOf(false) }
    LaunchedEffect(reached) { if (reached) latched = true }
    val pulse = remember { Animatable(1f) }
    val nextScale = remember { Animatable(1f) }
    LaunchedEffect(latched) {
        if (latched && espresso && !openedAtDose) {
            if (vibrate) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            if (!still) {
                val bounce = spring<Float>(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium)
                launch {
                    pulse.animateTo(1.06f, bounce)
                    pulse.animateTo(1f, bounce)
                }
                launch {
                    nextScale.snapTo(1.06f)
                    nextScale.animateTo(1f, bounce)
                }
            }
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize().padding(Spacing.extraLarge)) {
        val compact = maxHeight < 500.dp
        val ringSize = minOf(260.dp, maxHeight * 0.4f)
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.weight(1f))
            Box(Modifier.size(ringSize).graphicsLayer { scaleX = pulse.value; scaleY = pulse.value }, contentAlignment = Alignment.Center) {
                CircularProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxSize(),
                    strokeWidth = 18.dp,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    strokeCap = StrokeCap.Round,
                    gapSize = 0.dp,
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        "${Format.grams(state.weightGrams, locale)} ${stringResource(R.string.unit_grams)}",
                        style = MaterialTheme.typography.displayMedium.merge(TabularFlex).merge(flex(800)),
                        color = if (state.connected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(stringResource(R.string.weigh_of, Format.grams(dose, locale)), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            // Whose dose the ring counts to, when it is the coffee's and not the recipe's (#463).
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
            FilledTonalButton(onClick = onTare, Modifier.padding(top = if (compact) Spacing.small else Spacing.large).height(56.dp), enabled = state.connected) {
                Icon(painterResource(R.drawable.ic_tare), null, Modifier.padding(end = Spacing.small))
                Text(stringResource(R.string.tare))
            }
            Spacer(Modifier.weight(1f))
            Button(
                onClick = { onNext(weighedDose(state.connected, state.weightGrams, dose)) },
                modifier = Modifier.testTag("weigh-step-next").fillMaxWidth().height(ButtonDefaults.MediumContainerHeight)
                    .graphicsLayer { scaleX = nextScale.value; scaleY = nextScale.value },
                shapes = ButtonDefaults.shapes(),
            ) {
                Text(stringResource(R.string.next), style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}
