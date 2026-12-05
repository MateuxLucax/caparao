package dev.mateux.caparao.ui.screens
import android.os.Looper
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.mateux.caparao.R
import dev.mateux.caparao.data.local.BuiltInRecipes
import dev.mateux.caparao.model.BrewMode
import dev.mateux.caparao.model.ScaleError
import dev.mateux.caparao.model.ScaleState
import androidx.compose.ui.test.performScrollTo
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.util.concurrent.TimeUnit

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
abstract class ScreenEspressoSetupTests(lang: String, theme: String, compactOnly: Boolean = false) : ScreenTestSupport(lang, theme, compactOnly) {
    @Test
    fun smallScreenPortafilter() {
        assumeTrue("small-screen variant only", context.resources.configuration.screenWidthDp == 320 && context.resources.configuration.screenHeightDp == 640)
        open("synthetic-espresso-guide", 0)
        click(R.string.mode_espresso)
        compose.waitUntilAtLeastOneExists(hasText("Espresso Oster") and isSelectable(), 5_000)
        compose.onNode(hasText("Espresso Oster") and isSelectable()).performClick()
        click(R.string.next)
        click(R.string.next)
        waitForPreparation()
        compose.onNodeWithTag("portafilter-picture").assertDoesNotExist()
        compose.onNodeWithTag("prep-dose").assertIsDisplayed()
        compose.onNodeWithTag("prep-step-rdt").assertIsDisplayed()
        compose.onNodeWithTag("prep-next").assertIsDisplayed().assertIsEnabled()
        walkPreparation()
        compose.onNodeWithTag("prep-ready").assertIsDisplayed().assertIsEnabled()
    }

    /** At 640 dp tall, the filter picture is omitted so the five rows and Ready fit without scrolling. */
    @Test
    fun smallScreenFilterPrepare() {
        assumeTrue("small-screen variant only", context.resources.configuration.screenWidthDp == 320 && context.resources.configuration.screenHeightDp == 640)
        settings.setLastRecipeId(BrewMode.FILTER, BuiltInRecipes.V60_ID)
        open("synthetic-filter-lift", 0)
        click(R.string.mode_filter)
        compose.waitUntilAtLeastOneExists(hasText("V60 One and Done") and isSelectable(), 5_000)
        compose.onNode(hasText("V60 One and Done") and isSelectable()).performScrollTo().performClick()
        click(R.string.next)
        click(R.string.next)
        waitForPreparation()
        compose.onNodeWithTag("filter-picture").assertDoesNotExist()
        compose.onNodeWithTag("prep-dose").assertIsDisplayed()
        compose.onNodeWithTag("prep-next").assertIsDisplayed().assertIsEnabled()
        repeat(3) { compose.onNodeWithTag("prep-next").performClick() }
        compose.waitUntilAtLeastOneExists(hasTestTag("rinse-ring"), 5_000)
        listOf("rinse-ring", "rinse-less", "rinse-more", "prep-next").forEach { compose.onNodeWithTag(it).assertIsDisplayed() }
        walkPreparation()
        compose.onNodeWithTag("prep-ready").assertIsDisplayed().assertIsEnabled()
    }

    /**
     * The cup lands at 8 s but the scale never reads zero: taring times out after the retry and shows the error. Retry
     * with the scale zeroing again tares, and the guide carries on to the first drop.
     */
    /**
     * The cup lands at 8 s but the scale never reads zero: taring times out after the retry and shows the error. Retry
     * with the scale zeroing again tares, and the guide carries on to the first drop.
     */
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

    /**
     * The same espresso path with animations on (#194): the cup lands, the tare rolls the weight to zero and the first
     * drop falls. The milestone, weight, timer and flow stay on screen through each stage. The ring's open state is
     * covered by ScaleReadoutRingTest, since the Canvas has no semantics to query here.
     */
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

    /** #182 D1: the dose stays editable with a quiet Connecting line while no scale is connected. */
    @Test
    fun doseWithoutAScaleShowsConnecting() {
        val scale = open("synthetic-espresso", 0)
        click(R.string.mode_espresso)
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.free_brew)), 5_000)
        click(R.string.free_brew)
        compose.waitForIdle()
        // Home opens a brew only with a scale, so the scale drops once the dose is on screen (#182).
        scale.state.value = ScaleState.Idle
        compose.waitForIdle()
        compose.onNodeWithText(text(R.string.scale_connecting)).assertIsDisplayed()
        compose.onAllNodes(hasText(text(R.string.error_not_found))).assertCountEquals(0)
    }

    /** #182 B1 and B2: Next waits with Connecting and is disabled; when the scale connects the weighing opens by itself. */
    @Test
    fun nextWithoutAScaleWaitsThenContinuesWhenItConnects() {
        val scale = open("synthetic-espresso", 0)
        click(R.string.mode_espresso)
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.free_brew)), 5_000)
        click(R.string.free_brew)
        compose.waitForIdle()
        // Home opens a brew only with a scale, so the scale drops once the dose is on screen (#182).
        scale.state.value = ScaleState.Idle
        compose.waitForIdle()
        click(R.string.next)
        compose.waitForIdle()
        compose.onNodeWithText(text(R.string.next)).assertIsNotEnabled()
        compose.onNodeWithText(text(R.string.scale_connecting)).assertIsDisplayed()

        scale.state.value = ScaleState.Connected(battery = null)

        compose.waitUntilAtLeastOneExists(hasTestTag("weigh-step-next"), 5_000)
        compose.onAllNodes(hasText(text(R.string.scale_connecting))).assertCountEquals(0)
    }

    /** #182 B3: after ten seconds without a scale the card says so, with Retry; a scale that connects later still continues. */
    @Test
    fun aScaleThatNeverConnectsShowsNotFoundAndStillContinuesWhenItConnects() {
        val scale = open("synthetic-espresso", 0)
        click(R.string.mode_espresso)
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.free_brew)), 5_000)
        click(R.string.free_brew)
        compose.waitForIdle()
        // Home opens a brew only with a scale, so the scale drops once the dose is on screen (#182).
        scale.state.value = ScaleState.Idle
        compose.waitForIdle()
        click(R.string.next)
        shadowOf(Looper.getMainLooper()).idleFor(10, TimeUnit.SECONDS)
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.error_not_found)), 5_000)
        compose.onNodeWithText(text(R.string.hint_not_found)).assertIsDisplayed()
        compose.onNodeWithText(text(R.string.retry)).assertIsEnabled()

        scale.state.value = ScaleState.Connected(battery = null)

        compose.waitUntilAtLeastOneExists(hasTestTag("weigh-step-next"), 5_000)
        compose.onAllNodes(hasText(text(R.string.error_not_found))).assertCountEquals(0)
    }

    /** A filter brew: taring, pouring, brewing, then the server lifted and Done; its summary and chart. */
}

@Config(qualifiers = "en-w411dp-h891dp-notnight-xxhdpi")
class EspressoSetupEnLightTest : ScreenEspressoSetupTests("en", "light")

@Config(qualifiers = "en-w411dp-h891dp-night-xxhdpi")
class EspressoSetupEnDarkTest : ScreenEspressoSetupTests("en", "dark")

@Config(qualifiers = "pt-rBR-w411dp-h891dp-notnight-xxhdpi")
class EspressoSetupPtBrLightTest : ScreenEspressoSetupTests("pt-BR", "light")

@Config(qualifiers = "pt-rBR-w411dp-h891dp-night-xxhdpi")
class EspressoSetupPtBrDarkTest : ScreenEspressoSetupTests("pt-BR", "dark")

@Config(qualifiers = "en-w320dp-h640dp-notnight-xxhdpi")
class EspressoSetupSmallEnLightTest : ScreenEspressoSetupTests("en", "light", compactOnly = true)

@Config(qualifiers = "en-w320dp-h640dp-night-xxhdpi")
class EspressoSetupSmallEnDarkTest : ScreenEspressoSetupTests("en", "dark", compactOnly = true)

@Config(qualifiers = "pt-rBR-w320dp-h640dp-notnight-xxhdpi")
class EspressoSetupSmallPtBrLightTest : ScreenEspressoSetupTests("pt-BR", "light", compactOnly = true)

@Config(qualifiers = "pt-rBR-w320dp-h640dp-night-xxhdpi")
class EspressoSetupSmallPtBrDarkTest : ScreenEspressoSetupTests("pt-BR", "dark", compactOnly = true)
