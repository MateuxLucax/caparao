package dev.mateux.caparao.ui.screens
import org.junit.experimental.categories.Category
import dev.mateux.caparao.RobolectricTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.mateux.caparao.R
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@OptIn(ExperimentalTestApi::class)
@Category(RobolectricTest::class)
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
abstract class ScreenHomeTests(lang: String, theme: String) : ScreenTestSupport(lang, theme) {
    @Test
    fun homeModeSelector() {
        open("press-ramp", 38_300)
        listOf(R.string.mode_manual, R.string.mode_filter, R.string.mode_espresso).forEach {
            compose.onNodeWithText(text(it)).assertIsDisplayed()
        }
    }

}

@Config(qualifiers = "en-w411dp-h891dp-notnight-xxhdpi")
class HomeEnLightTest : ScreenHomeTests("en", "light")
