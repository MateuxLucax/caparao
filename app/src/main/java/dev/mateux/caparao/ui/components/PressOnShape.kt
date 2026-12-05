package dev.mateux.caparao.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import dev.mateux.caparao.ui.theme.Spacing
import dev.mateux.caparao.ui.theme.animationsOff

const val STEEP_TURN_MS = 24_000

/**
 * The press on a slowly turning morphing shape, shared by the steep, the deadline and serving (#302). [index] picks the
 * shape, [scale] reads the caller's breath or pulse and [plunger] lowers the mesh; the shape holds still with animations off.
 */
@Composable
fun PressOnShape(index: Int, scale: () -> Float, coffee: Color, shapeTag: String, modifier: Modifier = Modifier, plunger: Float = 0f) {
    // The turn and the scale are read in the layer only, so they redraw the shape without recomposing the screen.
    val turn = if (animationsOff()) null else {
        val transition = rememberInfiniteTransition(label = "pressShapeTurn")
        transition.animateFloat(0f, 360f, infiniteRepeatable(tween(STEEP_TURN_MS, easing = LinearEasing)), label = "turn")
    }
    Box(Modifier.padding(vertical = Spacing.small).size(136.dp), contentAlignment = Alignment.Center) {
        MorphingShape(
            index,
            Modifier.matchParentSize().graphicsLayer {
                rotationZ = turn?.value ?: 0f
                val s = scale()
                scaleX = s
                scaleY = s
            }.testTag(shapeTag),
            MaterialTheme.colorScheme.primaryContainer,
        )
        PressOnScale(1f, coffee, modifier, plunger = plunger, lid = true, size = 80.dp, showScale = false)
    }
}
