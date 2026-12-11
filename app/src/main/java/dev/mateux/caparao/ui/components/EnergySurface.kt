package dev.mateux.caparao.ui.components

import android.graphics.BlurMaskFilter
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.mateux.caparao.model.ScaleState
import kotlin.math.PI
import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.FloatState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.nativePaint
import androidx.compose.ui.graphics.PaintingStyle
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.mateux.caparao.model.BrewSample
import dev.mateux.caparao.model.RecipeStep
import dev.mateux.caparao.ui.theme.EnergyHues
import dev.mateux.caparao.ui.theme.LocalEnergyHues
import dev.mateux.caparao.ui.theme.animationsOff
import dev.mateux.caparao.ui.theme.accentScheme
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

enum class SurfaceState { WAITING, POURING, SETTLING, DONE }

enum class HazeState { IDLE, THINK, DONE }

data class PlanPoint(val atMs: Long, val grams: Double)

data class SurfaceGeometry(val width: Float, val height: Float, val target: Double, val endMs: Long) {
    val zeroY: Float get() = height * ZERO_LINE
    val targetY: Float get() = height * TARGET_LINE

    fun y(grams: Double): Float {
        val fraction = if (target <= 0) 0.0 else (grams / target).coerceIn(0.0, OVERFILL)
        return (zeroY - (zeroY - targetY) * fraction).toFloat()
    }

    fun x(atMs: Long): Float = width * EDGE + width * (1 - EDGE) * (atMs.toFloat() / endMs.coerceAtLeast(1)).coerceIn(0f, 1f)

    companion object {
        const val ZERO_LINE = 0.865f
        const val TARGET_LINE = 0.5f
        const val EDGE = 0.05f
        const val OVERFILL = 1.25
        private const val RUNWAY = 1.06
        private const val MIN_SPAN_MS = 30_000L

        fun of(width: Float, height: Float, target: Double, plan: List<PlanPoint>, elapsedMs: Long): SurfaceGeometry {
            val span = max(max(plan.maxOfOrNull { it.atMs } ?: 0L, elapsedMs), MIN_SPAN_MS)
            return SurfaceGeometry(width, height, target, (span * RUNWAY).roundToInt().toLong())
        }
    }
}

internal fun surfaceLevel(state: SurfaceState, weight: Double, followWeight: Boolean, geometry: SurfaceGeometry): Float =
    if (state == SurfaceState.WAITING && !followWeight) geometry.zeroY else geometry.y(weight)

internal fun hazeStrength(state: SurfaceState, t: Float): Float = when (state) {
    SurfaceState.WAITING -> 0.45f + 0.15f * sin(t * 1.6f)
    SurfaceState.POURING -> 1f
    SurfaceState.SETTLING -> 0.8f + 0.1f * sin(t * 1.6f)
    SurfaceState.DONE -> 0.6f
}

@Composable
internal fun rememberSurfaceClock(): FloatState {
    val time = remember { mutableFloatStateOf(0f) }
    if (!animationsOff()) {
        LaunchedEffect(Unit) {
            val start = withInfiniteAnimationFrameNanos { it }
            while (true) withInfiniteAnimationFrameNanos { time.floatValue = (it - start) / 1_000_000_000f }
        }
    }
    return time
}

@Composable
fun EnergyBrewSurface(
    state: SurfaceState,
    weight: Double,
    target: Double,
    plan: List<PlanPoint>,
    curve: List<BrewSample>,
    modifier: Modifier = Modifier,
    elapsedMs: Long = curve.lastOrNull()?.atMs ?: 0L,
    mark: Double = target,
    markLabel: String? = null,
    showMark: Boolean = true,
    followWeight: Boolean = false,
) {
    val hues = LocalEnergyHues.current
    val still = animationsOff()
    val easedWeight by animateFloatAsState(weight.toFloat(), if (still) snap() else tween(LEVEL_EASE_MS), label = "surface-level")
    val levelWeight = if (followWeight) easedWeight.toDouble() else weight
    val colors = accentScheme()
    val dark = isSystemInDarkTheme()
    val clock = rememberSurfaceClock()
    val measurer = rememberTextMeasurer()
    val pillStyle = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    val progress = if (target > 0) (weight / target).coerceIn(0.0, 1.0).toFloat() else 0f
    Canvas(
        modifier
            .testTag("energy-surface")
            .semantics { progressBarRangeInfo = ProgressBarRangeInfo(progress, 0f..1f) },
    ) {
        val t = clock.floatValue
        val g = SurfaceGeometry.of(size.width, size.height, target, plan, elapsedMs)
        val hz = hazeStrength(state, t)
        val level = surfaceLevel(state, levelWeight, followWeight, g)
        val surfacePath = wave(level, t)
        val fill = Path().apply {
            addPath(surfacePath)
            lineTo(size.width, size.height)
            lineTo(0f, size.height)
            close()
        }
        drawGlow(level - 44.dp.toPx(), level + 2.dp.toPx(), fromTop = false, hues, t, (if (dark) 0.5f else 0.6f) * hz)
        drawPath(fill, hues.liquid)
        val washHeight = size.height * 0.25f
        val washTop = level - 2.dp.toPx()
        drawPath(
            fill,
            Brush.verticalGradient(
                listOf(hues.first.copy(alpha = (if (dark) 0.28f else 0.22f) * hz), Color.Transparent),
                startY = washTop,
                endY = washTop + washHeight,
            ),
        )
        val tip = curve.lastOrNull()?.let { Offset(g.x(it.atMs), g.y(it.weightGrams)) } ?: Offset(g.x(elapsedMs), level)
        if (state == SurfaceState.POURING) drawBloom(tip, hues, t, if (dark) 0.45f else 0.55f)
        if (state != SurfaceState.DONE && target > 0 && showMark) {
            if (plan.isNotEmpty()) drawPlan(g, plan, colors.onSurfaceVariant)
            drawTargetPill(
                measurer, pillStyle, markLabel ?: "${mark.roundToInt()} g", g.y(mark), tip,
                reached = weight >= mark - 0.5,
                surface = colors.surface, onSurface = colors.onSurface, outline = colors.onSurfaceVariant,
                primary = colors.primary, onPrimary = colors.onPrimary,
            )
        }
        if (curve.size > 1) {
            val line = Path()
            curve.forEachIndexed { i, p ->
                val o = Offset(g.x(p.atMs), g.y(p.weightGrams))
                if (i == 0) line.moveTo(o.x, o.y) else line.lineTo(o.x, o.y)
            }
            drawPath(line, colors.primary, style = Stroke(1.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        if (curve.isNotEmpty() && (state == SurfaceState.POURING || state == SurfaceState.SETTLING)) {
            drawCircle(colors.surface.copy(alpha = 0.5f), 8.dp.toPx(), tip)
            drawCircle(colors.primary, 4.dp.toPx(), tip)
            drawCircle(colors.surface, 4.dp.toPx(), tip, style = Stroke(1.5.dp.toPx()))
        }
    }
}

internal fun hazeBreath(state: HazeState, t: Float): Float = when (state) {
    HazeState.IDLE -> 0.75f + 0.15f * sin(t * 1.6f)
    HazeState.THINK -> 0.85f + 0.15f * sin(t * 4f)
    HazeState.DONE -> 0.75f
}

@Composable
fun EnergyHaze(state: HazeState, modifier: Modifier = Modifier, fromTop: Boolean = false, strength: Float = 1f) {
    val hues = LocalEnergyHues.current
    val dark = isSystemInDarkTheme()
    val clock = rememberSurfaceClock()
    Canvas(modifier.testTag("energy-haze")) {
        val t = clock.floatValue
        val speed = if (state == HazeState.THINK) 3f else 1f
        drawGlow(0f, size.height, fromTop, hues, t * speed, (if (dark) 0.5f else 0.6f) * strength * hazeBreath(state, t))
    }
}

private fun DrawScope.wave(level: Float, t: Float): Path {
    val path = Path()
    val step = 5.dp.toPx()
    val amp = 1.dp.toPx()
    var x = 0f
    while (x <= size.width + step) {
        val xd = x / density
        val y = level + amp * (sin(xd / 19f + t * 1.3f) + 0.4f * sin(xd / 7f - t * 2f))
        if (x == 0f) path.moveTo(x, y) else path.lineTo(x, y)
        x += step
    }
    return path
}

private fun DrawScope.drawGlow(top: Float, bottom: Float, fromTop: Boolean, hues: EnergyHues, t: Float, alpha: Float) {
    if (alpha <= 0f || bottom <= top) return
    val shift = (t * 12.dp.toPx()) % (size.width * 2)
    val hue = Brush.linearGradient(
        listOf(hues.third, hues.first, hues.second),
        start = Offset(shift, 0f),
        end = Offset(shift + size.width, 0f),
        tileMode = TileMode.Mirror,
    )
    val a = alpha.coerceIn(0f, 1f)
    val ramp = listOf(0f to 0f, 0.45f to a * 0.25f, 0.8f to a * 0.7f, 1f to a)
    val stops = (if (fromTop) ramp.reversed().map { (f, v) -> 1f - f to v } else ramp)
        .map { (f, v) -> f to Color.Black.copy(alpha = v) }.toTypedArray()
    val bleed = 2f
    val layerTop = top - bleed
    val area = Size(size.width, bottom - top + bleed * 2)
    drawIntoCanvas { canvas ->
        canvas.saveLayer(androidx.compose.ui.geometry.Rect(Offset(0f, layerTop), area), Paint())
        drawRect(hue, topLeft = Offset(0f, layerTop), size = area)
        drawRect(
            Brush.verticalGradient(*stops, startY = top, endY = bottom),
            topLeft = Offset(0f, layerTop),
            size = area,
            blendMode = BlendMode.DstIn,
        )
        canvas.restore()
    }
}

private fun DrawScope.drawBloom(at: Offset, hues: EnergyHues, t: Float, alpha: Float) {
    val radius = (27 + 4 * sin(t * 3)).dp.toPx()
    val paint = Paint().apply {
        Brush.radialGradient(
            0f to hues.second.copy(alpha = 0.9f),
            0.5f to hues.first.copy(alpha = 0.35f),
            1f to hues.third.copy(alpha = 0f),
            center = at,
            radius = radius,
        ).applyTo(size, this, alpha)
        nativePaint.maskFilter = BlurMaskFilter(8.dp.toPx(), BlurMaskFilter.Blur.NORMAL)
    }
    drawIntoCanvas { it.drawCircle(at, radius, paint) }
}

private fun DrawScope.drawPlan(g: SurfaceGeometry, plan: List<PlanPoint>, muted: Color) {
    val path = Path()
    val points = listOf(PlanPoint(0, 0.0)) + plan.sortedBy { it.atMs } + PlanPoint(g.endMs, plan.maxOf { it.grams })
    points.forEachIndexed { i, p ->
        val o = Offset(g.x(p.atMs), g.y(p.grams))
        if (i == 0) path.moveTo(o.x, o.y) else path.lineTo(o.x, o.y)
    }
    val gap = 4.dp.toPx()
    drawPath(
        path,
        muted.copy(alpha = 0.45f),
        style = Stroke(1.2.dp.toPx(), cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(0.1f, gap))),
    )
}

private fun DrawScope.drawTargetPill(
    measurer: TextMeasurer,
    style: TextStyle,
    label: String,
    lineY: Float,
    tip: Offset,
    reached: Boolean,
    surface: Color,
    onSurface: Color,
    outline: Color,
    primary: Color,
    onPrimary: Color,
) {
    val text = measurer.measure(label, style.copy(color = if (reached) onPrimary else onSurface))
    val pad = 8.dp.toPx()
    val w = text.size.width + pad * 2
    val h = text.size.height + 4.dp.toPx()
    val x = size.width - w - 24.dp.toPx()
    val crowded = tip.x > x - pad && abs(tip.y - lineY) < h * 1.4f
    val y = if (crowded) lineY + 7.dp.toPx() else lineY - h - 6.dp.toPx()
    val radius = CornerRadius(h / 2, h / 2)
    drawRoundRect(if (reached) primary else surface, Offset(x, y), Size(w, h), radius)
    if (!reached) drawRoundRect(outline.copy(alpha = 0.25f), Offset(x, y), Size(w, h), radius, style = Stroke(1.dp.toPx()))
    drawText(text, topLeft = Offset(x + pad, y + (h - text.size.height) / 2))
}

private const val DEFAULT_POUR_GRAMS_PER_SECOND = 5.0
private const val LEVEL_EASE_MS = 300

fun planOf(steps: List<RecipeStep>): List<PlanPoint> {
    var grams = 0.0
    val points = mutableListOf<PlanPoint>()
    steps.forEachIndexed { i, step ->
        val target = step.targetWeightGrams?.takeIf { step.kind.pours && it > grams } ?: return@forEachIndexed
        val flow = step.targetFlowGramsPerSecond?.takeIf { it > 0 } ?: DEFAULT_POUR_GRAMS_PER_SECOND
        val end = steps.getOrNull(i + 1)?.targetAtMs?.takeIf { it > step.targetAtMs }
            ?: (step.targetAtMs + ((target - grams) / flow * 1000).toLong())
        points += PlanPoint(step.targetAtMs, grams)
        points += PlanPoint(end, target)
        grams = target
    }
    return points
}

@Composable
fun SendSweep(sent: Boolean, modifier: Modifier = Modifier) {
    val hues = LocalEnergyHues.current
    var wasSent by remember { mutableStateOf(sent) }
    var sweeping by remember { mutableStateOf(false) }
    LaunchedEffect(sent) {
        if (sent && !wasSent) sweeping = true
        wasSent = sent
    }
    if (!sweeping) return
    val still = animationsOff()
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) { if (!still) progress.animateTo(1f, tween(1100, easing = LinearEasing)) }
    Canvas(modifier.testTag("send-sweep")) {
        if (still || progress.value >= 1f) return@Canvas
        val band = size.width * 0.45f
        val x = -band + (size.width + band) * progress.value
        val fade = sin(progress.value * PI.toFloat())
        drawRect(
            Brush.horizontalGradient(
                listOf(Color.Transparent, hues.first.copy(alpha = 0.35f * fade), hues.second.copy(alpha = 0.45f * fade), hues.third.copy(alpha = 0.35f * fade), Color.Transparent),
                startX = x, endX = x + band,
            ),
        )
    }
}

fun scaleHaze(scale: ScaleState): HazeState? = when (scale) {
    ScaleState.Searching -> HazeState.IDLE
    ScaleState.Connecting -> HazeState.THINK
    is ScaleState.Connected -> HazeState.DONE
    else -> null
}
