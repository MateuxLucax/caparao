package dev.mateux.caparao.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import dev.mateux.caparao.ui.theme.animationsOff

/** The brew readout's smooth open ring, emptying as the wait runs out. */
@Composable
fun CountdownRing(progress: Float, color: Color, centerContent: @Composable () -> Unit = {}) {
    val still = animationsOff()
    val shown by animateFloatAsState(
        progress,
        if (still) snap() else tween(200, easing = LinearEasing),
        label = "ring",
    )
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    Box(Modifier.size(160.dp).testTag("countdown-ring"), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val strokeWidth = 12.dp.toPx()
            val inset = strokeWidth / 2
            val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
            val arcTopLeft = Offset(inset, inset)
            val style = Stroke(strokeWidth, cap = StrokeCap.Round)
            drawArc(track, 135f, 270f, false, arcTopLeft, arcSize, style = style)
            val remaining = 1f - shown
            if (remaining > 0.005f) {
                drawArc(color, 135f, 270f * remaining, false, arcTopLeft, arcSize, style = style)
            }
        }
        centerContent()
    }
}
