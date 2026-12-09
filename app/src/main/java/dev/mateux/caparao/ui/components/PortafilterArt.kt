package dev.mateux.caparao.ui.components

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate

object PortafilterArt {
    private val basket by lazy { pathOf("M11 40 L49 40 L46.5 52 Q45.8 56 42 56 L18 56 Q14.2 56 13.5 52 Z") }
    private val spouts by lazy { pathOf("M16 70 L16 65 Q16 60.5 20.5 60.5 L39.5 60.5 Q44 60.5 44 65 L44 70 Q44 71.5 42.5 71.5 L40 71.5 Q38.5 71.5 38.5 70 L38.5 66 L21.5 66 L21.5 70 Q21.5 71.5 20 71.5 L17.5 71.5 Q16 71.5 16 70 Z") }
    private val handleShape by lazy { pathOf("M58 40.6 L92 38.2 Q98 37.8 98 43.5 L98 47.5 Q98 53 92 52.6 L58 50 Q56 49.8 56 48 L56 42.6 Q56 40.8 58 40.6 Z") }

    fun DrawScope.drawPortafilter(metal: Color, handle: Color) {
        val artWidth = 95f
        val artHeight = 37.5f
        val unit = size.width * 0.68f / artWidth
        val left = (size.width - artWidth * unit) / 2f - 3f * unit
        val top = (size.height - artHeight * unit) / 2f - 34f * unit

        translate(left, top) {
            scale(unit, pivot = Offset.Zero) {
                drawRoundRect(metal, Offset(3f, 35.7f), Size(54f, 3.6f), CornerRadius(1.8f))
                drawRoundRect(metal, Offset(8f, 34f), Size(44f, 7f), CornerRadius(3.5f))
                drawPath(basket, metal)
                drawRoundRect(metal, Offset(25.5f, 55f), Size(9f, 6f), CornerRadius(1f))
                drawPath(spouts, metal)
                drawRoundRect(metal, Offset(44f, 41.5f), Size(16f, 7.5f), CornerRadius(1f))
                drawPath(handleShape, handle)
            }
        }
    }
}
