package dev.mateux.caparao.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import dev.mateux.caparao.model.BrewMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PaletteContrastTest {
    @Test
    fun everyTextRoleReadsOnItsSurfaceInEveryScheme() {
        val failures = Palette.entries.flatMap { palette ->
            listOf(false, true).flatMap { dark ->
                listOf(colorScheme(palette, dark), colorScheme(palette, dark).grayscaleChrome()).flatMap(::textPairs)
                    .filter { (_, fg, bg) -> contrast(fg, bg) < 4.5 }
                    .map { (role) -> "$palette ${if (dark) "dark" else "light"} $role" }
            }
        }
        assertTrue(failures.joinToString(), failures.isEmpty())
    }

    @Test
    fun eachModeHasItsOwnPrimary() {
        val primaries = listOf(BrewMode.ESPRESSO, BrewMode.FILTER, BrewMode.FRENCH_PRESS).map { colorScheme(it.palette(), dark = false).primary }
        assertEquals(primaries.size, primaries.toSet().size)
        assertEquals(colorScheme(Palette.BRAND, false).primary, colorScheme(null.palette(), false).primary)
    }

    private fun textPairs(c: ColorScheme) = listOf(
        Triple("onPrimary", c.onPrimary, c.primary),
        Triple("onPrimaryContainer", c.onPrimaryContainer, c.primaryContainer),
        Triple("onSecondaryContainer", c.onSecondaryContainer, c.secondaryContainer),
        Triple("onTertiaryContainer", c.onTertiaryContainer, c.tertiaryContainer),
        Triple("onSurface", c.onSurface, c.surface),
        Triple("onSurfaceVariant", c.onSurfaceVariant, c.surface),
        Triple("onSurfaceVariant on container", c.onSurfaceVariant, c.surfaceContainer),
        Triple("onSurfaceVariant on high", c.onSurfaceVariant, c.surfaceContainerHigh),
        Triple("primary on surface", c.primary, c.surface),
        Triple("primary on container", c.primary, c.surfaceContainer),
        Triple("onErrorContainer", c.onErrorContainer, c.errorContainer),
    )

    private fun contrast(a: Color, b: Color): Double {
        val hi = maxOf(a.luminance(), b.luminance()) + 0.05
        val lo = minOf(a.luminance(), b.luminance()) + 0.05
        return (hi / lo).toDouble()
    }
}
