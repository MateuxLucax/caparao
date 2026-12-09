package dev.mateux.caparao.ui.analytics

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.mateux.caparao.R
import dev.mateux.caparao.ui.components.CookieShape
import dev.mateux.caparao.ui.components.EnergyHaze
import dev.mateux.caparao.ui.components.EnergyHeader
import dev.mateux.caparao.ui.components.HazeState
import dev.mateux.caparao.ui.components.HugeNumber
import dev.mateux.caparao.ui.components.StatTile
import dev.mateux.caparao.ui.components.Subline
import dev.mateux.caparao.ui.theme.LocalEnergyHues
import dev.mateux.caparao.ui.theme.SectionHeading
import dev.mateux.caparao.ui.theme.Spacing
import java.time.format.TextStyle as DayStyle
import java.util.Locale
import kotlin.math.abs

internal fun clock(minutes: Int) = "%02d:%02d".format(Locale.ROOT, minutes / 60 % 24, minutes % 60)

internal fun clock(hour: Double) = clock(((hour % 24 + 24) % 24 * 60).toInt())

@Composable
fun AnalyticsScreen(viewModel: AnalyticsViewModel, modifier: Modifier = Modifier, onStartBrew: () -> Unit = {}) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Spacing.extraLarge, vertical = Spacing.large),
        verticalArrangement = Arrangement.spacedBy(Spacing.large),
    ) {
        val caffeine = state.caffeine
        val mg = stringResource(R.string.unit_mg)
        EnergyHeader(
            stringResource(R.string.analytics_today_eyebrow, clock(caffeine.nowHour)),
            stringResource(if (caffeine.todayBrews == 0) R.string.analytics_nothing_today else R.string.analytics_caffeine_now),
            Modifier.semantics { heading() },
            titleSize = 28.sp,
        )
        HugeNumber(caffeine.nowMg.toString(), mg, Modifier.testTag("caffeine-now"), size = 72.sp)
        if (caffeine.todayBrews == 0) {
            Subline(stringResource(R.string.analytics_empty_line))
            Box(Modifier.fillMaxWidth().height(96.dp)) {
                EnergyHaze(HazeState.IDLE, Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(72.dp))
            }
            Button(onClick = onStartBrew, shapes = ButtonDefaults.shapes(), modifier = Modifier.height(48.dp)) {
                Text(stringResource(R.string.analytics_widget_start_brew))
            }
        } else {
            Subline(stringResource(R.string.analytics_caffeine_left, caffeine.bedtimeMg))
            val lastCoffee = caffeine.lastCoffeeByMinutes?.let { stringResource(R.string.analytics_last_coffee, clock(it)) }
                ?: stringResource(R.string.analytics_over_50)
            val summary = stringResource(R.string.analytics_chart_summary, caffeine.nowMg, caffeine.bedtimeMg, lastCoffee)
            CaffeineChart(
                caffeine,
                stringResource(R.string.analytics_widget_value_mg, 50),
                Modifier.fillMaxWidth().height(200.dp).clearAndSetSemantics { contentDescription = summary },
            )
            Text(
                lastCoffee,
                Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(20.dp)).padding(Spacing.large),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
        Text(stringResource(R.string.analytics_estimate_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Week(state)
    }
}

@Composable
private fun Week(state: AnalyticsState) {
    val locale = LocalConfiguration.current.locales[0]
    val diff = state.thisWeek.brews - state.lastWeek.brews
    Column(Modifier.padding(top = Spacing.large), verticalArrangement = Arrangement.spacedBy(Spacing.tiny)) {
        Row(Modifier.semantics(mergeDescendants = true) { heading() }) {
            Text(stringResource(R.string.analytics_this_week), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (diff != 0) {
                Text(
                    " · " + (if (diff > 0) "+" else "−") + pluralStringResource(R.plurals.week_brews, abs(diff), abs(diff)),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
        Text(
            pluralStringResource(R.plurals.week_brews, state.thisWeek.brews, state.thisWeek.brews),
            style = MaterialTheme.typography.headlineSmall.merge(SectionHeading),
        )
    }
    if (state.dayCounts.isNotEmpty()) {
        val description = state.days.zip(state.dayCounts).joinToString(", ") { (day, count) ->
            day.dayOfWeek.getDisplayName(DayStyle.FULL, locale) + " " + count
        }
        Row(
            Modifier.fillMaxWidth().semantics { contentDescription = description }.testTag("week-days"),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom,
        ) {
            state.days.zip(state.dayCounts).forEachIndexed { index, (day, count) ->
                val today = index == state.days.lastIndex
                val color = if (today) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    if (count > MAX_COOKIES) {
                        Text("+${count - MAX_COOKIES + 1}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                    repeat(minOf(count, MAX_COOKIES) - if (count > MAX_COOKIES) 1 else 0) { CookieShape(Modifier.size(22.dp), color) }
                    if (count == 0) Box(Modifier.size(22.dp).padding(8.dp).background(MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(50)))
                    Text(
                        day.dayOfWeek.getDisplayName(DayStyle.NARROW, locale),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (today) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
    val g = stringResource(R.string.unit_grams)
    val mg = stringResource(R.string.unit_mg)
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(Spacing.small)) {
        StatTile(stringResource(R.string.analytics_brews), state.thisWeek.brews.toString(), note = delta(state.thisWeek.brews - state.lastWeek.brews, ""))
        StatTile(stringResource(R.string.analytics_coffee), "${state.thisWeek.grams.toInt()} $g", note = delta(state.thisWeek.grams.toInt() - state.lastWeek.grams.toInt(), " $g"))
        StatTile(stringResource(R.string.analytics_caffeine_short), "${state.thisWeek.caffeineMg} $mg", note = delta(state.thisWeek.caffeineMg - state.lastWeek.caffeineMg, " $mg"))
    }
    Text(
        listOf(
            stringResource(R.string.analytics_last_week),
            pluralStringResource(R.plurals.week_brews, state.lastWeek.brews, state.lastWeek.brews),
            "${state.lastWeek.grams.toInt()} $g",
            stringResource(R.string.analytics_about_mg, state.lastWeek.caffeineMg),
        ).joinToString(" · "),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Text(
        stringResource(R.string.analytics_widget_bedtime_caption, clock(state.bedtimeMinutes)),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(Modifier.height(Spacing.large))
}

private const val MAX_COOKIES = 4

private fun delta(value: Int, unit: String): String = when {
    value > 0 -> "↑ $value$unit"
    value < 0 -> "↓ ${-value}$unit"
    else -> "= 0$unit"
}

@Composable
private fun CaffeineChart(estimate: CaffeineEstimate, limitLabel: String, modifier: Modifier = Modifier) {
    val primary = MaterialTheme.colorScheme.primary
    val container = MaterialTheme.colorScheme.primaryContainer
    val onContainer = MaterialTheme.colorScheme.onPrimaryContainer
    val outline = MaterialTheme.colorScheme.outline
    val hues = LocalEnergyHues.current
    val measurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelSmall.merge(TextStyle(color = onContainer))
    val bedtimeLabel = clock(estimate.bedtimeHour)
    Canvas(modifier) {
        val points = estimate.points
        if (points.size < 2) return@Canvas
        val start = points.first().hour
        val end = maxOf(estimate.bedtimeHour, points.last().hour, start + 1)
        val top = maxOf(100.0, points.maxOf { it.mg } * 1.2)
        val axis = size.height - 20.dp.toPx()
        fun x(hour: Double) = (size.width * (hour - start) / (end - start)).toFloat()
        fun y(mg: Double) = (axis * (1 - mg / top)).toFloat()
        val curve = Path().apply { points.forEachIndexed { i, p -> if (i == 0) moveTo(x(p.hour), y(p.mg)) else lineTo(x(p.hour), y(p.mg)) } }
        val fill = Path().apply {
            addPath(curve)
            lineTo(x(points.last().hour), axis)
            lineTo(x(points.first().hour), axis)
            close()
        }
        drawPath(fill, Brush.verticalGradient(listOf(container.copy(alpha = 0.9f), container.copy(alpha = 0.25f)), startY = 0f, endY = axis))
        hues.all.forEachIndexed { i, hue -> drawPath(curve, hue.copy(alpha = 0.22f), style = Stroke(width = (18 - i * 5).dp.toPx(), cap = StrokeCap.Round)) }
        val limit = y(50.0)
        drawLine(outline, Offset(0f, limit), Offset(size.width, limit), 1.5.dp.toPx(), StrokeCap.Round, PathEffect.dashPathEffect(floatArrayOf(0.1f, 5.dp.toPx())))
        pill(measurer, limitLabel, labelStyle, container, Offset(0f, limit), alignEnd = false)
        val past = points.filter { it.hour <= estimate.nowHour }
        val future = points.filter { it.hour >= estimate.nowHour }
        line(past.map { Offset(x(it.hour), y(it.mg)) }, primary, null)
        line(future.map { Offset(x(it.hour), y(it.mg)) }, primary, PathEffect.dashPathEffect(floatArrayOf(0.1f, 6.dp.toPx())))
        past.lastOrNull()?.let { now ->
            val at = Offset(x(now.hour), y(now.mg))
            drawCircle(Brush.radialGradient(listOf(primary.copy(alpha = 0.45f), Color.Transparent), at, 22.dp.toPx()), 22.dp.toPx(), at)
            drawCircle(primary, 5.dp.toPx(), at)
        }
        estimate.brewHours.forEach { hour -> drawCircle(primary, 3.5.dp.toPx(), Offset(x(hour), axis + 8.dp.toPx())) }
        pill(measurer, bedtimeLabel, labelStyle, container, Offset(size.width, axis + 8.dp.toPx()), alignEnd = true)
    }
}

private fun DrawScope.line(points: List<Offset>, color: Color, effect: PathEffect?) {
    if (points.size < 2) return
    val path = Path().apply { points.forEachIndexed { i, p -> if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) } }
    drawPath(path, color, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, pathEffect = effect))
}

private fun DrawScope.pill(
    measurer: androidx.compose.ui.text.TextMeasurer,
    text: String,
    style: TextStyle,
    color: Color,
    anchor: Offset,
    alignEnd: Boolean,
) {
    val layout = measurer.measure(text, style)
    val pad = 6.dp.toPx()
    val w = layout.size.width + pad * 2
    val h = layout.size.height + pad / 2
    val left = if (alignEnd) anchor.x - w else anchor.x
    val topY = anchor.y - h / 2
    drawRoundRect(color, Offset(left, topY), Size(w, h), CornerRadius(h / 2))
    drawText(layout, topLeft = Offset(left + pad, topY + pad / 4))
}
