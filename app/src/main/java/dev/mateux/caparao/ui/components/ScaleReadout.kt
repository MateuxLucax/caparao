package dev.mateux.caparao.ui.components

import androidx.compose.material3.Surface
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.mateux.caparao.R
import dev.mateux.caparao.brew.ratioBand
import dev.mateux.caparao.ui.format.Format
import dev.mateux.caparao.ui.theme.Motion
import dev.mateux.caparao.ui.theme.WeightReadout
import dev.mateux.caparao.ui.theme.WeightReadoutLarge
import dev.mateux.caparao.ui.theme.Spacing
import dev.mateux.caparao.ui.theme.TabularFlex
import dev.mateux.caparao.ui.theme.animatedFlex
import dev.mateux.caparao.ui.theme.animationsOff
import kotlinx.coroutines.delay
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf

private val Tabular = TabularFlex

private const val ARC_START = 135f
private const val ARC_SWEEP = 270f

private const val FLOW_CUE_FULL = 4.0

data class RatioTarget(val ratio: Double?, val target: Double, val progress: Float, val onTarget: Boolean)

@Composable
fun ScaleReadout(
    weightGrams: Double,
    flowGramsPerSecond: Double,
    timerSeconds: Int,
    timerRunning: Boolean,
    modifier: Modifier = Modifier,
    ratio: RatioTarget? = null,
    timerColor: Color? = null,
    spacious: Boolean = false,
    live: Boolean = true,
    started: Boolean = true,
    rolling: Boolean = false,
    flowCue: Boolean = false,
    ringAlpha: Float = 1f,
    respectMotionSetting: Boolean = false,
    initialRingAlpha: Float = ringAlpha,
    timerText: String? = null,
) {
    val locale = LocalConfiguration.current.locales[0]
    val motionOff = respectMotionSetting && animationsOff()
    val weight by animateFloatAsState(
        weightGrams.toFloat(),
        when {
            motionOff -> snap()
            rolling -> tween(400, easing = Motion.EmphasizedDecelerate)
            else -> tween(100, easing = LinearEasing)
        },
        label = "weight",
    )
    val flow = flowGramsPerSecond.coerceIn(0.0, 99.9)
    val flowText = "${Format.flow(flow, locale)} ${stringResource(R.string.unit_grams_per_second)}"
    val shownTimerColor by animateColorAsState(
        timerColor ?: if (timerRunning) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        label = "timer",
    )
    var pulse by remember { mutableStateOf(false) }
    LaunchedEffect(ratio?.onTarget) {
        if (ratio?.onTarget == true) {
            pulse = true
            delay(350)
            pulse = false
        }
    }
    val counting = timerRunning || ratio?.onTarget == true
    val weightStyle = animatedFlex(
        weight = when {
            !live -> 300
            pulse -> 1000
            ratio?.onTarget == true -> 820
            timerRunning -> 720
            else -> 560
        },
        width = if (spacious) 100 else if (counting) 120 else 108,
    )
    val timerStyle = animatedFlex(if (timerRunning) 640 else 420)
    val weightAndTimer = @Composable {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    Format.grams(weight.toDouble(), locale),
                    style = weightStyle.merge(WeightReadout),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    stringResource(R.string.unit_grams),
                    Modifier.padding(start = Spacing.extraSmall, bottom = Spacing.medium),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(timerText ?: Format.timer(timerSeconds), style = MaterialTheme.typography.headlineSmall.merge(timerStyle), color = shownTimerColor)
        }
    }
    if (ratio == null && spacious) {
        Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.extraLarge)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    Format.grams(weight.toDouble(), locale),
                    style = weightStyle.merge(WeightReadoutLarge),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    stringResource(R.string.unit_grams),
                    Modifier.padding(start = Spacing.extraSmall, bottom = Spacing.extraLarge),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.medium)) {
                StatCard(stringResource(R.string.label_time), Format.timer(timerSeconds), shownTimerColor, Modifier.weight(1f))
                StatCard(stringResource(R.string.label_flow), flowText, MaterialTheme.colorScheme.secondary, Modifier.weight(1f))
            }
        }
        return
    }
    if (ratio == null) {
        Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
            weightAndTimer()
            Text(
                flowText,
                Modifier.padding(top = Spacing.extraSmall),
                style = MaterialTheme.typography.titleMedium.merge(Tabular),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }
    val progress by animateFloatAsState(
        ratio.progress,
        spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessLow),
        label = "progress",
    )
    val colors = MaterialTheme.colorScheme
    val still = animationsOff()
    val ringFade = remember { Animatable(initialRingAlpha) }
    LaunchedEffect(ringAlpha, still) { if (still) ringFade.snapTo(ringAlpha) else ringFade.animateTo(ringAlpha, tween(300)) }
    val shownRingAlpha = ringFade.value
    val open by animateFloatAsState(if (started) 1f else 0f, if (still) snap() else spring(Spring.DampingRatioNoBouncy, Spring.StiffnessLow), label = "open")
    val flowShown by animateFloatAsState(
        if (flowCue) (flow / FLOW_CUE_FULL).coerceIn(0.0, 1.0).toFloat() else 0f,
        if (still) snap() else spring(Spring.DampingRatioNoBouncy, Spring.StiffnessLow),
        label = "flowCue",
    )
    val ring = rememberRingColors(ratioBand(ratio.ratio, ratio.target))
    val shownRatio by animateFloatAsState((ratio.ratio ?: 0.0).toFloat(), tween(100, easing = LinearEasing), label = "ratioValue")
    val glow = remember { Animatable(0f) }
    LaunchedEffect(ratio.onTarget, still) {
        if (ratio.onTarget && !still) {
            glow.snapTo(1f)
            glow.animateTo(0f, tween(900, easing = Motion.EmphasizedDecelerate))
        } else {
            glow.snapTo(0f)
        }
    }
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.fillMaxWidth().aspectRatio(1f), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val outer = 20.dp.toPx()
                val o = outer / 2
                val outerSize = Size(size.width - outer, size.height - outer)
                val outerStyle = Stroke(outer, cap = StrokeCap.Round)
                if (glow.value > 0f && shownRingAlpha > 0f) {
                    val wide = outer * (1f + 1.5f * (1f - glow.value))
                    drawArc(ring.stroke.copy(alpha = 0.35f * glow.value * shownRingAlpha), ARC_START, ARC_SWEEP, false, Offset(o, o), outerSize, style = Stroke(wide, cap = StrokeCap.Round))
                }
                if (open > 0.005f) drawArc(colors.surfaceContainerHighest.copy(alpha = shownRingAlpha), ARC_START, ARC_SWEEP * open, false, Offset(o, o), outerSize, style = outerStyle)
                if (progress > 0.005f) drawArc(ring.stroke.copy(alpha = shownRingAlpha), ARC_START, ARC_SWEEP * progress, false, Offset(o, o), outerSize, style = outerStyle)
                if (flowShown > 0.005f) {
                    val width = 2.dp.toPx() + 8.dp.toPx() * flowShown
                    val radius = size.width / 2 - outer - 4.dp.toPx() - width / 2
                    drawArc(
                        colors.secondary.copy(alpha = 0.6f * shownRingAlpha),
                        ARC_START,
                        ARC_SWEEP,
                        false,
                        Offset(size.width / 2 - radius, size.height / 2 - radius),
                        Size(radius * 2, radius * 2),
                        style = Stroke(width, cap = StrokeCap.Round),
                    )
                }
            }
            weightAndTimer()
        }
        Row(Modifier.fillMaxWidth().padding(top = Spacing.larger)) {
            Stat(stringResource(R.string.label_flow), flowText, colors.secondary, null, Modifier.weight(1f))
            Stat(
                stringResource(R.string.label_ratio),
                ratio.ratio?.let { stringResource(R.string.ratio_value, Format.ratio(shownRatio.toDouble(), locale)) } ?: "–",
                ring.text,
                stringResource(R.string.target_ratio_value, Format.ratio(ratio.target, locale)),
                Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun Stat(label: String, value: String, color: Color, note: String?, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        LabeledValue(
            label,
            value,
            labelStyle = MaterialTheme.typography.labelLarge,
            valueStyle = MaterialTheme.typography.headlineSmall.merge(Tabular),
            valueColor = color,
            horizontalAlignment = Alignment.CenterHorizontally,
        )
        if (note != null) Text(note, style = MaterialTheme.typography.labelMedium.merge(Tabular), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun StatCard(label: String, value: String, color: Color, modifier: Modifier) {
    Surface(modifier, shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        LabeledValue(
            label,
            value,
            Modifier.padding(vertical = Spacing.large),
            labelStyle = MaterialTheme.typography.titleMedium,
            valueStyle = MaterialTheme.typography.displaySmall.merge(Tabular),
            valueColor = color,
            horizontalAlignment = Alignment.CenterHorizontally,
        )
    }
}
