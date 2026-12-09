package dev.mateux.caparao.ui.components

import dev.mateux.caparao.ui.theme.animationsOff
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.Animatable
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
    val clock = rememberSurfaceClock()
    val still = animationsOff()
    val rise = remember { Animatable(if (still) fraction else 0f) }
    LaunchedEffect(fraction, still) {
        if (still) rise.snapTo(fraction) else rise.animateTo(fraction, spring(Spring.DampingRatioLowBouncy, Spring.StiffnessVeryLow))
    }
    Canvas(modifier) {
        val level = rise.value.coerceIn(0f, 1f)
        if (level <= 0f) return@Canvas
        val surface = size.height * (1f - level)
        val amplitude = 4.dp.toPx().coerceAtMost(size.height * level / 2)
        val t = clock.floatValue
        val path = Path().apply {
            moveTo(0f, size.height)
            lineTo(0f, surface)
            val steps = 48
            for (i in 0..steps) {
                val x = size.width * i / steps
                val phase = 2 * PI * i / steps * 1.5
                lineTo(x, surface + amplitude * (sin(phase + t * 0.9) * 0.8 + sin(phase * 2.3 - t * 1.4) * 0.2).toFloat())
            }
            lineTo(size.width, size.height)
            close()
        }
        drawPath(path, color)
    }
}
