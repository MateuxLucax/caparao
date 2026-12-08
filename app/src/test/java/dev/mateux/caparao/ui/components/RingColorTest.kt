package dev.mateux.caparao.ui.components

import dev.mateux.caparao.brew.RatioBand
import android.content.Context
import dev.mateux.caparao.ui.theme.Palette
import dev.mateux.caparao.ui.theme.colorScheme
import androidx.compose.ui.graphics.Color
import androidx.test.core.app.ApplicationProvider
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import androidx.compose.ui.graphics.luminance
import dev.mateux.caparao.brew.ratioBand
import androidx.compose.ui.graphics.lerp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.pow
import kotlin.math.sqrt

@RunWith(RobolectricTestRunner::class)
class RingColorTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val light = colorScheme(Palette.BRAND, dark = false)
    private val dark = colorScheme(Palette.BRAND, dark = true)

    @Test
    fun bothEdgesOfTheBandStayPrimary() {
        assertEquals(RatioBand.AT, ratioBand(1.9, 2.0))
        assertEquals(RatioBand.AT, ratioBand(2.1, 2.0))
        assertEquals(RatioBand.BELOW, ratioBand(1.89, 2.0))
        assertEquals(RatioBand.ABOVE, ratioBand(2.11, 2.0))
        assertEquals(RatioBand.AT, ratioBand(2.09, 2.2))
        assertEquals(RatioBand.AT, ratioBand(2.31, 2.2))
        assertEquals(RatioBand.BELOW, ratioBand(2.08, 2.2))
        assertEquals(RatioBand.ABOVE, ratioBand(2.32, 2.2))
    }

    @Test
    fun withoutARatioTheRingKeepsTheTargetsColour() {
        assertEquals(RatioBand.AT, ratioBand(null, 2.0))
    }

    @Test
    fun shortOfTheBandWearsTheMutedContainerOfEachTheme() {
        assertEquals(lerp(light.primaryContainer, light.primary, 0.4f), light.ringStroke(RatioBand.BELOW, dark = false))
        assertEquals(lerp(dark.primaryContainer, dark.primary, 0.4f), dark.ringStroke(RatioBand.BELOW, dark = true))
        assertEquals(light.primary, light.ringStroke(RatioBand.AT, dark = false))
        assertEquals(dark.primary, dark.ringStroke(RatioBand.AT, dark = true))
    }

    @Test
    fun pastTheBandTheLightThemeDarkensThePrimaryAndTheDarkThemeLightensIt() {
        val aboveLight = light.ringStroke(RatioBand.ABOVE, dark = false)
        val aboveDark = dark.ringStroke(RatioBand.ABOVE, dark = true)
        assertTrue(aboveLight.luminance() < light.primary.luminance())
        assertTrue(aboveDark.luminance() > dark.primary.luminance())
        assertTrue("light ${deltaE(aboveLight, light.primary)}", deltaE(aboveLight, light.primary) > 9.0)
        assertTrue("dark ${deltaE(aboveDark, dark.primary)}", deltaE(aboveDark, dark.primary) > 9.0)
    }

    @Test
    fun shortOfTheBandStaysVisibleAgainstTheTrackInBothThemes() {
        val onLight = deltaE(light.ringStroke(RatioBand.BELOW, dark = false), light.surfaceContainerHighest)
        val onDark = deltaE(dark.ringStroke(RatioBand.BELOW, dark = true), dark.surfaceContainerHighest)
        assertTrue("light $onLight", onLight > 15.0)
        assertTrue("dark $onDark", onDark > 15.0)
    }

    @Test
    fun theRatioNumberReadsOnTheSurfaceInEveryBandAndTheme() {
        for ((scheme, isDark) in listOf(light to false, dark to true)) {
            for (band in RatioBand.entries) {
                val text = scheme.ringStroke(band, isDark).readableOn(scheme.surface)
                assertTrue("$band ${contrast(text, scheme.surface)}", contrast(text, scheme.surface) >= 4.5f)
            }
        }
    }

    private fun deltaE(first: Color, second: Color): Double {
        val a = first.convert(ColorSpaces.CieLab)
        val b = second.convert(ColorSpaces.CieLab)
        return sqrt((a.red - b.red).pow(2) + (a.green - b.green).pow(2) + (a.blue - b.blue).pow(2)).toDouble()
    }
}
