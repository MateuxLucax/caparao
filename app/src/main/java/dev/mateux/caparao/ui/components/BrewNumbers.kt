package dev.mateux.caparao.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import dev.mateux.caparao.R
import dev.mateux.caparao.model.Brew
import dev.mateux.caparao.model.BrewMode
import dev.mateux.caparao.ui.format.Format
import dev.mateux.caparao.ui.theme.Motion
import dev.mateux.caparao.ui.theme.Spacing
import dev.mateux.caparao.ui.theme.animatedFlex
import dev.mateux.caparao.ui.theme.animationsOff

private val Tabular = TextStyle(fontFeatureSettings = "tnum")

@Composable
fun BrewNumbers(brew: Brew, modifier: Modifier = Modifier, countUp: Boolean = false) {
    val locale = LocalConfiguration.current.locales[0]
    val g = stringResource(R.string.unit_grams)
    val flowUnit = stringResource(R.string.unit_grams_per_second)
    Card(modifier.fillMaxWidth(), shape = MaterialTheme.shapes.extraLarge) {
        Column(Modifier.padding(Spacing.larger), verticalArrangement = Arrangement.spacedBy(Spacing.medium)) {
            Row(Modifier.fillMaxWidth()) {
                Metric(
                    stringResource(
                        when (brew.mode) {
                            BrewMode.ESPRESSO -> R.string.label_yield
                            BrewMode.FILTER, BrewMode.FRENCH_PRESS -> R.string.label_water
                        },
                    ),
                    countedText(brew.yieldGrams, countUp) { "${Format.grams(it, locale)} $g" },
                    Modifier.weight(1f),
                    large = true,
                )
                Metric(
                    stringResource(R.string.label_time),
                    countedText(brew.durationMs / 1000.0, countUp) { Format.timer(it.toInt()) },
                    Modifier.weight(1f),
                    large = true,
                )
            }
            Row(Modifier.fillMaxWidth()) {
                Metric(stringResource(R.string.label_dose), countedText(brew.doseGrams, countUp) { "${Format.grams(it, locale)} $g" }, Modifier.weight(1f))
                Metric(
                    stringResource(R.string.label_ratio),
                    countedText(brew.ratio, countUp) { stringResource(R.string.ratio_value, Format.ratio(it, locale)) },
                    Modifier.weight(1f),
                )
            }
            if (brew.mode != BrewMode.FRENCH_PRESS) {
                Row(Modifier.fillMaxWidth()) {
                    Metric(
                        stringResource(R.string.label_flow_avg),
                        countedText(brew.flowAvgGramsPerSecond, countUp) { "${Format.flow(it, locale)} $flowUnit" },
                        Modifier.weight(1f),
                    )
                    brew.timeToFirstDropMs?.let {
                        Metric(
                            stringResource(R.string.label_first_drop),
                            countedText(it / 1000.0, countUp) { Format.timer(it.toInt()) },
                            Modifier.weight(1f),
                        )
                    } ?: Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun countedText(target: Double, countUp: Boolean, format: @Composable (Double) -> String): String {
    val still = animationsOff()
    if (!countUp || still) return format(target)
    val progress = remember { Animatable(0f) }
    LaunchedEffect(target) {
        progress.snapTo(0f)
        progress.animateTo(1f, tween(COUNT_UP_MS, easing = Motion.EmphasizedDecelerate))
    }
    return if (progress.value >= 1f) format(target) else format(target * progress.value)
}

private const val COUNT_UP_MS = 800

@Composable
private fun Metric(label: String, value: String, modifier: Modifier = Modifier, large: Boolean = false) {
    if (large) {
        var shown by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) { shown = true }
        LabeledValue(
            label,
            value,
            modifier,
            labelStyle = MaterialTheme.typography.labelLarge,
            valueStyle = MaterialTheme.typography.displaySmall.merge(animatedFlex(if (shown) 760 else 200, if (shown) 115 else 70)),
            maxLines = 1,
        )
    } else {
        LabeledValue(label, value, modifier, labelStyle = MaterialTheme.typography.labelLarge, valueStyle = MaterialTheme.typography.titleLarge.merge(Tabular))
    }
}
