package dev.mateux.caparao.ui.screens
import org.junit.experimental.categories.Category
import dev.mateux.caparao.RobolectricTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.mateux.caparao.R
import dev.mateux.caparao.model.ScaleError
import dev.mateux.caparao.model.ScaleState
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
abstract class ScreenEspressoSetupTests(lang: String, theme: String) : ScreenTestSupport(lang, theme) {

    @Test
    fun espressoTareTimesOut() {
        val scale = open("synthetic-espresso-guide", 0)
        scale.zeroOnTare = false
        click(R.string.mode_espresso)
        click(R.string.next)
        click(R.string.next)
        click(R.string.prepare_ready)
        compose.waitForIdle()
        playUntilShown(scale, R.string.taring, 15_000)
        playUntilShown(scale, R.string.tare_failed_title, 40_000)
        compose.onNodeWithText(text(R.string.tare_failed_hint)).assertIsDisplayed()
        scale.zeroOnTare = true
        click(R.string.retry)
        compose.waitForIdle()
        playUntilShown(scale, R.string.espresso_ready, 55_000)
        compose.onAllNodes(hasText(text(R.string.tare_failed_title))).assertCountEquals(0)

    }

    @Test
    fun espressoTareRetryNeedsAConnectedScale() {
        val scale = open("synthetic-espresso-guide", 0)
        scale.zeroOnTare = false
        click(R.string.mode_espresso)
        click(R.string.next)
        click(R.string.next)
        click(R.string.prepare_ready)
        compose.waitForIdle()
        playUntilShown(scale, R.string.tare_failed_title, 40_000)
        scale.state.value = ScaleState.Failed(ScaleError.CONNECTION_LOST, retrying = true)
        compose.waitForIdle()
        compose.onNodeWithText(text(R.string.retry)).assertIsNotEnabled()
        compose.onNodeWithText(text(R.string.tare_failed_title)).assertIsDisplayed()
        scale.state.value = ScaleState.Connected(battery = null)
        compose.waitForIdle()
        compose.onNodeWithText(text(R.string.retry)).assertIsEnabled()
    }

}

@Config(qualifiers = "en-w411dp-h891dp-notnight-xxhdpi")
class EspressoSetupEnLightTest : ScreenEspressoSetupTests("en", "light")
