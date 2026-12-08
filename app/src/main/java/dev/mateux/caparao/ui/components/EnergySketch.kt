package dev.mateux.caparao.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin

@Composable
fun PlanSketch(points: List<PlanPoint>, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.primary) {
    Canvas(modifier) {
        if (points.size < 2) return@Canvas
        val endMs = points.maxOf { it.atMs }.coerceAtLeast(1)
        val top = points.maxOf { it.grams }.coerceAtLeast(1.0)
        val stroke = 2.dp.toPx()
        val path = Path()
        points.forEachIndexed { i, p ->
            val x = stroke + (size.width - 2 * stroke) * p.atMs / endMs
            val y = size.height - stroke - (size.height - 2 * stroke) * (p.grams / top).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(
            path,
            color,
            style = Stroke(stroke, cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(0.1f, stroke * 2.2f))),
        )
        val last = points.last()
        drawCircle(color, stroke * 1.6f, Offset(size.width - stroke, size.height - stroke - (size.height - 2 * stroke) * (last.grams / top).toFloat()))
    }
}

@Composable
fun LiquidLevel(fraction: Float, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.primaryContainer) {
    Canvas(modifier) {
        val level = fraction.coerceIn(0f, 1f)
        if (level <= 0f) return@Canvas
        val surface = size.height * (1f - level)
        val amplitude = 4.dp.toPx().coerceAtMost(size.height * level / 2)
        val path = Path().apply {
            moveTo(0f, size.height)
            lineTo(0f, surface)
            val steps = 48
            for (i in 0..steps) {
                val x = size.width * i / steps
                lineTo(x, surface + amplitude * sin(2 * PI * i / steps * 1.5).toFloat())
            }
            lineTo(size.width, size.height)
            close()
        }
        drawPath(path, color)
    }
}
