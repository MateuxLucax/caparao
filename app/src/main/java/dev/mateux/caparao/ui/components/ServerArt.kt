package dev.mateux.caparao.ui.components

import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.PathParser

internal fun pathOf(commands: String): Path = PathParser().parsePathString(commands).toPath()

internal object ServerArt {
    fun bodyPath(top: Float): Path = pathOf("M46 $top L74 $top L74 64 Q74 66.5 75.5 68.5 L84.5 81 Q87 84.5 87 88 L87 90 Q87 96.5 80.5 96.5 L39.5 96.5 Q33 96.5 33 90 L33 88 Q33 84.5 35.5 81 L44.5 68.5 Q46 66.5 46 64 Z")

    val body by lazy { bodyPath(top = 60.5f) }

    val handle by lazy { pathOf("M74 69.5 L89 69.5 Q96 69.5 96 76.5 L96 80 Q96 87 89 87 L83 87") }
}
