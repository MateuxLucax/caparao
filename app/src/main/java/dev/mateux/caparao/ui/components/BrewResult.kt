package dev.mateux.caparao.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import dev.mateux.caparao.ui.theme.animationsOff
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.mateux.caparao.R
import dev.mateux.caparao.model.Brew
import dev.mateux.caparao.model.BrewMode
import dev.mateux.caparao.model.BrewSample
import dev.mateux.caparao.model.Recipe
import dev.mateux.caparao.ui.format.Format
import dev.mateux.caparao.ui.theme.LocalEnergyHues
import dev.mateux.caparao.ui.theme.Spacing
import dev.mateux.caparao.ui.theme.TabularFlex
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max

data class BrewTarget(
    val plan: List<PlanPoint> = emptyList(),
    val yieldGrams: Double? = null,
    val minMs: Long? = null,
    val maxMs: Long? = null,
    val ratio: Double? = null,
) {
    fun yieldDifference(brew: Brew): Double? = yieldGrams?.let { brew.yieldGrams - it }

    fun timeDifferenceMs(brew: Brew): Long? {
        val min = minMs ?: return null
        val max = maxMs ?: min
        return when {
            brew.durationMs < min -> brew.durationMs - min
            brew.durationMs > max -> brew.durationMs - max
            else -> 0
        }
    }

    fun ratioDifference(brew: Brew): Double? = ratio?.let { brew.ratio - it }

    companion object {
        fun of(recipe: Recipe?): BrewTarget {
            recipe ?: return BrewTarget()
            val plan = planOf(recipe.steps)
            val yieldGrams = plan.maxOfOrNull { it.grams } ?: recipe.targetYieldGrams
            val min = recipe.targetMinMs ?: plan.lastOrNull()?.atMs
            val max = recipe.targetMaxMs ?: min
            val shot = if (plan.isEmpty() && min != null && max != null) {
                listOf(PlanPoint(0, 0.0), PlanPoint((min + max) / 2, yieldGrams))
            } else {
                plan
            }
            return BrewTarget(shot, yieldGrams, min, max, recipe.targetRatio)
        }
    }
}

@Composable
private fun signedGrams(value: Double, locale: Locale): String =
    "${if (value > 0) "+" else if (value < 0) "−" else "±"}${Format.grams(abs(value), locale)} ${stringResource(R.string.unit_grams)}"

@Composable
private fun signedSeconds(ms: Long): String {
    val s = (abs(ms) + 500) / 1000
    return "${if (ms > 0) "+" else if (ms < 0) "−" else "±"}$s ${stringResource(R.string.unit_seconds)}"
}

@Composable
private fun signedRatio(value: Double, locale: Locale): String =
    "${if (value > 0) "+" else if (value < 0) "−" else "±"}${Format.ratio(abs(value), locale)}"

@Composable
fun BrewHero(brew: Brew, target: BrewTarget, modifier: Modifier = Modifier, title: String? = null) {
    val locale = LocalConfiguration.current.locales[0]
    Column(modifier.fillMaxWidth()) {
        EnergyHeader(
            listOfNotNull(stringResource(brew.mode.label), brew.coffee, Format.dateTime(brew.startedAt, locale)).joinToString(" · "),
            title ?: brew.recipeName ?: stringResource(R.string.free_brew),
            titleSize = 28.sp,
            trailing = { ModeArt(brew.mode, size = 64.dp) },
        )
        HugeNumber(
            Format.grams(brew.yieldGrams, locale),
            stringResource(R.string.unit_grams),
            Modifier.padding(top = Spacing.large).testTag("brew-yield"),
        )
        val subline = buildList {
            add(stringResource(if (brew.mode == BrewMode.ESPRESSO) R.string.brew_hero_drink else R.string.brew_hero_water, Format.timer((brew.durationMs / 1000).toInt())))
            val min = target.minMs
            val max = target.maxMs
            if (min != null && max != null && max != min) {
                val window = if (brew.mode == BrewMode.ESPRESSO) {
                    stringResource(R.string.espresso_window, (min / 1000).toString(), (max / 1000).toString())
                } else {
                    "${Format.timer((min / 1000).toInt())}–${Format.timer((max / 1000).toInt())}"
                }
                add(stringResource(R.string.brew_hero_target, window))
            }
            brew.timeToFirstDropMs?.let { add(stringResource(R.string.brew_hero_first_drop, Format.timer((it / 1000).toInt()))) }
        }
        Subline(subline.joinToString(" · "))
    }
}

@Composable
fun BrewTiles(brew: Brew, target: BrewTarget, modifier: Modifier = Modifier) {
    val locale = LocalConfiguration.current.locales[0]
    val g = stringResource(R.string.unit_grams)
    val tiles = buildList {
        add(Triple(stringResource(R.string.label_time), Format.timer((brew.durationMs / 1000).toInt()), target.timeDifferenceMs(brew)?.let { signedSeconds(it) }))
        add(Triple(stringResource(R.string.label_ratio), stringResource(R.string.ratio_value, Format.ratio(brew.ratio, locale)), target.ratioDifference(brew)?.let { signedRatio(it, locale) }))
        add(Triple(stringResource(R.string.label_dose), "${Format.grams(brew.doseGrams, locale)} $g", null))
        if (brew.mode != BrewMode.FRENCH_PRESS) {
            add(Triple(stringResource(R.string.label_flow_avg), "${Format.flow(brew.flowAvgGramsPerSecond, locale)} ${stringResource(R.string.unit_grams_per_second)}", null))
        }
    }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
        tiles.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.small)) {
                row.forEach { (label, value, difference) -> Tile(label, value, difference, Modifier.weight(1f)) }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun Tile(label: String, value: String, difference: String?, modifier: Modifier) {
    Column(
        modifier.background(MaterialTheme.colorScheme.surfaceContainer, RoundedCornerShape(18.dp)).padding(horizontal = Spacing.large, vertical = Spacing.medium),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(value, style = MaterialTheme.typography.titleLarge.merge(TabularFlex), color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
        difference?.let { Text(it, style = MaterialTheme.typography.labelMedium.merge(TabularFlex), color = MaterialTheme.colorScheme.primary) }
    }
}

@Composable
fun OverlapChart(samples: List<BrewSample>, brew: Brew, target: BrewTarget, modifier: Modifier = Modifier) {
    val locale = LocalConfiguration.current.locales[0]
    val colors = MaterialTheme.colorScheme
    val dark = isSystemInDarkTheme()
    val hues = LocalEnergyHues.current
    val description = chartDescription(brew, target, locale)
    val drawIn = rememberDrawIn(samples.size)
    val endMs = max(max(brew.durationMs, target.plan.maxOfOrNull { it.atMs } ?: 0L), target.maxMs ?: 0L).coerceAtLeast(1_000L) * 1.06
    val top = max(samples.maxOfOrNull { it.weightGrams } ?: brew.yieldGrams, target.yieldGrams ?: 0.0).coerceAtLeast(1.0) * 1.15
    Canvas(modifier.fillMaxWidth().height(200.dp).testTag("brew-curve").semantics { contentDescription = description }) {
        fun x(ms: Long) = (size.width * (ms / endMs)).toFloat()
        fun y(g: Double) = (size.height * (1 - g / top)).toFloat()
        val min = target.minMs
        val maxMs = target.maxMs
        if (min != null && maxMs != null && maxMs > min) {
            drawRect(colors.secondaryContainer.copy(alpha = 0.6f), Offset(x(min), 0f), Size(x(maxMs) - x(min), size.height))
        }
        fun area(points: List<Offset>): Path = Path().apply {
            moveTo(points.first().x, size.height)
            points.forEach { lineTo(it.x, it.y) }
            lineTo(points.last().x, size.height)
            close()
        }
        val blend = if (dark) BlendMode.Screen else BlendMode.Multiply
        val planPoints = target.plan.map { Offset(x(it.atMs), y(it.grams)) }
        if (planPoints.size >= 2) drawPath(area(planPoints + Offset(size.width, planPoints.last().y)), colors.tertiary.copy(alpha = 0.32f), blendMode = blend)
        val actual = samples.map { Offset(x(it.atMs), y(it.weightGrams)) }
        val reveal = size.width * drawIn.value
        clipRect(right = reveal) {
            if (actual.size >= 2) {
                drawPath(area(actual), colors.primary.copy(alpha = 0.32f), blendMode = blend)
                drawPath(curvePath(actual), hues.second.copy(alpha = 0.35f), style = Stroke(10.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawPath(curvePath(actual), colors.primary, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
        if (planPoints.size >= 2) {
            drawPath(
                curvePath(planPoints + Offset(size.width, planPoints.last().y)),
                colors.onSurfaceVariant,
                style = Stroke(1.5.dp.toPx(), cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 5.dp.toPx()))),
            )
        }
        drawLine(colors.outlineVariant, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
    }
}

@Composable
private fun chartDescription(brew: Brew, target: BrewTarget, locale: Locale): String {
    val weight = target.yieldDifference(brew)
    val time = target.timeDifferenceMs(brew)
    return if (weight == null || time == null) {
        stringResource(R.string.brew_chart_free, "${Format.grams(brew.yieldGrams, locale)} ${stringResource(R.string.unit_grams)}", Format.timer((brew.durationMs / 1000).toInt()))
    } else {
        stringResource(R.string.brew_chart_target, signedGrams(weight, locale), signedSeconds(time))
    }
}

internal fun curvePath(points: List<Offset>): Path = Path().apply {
    moveTo(points.first().x, points.first().y)
    for (i in 1 until points.size) lineTo(points[i].x, points[i].y)
}

@Composable
internal fun rememberDrawIn(key: Any): Animatable<Float, *> {
    val still = animationsOff()
    val progress = remember(key) { Animatable(if (still) 1f else 0f) }
    LaunchedEffect(key) { if (!still) progress.animateTo(1f, spring(Spring.DampingRatioNoBouncy, Spring.StiffnessVeryLow)) }
    return progress
}
