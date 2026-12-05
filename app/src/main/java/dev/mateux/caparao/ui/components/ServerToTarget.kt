package dev.mateux.caparao.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import dev.mateux.caparao.ui.components.CupArt.drawServer

/** Filter pours fill the server with the step's color; the color is the only target cue (#208). */
@Composable
fun ServerToTarget(fill: Float, water: Color) {
    val colors = MaterialTheme.colorScheme
    Box(Modifier.size(160.dp).testTag("guided-cup")) {
        Canvas(Modifier.fillMaxSize().testTag("guided-server")) {
            drawServer(
                Rect(0f, 0f, size.width, size.height),
                body = colors.surfaceContainerHighest,
                handle = colors.outlineVariant,
                water = water,
                fill = fill,
            )
        }
    }
}
