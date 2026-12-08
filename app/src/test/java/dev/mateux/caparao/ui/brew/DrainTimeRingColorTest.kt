package dev.mateux.caparao.ui.brew

import android.content.Context
import dev.mateux.caparao.ui.theme.Palette
import dev.mateux.caparao.ui.theme.colorScheme
import androidx.test.core.app.ApplicationProvider
import dev.mateux.caparao.brew.RatioBand
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import dev.mateux.caparao.ui.components.contrast
import dev.mateux.caparao.ui.components.readableOn
import dev.mateux.caparao.ui.components.ringStroke
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@RunWith(RobolectricTestRunner::class)
class DrainTimeRingColorTest {
    @Test
    fun drainBarUsesRingColorsAndReadableTextInBothThemes() {
        val cases = listOf(
            BrewUiState.Window.BEFORE to RatioBand.BELOW,
            BrewUiState.Window.INSIDE to RatioBand.AT,
            BrewUiState.Window.PAST to RatioBand.ABOVE,
        )
        val context = ApplicationProvider.getApplicationContext<Context>()
        for ((scheme, dark) in listOf(colorScheme(Palette.BRAND, dark = false) to false, colorScheme(Palette.BRAND, dark = true) to true)) {
            for ((window, band) in cases) {
                val actual = drainTimeRingColors(scheme, window, dark)
                assertEquals("$window in dark=$dark", scheme.ringStroke(band, dark), actual.stroke)
                assertEquals("$window text in dark=$dark", actual.stroke.readableOn(scheme.surface), actual.text)
                assertTrue("$window contrast in dark=$dark", contrast(actual.text, scheme.surface) >= 4.5f)
            }
        }
    }
}
