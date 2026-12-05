package dev.mateux.caparao.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

@Composable
fun rememberFittingFontSize(
    texts: List<String>,
    widthsPx: List<Float>,
    style: TextStyle,
    maxSize: TextUnit,
    minRenderedSize: TextUnit,
    step: TextUnit,
): TextUnit? {
    val measurer = rememberTextMeasurer()
    val fontScale = LocalDensity.current.fontScale
    val minimumSize = (minRenderedSize.value / fontScale).sp
    return remember(texts, widthsPx, style, measurer, fontScale, maxSize, minRenderedSize, step) {
        fun fits(size: TextUnit): Boolean = texts.indices.all { i ->
            measurer.measure(AnnotatedString(texts[i]), style.copy(fontSize = size), maxLines = 1, softWrap = false).size.width <= widthsPx[i]
        }
        var size = maxSize
        while (!fits(size) && size.value > minimumSize.value) {
            size = (size.value - step.value).coerceAtLeast(minimumSize.value).sp
        }
        size.takeIf { fits(it) }
    }
}
