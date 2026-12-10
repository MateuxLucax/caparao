package dev.mateux.caparao.ui.screens

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.mateux.caparao.R
import dev.mateux.caparao.RobolectricTest
import org.junit.Test
import org.junit.experimental.categories.Category
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@OptIn(ExperimentalTestApi::class)
@Category(RobolectricTest::class)
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
abstract class ScreensCapture(lang: String, theme: String) : ScreenTestSupport(lang, theme) {
    @Test
    fun homeReady() {
        open("press-ramp", 38_300)
        waitFor(R.string.mode_espresso)
        shot("home", "ready")
    }

    @Test
    fun homeIdle() {
        open("idle-5min", 0)
        waitFor(R.string.mode_espresso)
        shot("home", "idle")
    }

    @Test
    fun coffeeBagDetail() {
        openCoffeeBag()
        shot("coffees", "detail")
    }

    @Test
    fun settingsList() {
        open("idle-5min", 0)
        click(R.string.tab_settings)
        waitFor(R.string.section_scale)
        shot("settings", "list")
    }

    @Test
    fun settingsScale() {
        open("idle-5min", 0)
        click(R.string.tab_settings)
        click(R.string.section_scale)
        waitFor(R.string.reconnect)
        shot("settings", "scale")
    }

    @Test
    fun settingsServer() {
        open("idle-5min", 0)
        click(R.string.tab_settings)
        click(R.string.section_server)
        waitFor(R.string.server_url)
        shot("settings", "server")
    }
}

@Config(qualifiers = "en-w411dp-h891dp-notnight-xxhdpi")
class EnLightScreensCaptureTest : ScreensCapture("en", "light")

@Config(qualifiers = "pt-rBR-w411dp-h891dp-night-xxhdpi")
class PtBrDarkScreensCaptureTest : ScreensCapture("pt-BR", "dark")
