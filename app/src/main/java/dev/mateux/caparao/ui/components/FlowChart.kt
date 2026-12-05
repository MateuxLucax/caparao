package dev.mateux.caparao.ui.components

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.mateux.caparao.R
import dev.mateux.caparao.brew.PourRate
import dev.mateux.caparao.ui.format.Format
import dev.mateux.caparao.ui.theme.Spacing

/**
 * The live pour rate with its optional ideal band. The band's geometry and every settled point are built once per
 * reading, so each animation frame only draws them and rebuilds the tail to the moving last point; the animated flow is
 * read in the draw phase and never recomposes the chart (#321).
 */
@Composable
internal fun FlowChart(liveFlow: Double, animatedFlow: State<Float>, history: List<FlowPoint>, target: Double?, locale: java.util.Locale) {
    val colors = MaterialTheme.colorScheme
    val band = target?.let(PourRate::band)
    val primary = colors.primary
    val bandColor = colors.tertiaryContainer.copy(alpha = 0.75f)
    Text(
        stringResource(R.string.guide_flow, Format.flow(liveFlow, locale)),
        style = MaterialTheme.typography.labelMedium,
        color = colors.onSurfaceVariant,
    )
    Spacer(
        Modifier
            .fillMaxWidth(0.9f)
            .height(Spacing.extraHuge)
            .testTag(if (target == null) "flow-chart-no-target" else "flow-chart-target")
            .drawWithCache {
                val stroke = Spacing.extraSmall.toPx()
                val left = 3.dp.toPx()
                val right = size.width - left
                val top = stroke
                val bottom = size.height - top
                // The last point already holds the flow the animation eases to, so the scale holds still between frames.
                val maxFlow = maxOf(history.maxOfOrNull { it.flow } ?: 0.0, band?.endInclusive ?: 0.0, 1.0)
                fun y(value: Double) = bottom - (value / maxFlow).coerceIn(0.0, 1.0).toFloat() * (bottom - top)
                val points = history.mapIndexed { index, point ->
                    val x = if (history.size == 1) right else left + (right - left) * index / (history.size - 1)
                    Offset(x, y(point.flow))
                }
                // Midpoint smoothing: each sample is a control point, the curve passes through the midpoints between them.
                fun mid(a: Offset, b: Offset) = Offset((a.x + b.x) / 2, (a.y + b.y) / 2)
                val settled = Path()
                if (points.size > 3) {
                    settled.moveTo(points.first().x, points.first().y)
                    for (i in 1 until points.lastIndex - 1) {
                        val control = points[i]
                        val middle = mid(control, points[i + 1])
                        settled.quadraticTo(control.x, control.y, middle.x, middle.y)
                    }
                }
                // Everything before the midpoint into the last point is settled; only this tail follows the animation.
                val tailStart = when {
                    points.size > 3 -> mid(points[points.lastIndex - 2], points[points.lastIndex - 1])
                    points.isNotEmpty() -> points.first()
                    else -> Offset.Zero
                }
                val tailControl = if (points.size > 2) points[points.size - 2] else null
                val tail = Path()
                val style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
                onDrawBehind {
                    band?.let { ideal ->
                        val bandTop = y(ideal.endInclusive)
                        val bandBottom = y(ideal.start)
                        drawRoundRect(
                            bandColor,
                            topLeft = Offset(left, bandTop),
                            size = Size(right - left, bandBottom - bandTop),
                            cornerRadius = CornerRadius(stroke / 2),
                        )
                    }
                    if (points.isEmpty()) return@onDrawBehind
                    val live = Offset(right, y(animatedFlow.value.toDouble()))
                    if (points.size == 1) {
                        drawCircle(primary, radius = stroke / 2, center = live)
                        return@onDrawBehind
                    }
                    if (points.size > 3) drawPath(settled, primary, style = style)
                    tail.rewind()
                    tail.moveTo(tailStart.x, tailStart.y)
                    tailControl?.let { control ->
                        val middle = mid(control, live)
                        tail.quadraticTo(control.x, control.y, middle.x, middle.y)
                    }
                    tail.lineTo(live.x, live.y)
                    drawPath(tail, primary, style = style)
                }
            },
    )
}

internal data class FlowPoint(val elapsedMs: Long, val flow: Double)
