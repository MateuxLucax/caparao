package dev.mateux.caparao.ui.theme

import android.provider.Settings
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp

@Composable
fun animationsOff(): Boolean {
    val context = LocalContext.current
    return remember { Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
}

object Motion {
    val EmphasizedDecelerate = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
    val EmphasizedAccelerate = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)
    val Standard = CubicBezierEasing(0.2f, 0f, 0f, 1f)

    const val SHORT_4 = 200
    const val MEDIUM_2 = 300
    const val MEDIUM_4 = 400

    fun <T> standard(durationMs: Int = SHORT_4): FiniteAnimationSpec<T> = tween(durationMs, easing = Standard)

    fun <T> standardOrSnap(still: Boolean, durationMs: Int = SHORT_4): FiniteAnimationSpec<T> =
        if (still) snap() else standard(durationMs)

    fun sharedAxisX(forward: Boolean, density: Density): ContentTransform {
        val offset = with(density) { 30.dp.roundToPx() }
        val enter: EnterTransition = slideInHorizontally(tween(MEDIUM_2, easing = EmphasizedDecelerate)) { if (forward) offset else -offset } +
            fadeIn(tween(MEDIUM_2 / 2, delayMillis = MEDIUM_2 / 4, easing = EmphasizedDecelerate))
        val exit: ExitTransition = slideOutHorizontally(tween(MEDIUM_2, easing = EmphasizedAccelerate)) { if (forward) -offset else offset } +
            fadeOut(tween(MEDIUM_2 / 4, easing = EmphasizedAccelerate))
        return enter togetherWith exit
    }

    fun springAxisX(forward: Boolean, density: Density): ContentTransform {
        val offset = with(density) { 48.dp.roundToPx() }
        val slide = spring(Spring.DampingRatioLowBouncy, Spring.StiffnessMediumLow, IntOffset.VisibilityThreshold)
        val enter: EnterTransition = slideInHorizontally(slide) { if (forward) offset else -offset } +
            fadeIn(tween(MEDIUM_2 / 2, delayMillis = MEDIUM_2 / 4, easing = EmphasizedDecelerate))
        val exit: ExitTransition = slideOutHorizontally(slide) { if (forward) -offset else offset } +
            fadeOut(tween(MEDIUM_2 / 4, easing = EmphasizedAccelerate))
        return enter togetherWith exit
    }

    fun fadeThrough(): ContentTransform =
        (fadeIn(tween(210, delayMillis = 90, easing = EmphasizedDecelerate)) + scaleIn(tween(210, delayMillis = 90, easing = EmphasizedDecelerate), initialScale = 0.92f)) togetherWith
            fadeOut(tween(90, easing = EmphasizedAccelerate))
}
