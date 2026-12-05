package dev.mateux.caparao.ui.theme

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import dev.mateux.caparao.R
import kotlin.math.roundToInt

val RobotoFlex = FontFamily(
    listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold).map {
        Font(R.font.roboto_flex, it, variationSettings = FontVariation.Settings(FontVariation.weight(it.weight)))
    },
)

val AppTypography = Typography().run {
    copy(
        displayLarge = displayLarge.copy(fontFamily = RobotoFlex),
        displayMedium = displayMedium.copy(fontFamily = RobotoFlex),
        displaySmall = displaySmall.copy(fontFamily = RobotoFlex),
        headlineLarge = headlineLarge.copy(fontFamily = RobotoFlex),
        headlineMedium = headlineMedium.copy(fontFamily = RobotoFlex),
        headlineSmall = headlineSmall.copy(fontFamily = RobotoFlex),
        titleLarge = titleLarge.copy(fontFamily = RobotoFlex),
        titleMedium = titleMedium.copy(fontFamily = RobotoFlex),
        titleSmall = titleSmall.copy(fontFamily = RobotoFlex),
        bodyLarge = bodyLarge.copy(fontFamily = RobotoFlex),
        bodyMedium = bodyMedium.copy(fontFamily = RobotoFlex),
        bodySmall = bodySmall.copy(fontFamily = RobotoFlex),
        labelLarge = labelLarge.copy(fontFamily = RobotoFlex),
        labelMedium = labelMedium.copy(fontFamily = RobotoFlex),
        labelSmall = labelSmall.copy(fontFamily = RobotoFlex),
        titleLargeEmphasized = titleLargeEmphasized.copy(fontFamily = RobotoFlex, fontWeight = FontWeight.Bold),
        titleMediumEmphasized = titleMediumEmphasized.copy(fontFamily = RobotoFlex, fontWeight = FontWeight.SemiBold),
        titleSmallEmphasized = titleSmallEmphasized.copy(fontFamily = RobotoFlex, fontWeight = FontWeight.SemiBold),
        labelLargeEmphasized = labelLargeEmphasized.copy(fontFamily = RobotoFlex, fontWeight = FontWeight.SemiBold),
        labelMediumEmphasized = labelMediumEmphasized.copy(fontFamily = RobotoFlex, fontWeight = FontWeight.SemiBold),
        labelSmallEmphasized = labelSmallEmphasized.copy(fontFamily = RobotoFlex, fontWeight = FontWeight.SemiBold),
    )
}

val TabularFlex = TextStyle(fontFamily = RobotoFlex, fontFeatureSettings = "tnum")

val RowTitle = TextStyle(fontFamily = RobotoFlex, fontWeight = FontWeight.SemiBold)
val RowDetail = TextStyle(fontFamily = RobotoFlex)
val SectionHeading = TextStyle(fontFamily = RobotoFlex, fontWeight = FontWeight.SemiBold)
val Figure = TextStyle(fontFamily = RobotoFlex, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum")

val WeightReadout = TextStyle(fontSize = 64.sp)
val WeightReadoutLarge = TextStyle(fontSize = 120.sp)
val ChartLabel = TextStyle(fontSize = 11.sp)
val GuideLabel = TextStyle(letterSpacing = 0.sp)

private val flexCache = mutableMapOf<Pair<Int, Int>, FontFamily>()

fun flex(weight: Int, width: Int = 100): TextStyle {
    val w = weight.coerceIn(100, 1000)
    val family = flexCache.getOrPut(w to width) {
        FontFamily(
            Font(
                R.font.roboto_flex,
                FontWeight(w),
                variationSettings = FontVariation.Settings(FontVariation.weight(w), FontVariation.width(width.toFloat())),
            ),
        )
    }
    return TextStyle(fontFamily = family, fontWeight = FontWeight(w), fontFeatureSettings = "tnum")
}

@Composable
fun animatedFlex(weight: Int, width: Int = 100): TextStyle {
    val spec = spring<Float>(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow)
    val w by animateFloatAsState(weight.toFloat(), spec, label = "wght")
    val wd by animateFloatAsState(width.toFloat(), spec, label = "wdth")
    return flex((w / 20).roundToInt() * 20, (wd / 5).roundToInt() * 5)
}
