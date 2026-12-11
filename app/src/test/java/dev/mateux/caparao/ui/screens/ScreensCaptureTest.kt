package dev.mateux.caparao.ui.screens

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.mateux.caparao.R
import dev.mateux.caparao.RobolectricTest
import dev.mateux.caparao.model.ScaleError
import dev.mateux.caparao.model.ScaleState
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestName
import org.junit.experimental.categories.Category
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@OptIn(ExperimentalTestApi::class)
@Category(RobolectricTest::class)
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
abstract class ScreensCapture(lang: String, theme: String) : ScreenTestSupport(lang, theme) {
    @get:Rule
    val test = TestName()

    protected open val onlyStates: Set<String>? = null

    @Before
    fun skipStatesOutsideTheVariant() {
        assumeTrue(onlyStates?.contains(test.methodName) ?: true)
    }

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
    fun homeSearching() {
        open("idle-5min", 0).state.value = ScaleState.Searching
        waitFor(R.string.home_scale_searching)
        shot("home", "searching")
    }

    @Test
    fun homeConnecting() {
        open("idle-5min", 0).state.value = ScaleState.Connecting
        waitFor(R.string.home_scale_connecting)
        shot("home", "connecting")
    }

    @Test
    fun homeDisconnected() {
        open("idle-5min", 0).state.value = ScaleState.Failed(ScaleError.CONNECTION_LOST, retrying = false)
        waitFor(R.string.home_scale_disconnected)
        shot("home", "disconnected")
    }

    @Test
    fun homeWeighing() {
        open("press-ramp", 42_500)
        waitFor(R.string.mode_espresso)
        shot("home", "weighing")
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
    @Test
    fun onboardingWelcome() {
        open("press-ramp", 38_300, onboardingDone = false)
        waitFor(R.string.welcome_title)
        shot("onboarding", "welcome")
    }

    @Test
    fun onboardingPermissions() {
        open("press-ramp", 38_300, onboardingDone = false)
        waitFor(R.string.welcome_title)
        click(R.string.get_started)
        waitFor(R.string.permissions_title)
        shot("onboarding", "permissions")
    }

    @Test
    fun filterCoffee() {
        seedCoffeeBags()
        open("synthetic-filter-lift", 0)
        click(R.string.mode_filter)
        waitFor(R.string.milestone_coffee)
        click(R.string.next)
        waitFor(R.string.coffee_step_title)
        shot("filter", "coffee")
    }

    @Test
    fun filterWeighing() {
        open("synthetic-filter-lift", 0)
        click(R.string.mode_filter)
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.free_brew)), 5_000)
        click(R.string.free_brew)
        click(R.string.next)
        compose.waitUntilAtLeastOneExists(hasTestTag("weigh-step-next"), 5_000)
        shot("filter", "weighing")
    }

    @Test
    fun filterBrewing() {
        val scale = filterFreeBrew()
        playUntilShown(scale, R.string.filter_ready, 7_000)
        shot("filter", "brewing")
    }

    @Test
    fun filterLive() {
        val scale = filterFreeBrew()
        playUntilShown(scale, R.string.filter_ready, 7_000)
        play(scale, 60_000)
        compose.waitForIdle()
        shot("filter", "live")
    }

    @Test
    fun filterSaved() {
        val scale = filterFreeBrew()
        playUntilShown(scale, R.string.filter_ready, 7_000)
        play(scale, 90_000)
        compose.onNode(hasText(text(R.string.done)) and hasClickAction()).performClick()
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.brew_saved)), 5_000)
        compose.waitForIdle()
        shot("filter", "saved")
    }

    @Test
    fun espressoDoseStep() {
        espressoDose()
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.free_brew)), 5_000)
        shot("espresso", "dose")
    }

    @Test
    fun espressoLiveShot() {
        espressoLive()
        shot("espresso", "live")
    }

    @Test
    fun espressoSaved() {
        espressoSummary()
        compose.onNode(hasText(text(R.string.discard)) and hasClickAction()).performScrollTo()
        compose.waitForIdle()
        shot("espresso", "saved")
    }

    @Test
    fun frenchPressBloom() {
        val scale = frenchPressSteep()
        play(scale, 30_000)
        compose.waitForIdle()
        shot("french-press", "bloom")
    }

    @Test
    fun frenchPressLift() {
        val scale = frenchPressSteep()
        play(scale, 241_500)
        compose.waitForIdle()
        shot("french-press", "lift")
    }

    @Test
    fun rating() {
        espressoSummary()
        compose.onNodeWithText(text(R.string.brew_rate_now)).performScrollTo().performClick()
        waitFor(R.string.brew_how_was_it)
        shot("brews", "rating")
    }

    @Test
    fun brewList() {
        linkBrew("brew-1", "bag-1", 18.0, rating = 4)
        linkBrew("brew-2", "bag-1", 18.0)
        open("idle-5min", 0)
        click(R.string.tab_brews)
        compose.waitUntilAtLeastOneExists(hasText(" ${text(R.string.unit_grams)} →", substring = true), 5_000)
        shot("brews", "list")
    }

    @Test
    fun brewDetail() {
        linkBrew("brew-1", "bag-1", 18.0, rating = 4)
        open("idle-5min", 0)
        click(R.string.tab_brews)
        compose.waitUntilAtLeastOneExists(hasText(" ${text(R.string.unit_grams)} →", substring = true), 5_000)
        compose.onAllNodes(hasText(" ${text(R.string.unit_grams)} →", substring = true))[0].performClick()
        waitForBrewDetail()
        shot("brews", "detail")
    }

    @Test
    fun recipeList() {
        open("press-ramp", 38_300)
        click(R.string.tab_recipes)
        compose.waitUntilAtLeastOneExists(hasText("V60 One and Done"), 5_000)
        shot("recipes", "list")
    }

    @Test
    fun recipeEditor() {
        openV60Editor()
        compose.waitForIdle()
        shot("recipes", "editor")
    }

    @Test
    fun coffeeList() {
        seedCoffeeBags()
        open("press-ramp", 38_300)
        click(R.string.tab_coffees)
        compose.waitUntilAtLeastOneExists(hasText("Caparaó natural", substring = true), 5_000)
        shot("coffees", "list")
    }

    @Test
    fun coffeeEmpty() {
        open("press-ramp", 38_300)
        click(R.string.tab_coffees)
        waitFor(R.string.coffees_empty)
        shot("coffees", "empty")
    }

    @Test
    fun coffeeKeyboard() {
        open("press-ramp", 38_300)
        click(R.string.tab_coffees)
        waitFor(R.string.coffees_empty)
        compose.onNodeWithContentDescription(text(R.string.coffee_add)).performClick()
        click(R.string.coffee_fill_by_hand)
        waitFor(R.string.coffee_step_coffee_text)
        compose.onNode(hasSetTextAction() and hasText(text(R.string.coffee_name))).performClick()
        showKeyboard()
        shot("coffees", "keyboard")
    }

    @Test
    fun analytics() {
        seedCoffeeBags()
        linkBrew("brew-1", "bag-1", 18.0, rating = 4)
        linkBrew("brew-2", "bag-1", 16.0, startedAt = FIXED_NOW - 86_400_000L)
        open("idle-5min", 0)
        compose.onNode(hasText(text(R.string.tab_analytics)) and isSelectable()).performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithText(text(R.string.analytics_nothing_today)).fetchSemanticsNodes().isEmpty() }
        shot("analytics", "week")
    }

    @Test
    fun settingsDiagnostics() {
        openDiagnosticsCard()
        waitFor(R.string.section_diagnostics)
        shot("settings", "diagnostics")
    }

    private fun filterFreeBrew(): SessionScale {
        val scale = open("synthetic-filter-lift", 0)
        click(R.string.mode_filter)
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.free_brew)), 5_000)
        click(R.string.free_brew)
        click(R.string.next)
        click(R.string.next)
        click(R.string.prepare_ready)
        playUntilShown(scale, R.string.taring, 2_000)
        return scale
    }
}

@Config(qualifiers = "en-w411dp-h891dp-notnight-xxhdpi")
class EnLightScreensCaptureTest : ScreensCapture("en", "light")

@Config(qualifiers = "pt-rBR-w411dp-h891dp-night-xxhdpi")
class PtBrDarkScreensCaptureTest : ScreensCapture("pt-BR", "dark")

@Config(qualifiers = "pt-rBR-w320dp-h640dp-night-xxhdpi")
class PtBrDarkSmallScreensCaptureTest : ScreensCapture("pt-BR", "dark-small") {
    override val onlyStates = setOf("homeReady", "filterLive", "espressoSaved", "coffeeBagDetail", "brewDetail", "settingsList")
}
