package dev.mateux.caparao.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import dev.mateux.caparao.model.BrewMode

enum class Palette { BRAND, ESPRESSO, FILTER, PRESS }

fun BrewMode?.palette(): Palette = when (this) {
    BrewMode.ESPRESSO -> Palette.ESPRESSO
    BrewMode.FILTER -> Palette.FILTER
    BrewMode.FRENCH_PRESS -> Palette.PRESS
    null -> Palette.BRAND
}

data class EnergyHues(val first: Color, val second: Color, val third: Color, val liquid: Color) {
    val all: List<Color> get() = listOf(first, second, third)
}

private data class Tones(
    val primary: Long,
    val onPrimary: Long,
    val primaryContainer: Long,
    val onPrimaryContainer: Long,
    val secondary: Long,
    val secondaryContainer: Long,
    val onSecondaryContainer: Long,
    val tertiary: Long,
    val tertiaryContainer: Long,
    val onTertiaryContainer: Long,
    val surface: Long,
    val lowest: Long,
    val low: Long,
    val container: Long,
    val high: Long,
    val highest: Long,
    val dim: Long,
    val onSurface: Long,
    val onSurfaceVariant: Long,
    val outline: Long,
    val outlineVariant: Long,
)

private fun Tones.light(): ColorScheme = lightColorScheme(
    primary = Color(primary),
    onPrimary = Color(onPrimary),
    primaryContainer = Color(primaryContainer),
    onPrimaryContainer = Color(onPrimaryContainer),
    inversePrimary = Color(primaryContainer),
    secondary = Color(secondary),
    onSecondary = Color(onPrimary),
    secondaryContainer = Color(secondaryContainer),
    onSecondaryContainer = Color(onSecondaryContainer),
    tertiary = Color(tertiary),
    onTertiary = Color(onPrimary),
    tertiaryContainer = Color(tertiaryContainer),
    onTertiaryContainer = Color(onTertiaryContainer),
    background = Color(surface),
    onBackground = Color(onSurface),
    surface = Color(surface),
    onSurface = Color(onSurface),
    surfaceVariant = Color(highest),
    onSurfaceVariant = Color(onSurfaceVariant),
    surfaceTint = Color(primary),
    inverseSurface = Color(onSurface),
    inverseOnSurface = Color(low),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    outline = Color(outline),
    outlineVariant = Color(outlineVariant),
    scrim = Color(0xFF000000),
    surfaceBright = Color(surface),
    surfaceContainer = Color(container),
    surfaceContainerHigh = Color(high),
    surfaceContainerHighest = Color(highest),
    surfaceContainerLow = Color(low),
    surfaceContainerLowest = Color(lowest),
    surfaceDim = Color(dim),
)

private fun Tones.dark(): ColorScheme = darkColorScheme(
    primary = Color(primary),
    onPrimary = Color(onPrimary),
    primaryContainer = Color(primaryContainer),
    onPrimaryContainer = Color(onPrimaryContainer),
    inversePrimary = Color(primaryContainer),
    secondary = Color(secondary),
    onSecondary = Color(onPrimary),
    secondaryContainer = Color(secondaryContainer),
    onSecondaryContainer = Color(onSecondaryContainer),
    tertiary = Color(tertiary),
    onTertiary = Color(onPrimary),
    tertiaryContainer = Color(tertiaryContainer),
    onTertiaryContainer = Color(onTertiaryContainer),
    background = Color(surface),
    onBackground = Color(onSurface),
    surface = Color(surface),
    onSurface = Color(onSurface),
    surfaceVariant = Color(highest),
    onSurfaceVariant = Color(onSurfaceVariant),
    surfaceTint = Color(primary),
    inverseSurface = Color(onSurface),
    inverseOnSurface = Color(container),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    outline = Color(outline),
    outlineVariant = Color(outlineVariant),
    scrim = Color(0xFF000000),
    surfaceBright = Color(highest),
    surfaceContainer = Color(container),
    surfaceContainerHigh = Color(high),
    surfaceContainerHighest = Color(highest),
    surfaceContainerLow = Color(low),
    surfaceContainerLowest = Color(lowest),
    surfaceDim = Color(surface),
)

private val WarmLight = Tones(
    primary = 0xFF8B3A1F, onPrimary = 0xFFFFFFFF, primaryContainer = 0xFFFFDBCF, onPrimaryContainer = 0xFF3A0B00,
    secondary = 0xFF77574B, secondaryContainer = 0xFFFFDBCF, onSecondaryContainer = 0xFF2C160D,
    tertiary = 0xFF6B5D2F, tertiaryContainer = 0xFFF4E1A7, onTertiaryContainer = 0xFF231B00,
    surface = 0xFFFBF9F7, lowest = 0xFFFFFFFF, low = 0xFFF6F2EF, container = 0xFFF1EDEA, high = 0xFFE8E3DF, highest = 0xFFE2DCD8, dim = 0xFFDDD8D4,
    onSurface = 0xFF1D1B1A, onSurfaceVariant = 0xFF5F5C59, outline = 0xFF85807B, outlineVariant = 0xFFCBC5C0,
)

private val WarmDark = Tones(
    primary = 0xFFFFB59D, onPrimary = 0xFF561F0A, primaryContainer = 0xFF6F2A12, onPrimaryContainer = 0xFFFFDBCF,
    secondary = 0xFFE7BDAE, secondaryContainer = 0xFF5D4035, onSecondaryContainer = 0xFFFFDBCF,
    tertiary = 0xFFD7C58D, tertiaryContainer = 0xFF524619, onTertiaryContainer = 0xFFF4E1A7,
    surface = 0xFF151312, lowest = 0xFF100E0D, low = 0xFF1C1918, container = 0xFF211E1C, high = 0xFF2C2826, highest = 0xFF373330, dim = 0xFF151312,
    onSurface = 0xFFE8E2DE, onSurfaceVariant = 0xFFACA59F, outline = 0xFF8F8984, outlineVariant = 0xFF4A4541,
)

private val FilterLight = Tones(
    primary = 0xFF1A5FD0, onPrimary = 0xFFFFFFFF, primaryContainer = 0xFFD9E2FF, onPrimaryContainer = 0xFF001945,
    secondary = 0xFF565E71, secondaryContainer = 0xFFDAE2F9, onSecondaryContainer = 0xFF131C2B,
    tertiary = 0xFF5B53A9, tertiaryContainer = 0xFFE4DFFF, onTertiaryContainer = 0xFF170F62,
    surface = 0xFFFAF9FB, lowest = 0xFFFFFFFF, low = 0xFFF4F3F6, container = 0xFFEFEDF0, high = 0xFFE6E4E8, highest = 0xFFE0DFE3, dim = 0xFFDAD9DD,
    onSurface = 0xFF1B1B1D, onSurfaceVariant = 0xFF5D5E66, outline = 0xFF7F808A, outlineVariant = 0xFFC6C6D0,
)

private val FilterDark = Tones(
    primary = 0xFFB0C6FF, onPrimary = 0xFF002D6E, primaryContainer = 0xFF00429C, onPrimaryContainer = 0xFFD9E2FF,
    secondary = 0xFFBEC6DC, secondaryContainer = 0xFF3E4759, onSecondaryContainer = 0xFFDAE2F9,
    tertiary = 0xFFC6BFFF, tertiaryContainer = 0xFF433A8F, onTertiaryContainer = 0xFFE4DFFF,
    surface = 0xFF131316, lowest = 0xFF0E0E11, low = 0xFF1A1A1D, container = 0xFF1F1F22, high = 0xFF2A2A2E, highest = 0xFF353539, dim = 0xFF131316,
    onSurface = 0xFFE4E2E5, onSurfaceVariant = 0xFFA9A8B2, outline = 0xFF8C8B95, outlineVariant = 0xFF46464F,
)

private val PressLight = FilterLight.copy(
    primary = 0xFF1F7A4A, primaryContainer = 0xFFA6F2C4, onPrimaryContainer = 0xFF002111,
    secondary = 0xFF4F6355, secondaryContainer = 0xFFD2E8D6, onSecondaryContainer = 0xFF0D1F14,
    tertiary = 0xFF3B6470, tertiaryContainer = 0xFFBFE9F8, onTertiaryContainer = 0xFF001F27,
)

private val PressDark = FilterDark.copy(
    primary = 0xFF8BD6A9, onPrimary = 0xFF003920, primaryContainer = 0xFF005232, onPrimaryContainer = 0xFFA6F2C4,
    secondary = 0xFFB6CCBA, secondaryContainer = 0xFF384B3E, onSecondaryContainer = 0xFFD2E8D6,
    tertiary = 0xFFA3CDDB, tertiaryContainer = 0xFF214C57, onTertiaryContainer = 0xFFBFE9F8,
)

fun colorScheme(palette: Palette, dark: Boolean): ColorScheme = when (palette) {
    Palette.BRAND, Palette.ESPRESSO -> if (dark) WarmDark.dark() else WarmLight.light()
    Palette.FILTER -> if (dark) FilterDark.dark() else FilterLight.light()
    Palette.PRESS -> if (dark) PressDark.dark() else PressLight.light()
}

fun energyHues(palette: Palette, dark: Boolean): EnergyHues = when (palette) {
    Palette.BRAND -> if (dark) {
        EnergyHues(Color(0xFFE89A6E), Color(0xFFF0C46C), Color(0xFFE3909B), Color(0xFF241F1C))
    } else {
        EnergyHues(Color(0xFFD9895F), Color(0xFFE9B65E), Color(0xFFD7848F), Color(0xFFF4ECE6))
    }
    Palette.ESPRESSO -> if (dark) {
        EnergyHues(Color(0xFFFF8A5C), Color(0xFFFFB347), Color(0xFFFF6F91), Color(0xFF2A1C18))
    } else {
        EnergyHues(Color(0xFFFF8A5C), Color(0xFFFFB347), Color(0xFFFF6F91), Color(0xFFF8E4DC))
    }
    Palette.FILTER -> if (dark) {
        EnergyHues(Color(0xFF4F9BFF), Color(0xFF9A8CFF), Color(0xFF3FD6F0), Color(0xFF1A2236))
    } else {
        EnergyHues(Color(0xFF3D8BFF), Color(0xFF8A7DFF), Color(0xFF2FC6E8), Color(0xFFE3E9FF))
    }
    Palette.PRESS -> if (dark) {
        EnergyHues(Color(0xFF3FD08F), Color(0xFFB6E85A), Color(0xFF3FD3C8), Color(0xFF18251E))
    } else {
        EnergyHues(Color(0xFF2FBF7F), Color(0xFFA6D84A), Color(0xFF33C3B8), Color(0xFFDDF0E4))
    }
}
