package dev.mateux.caparao.ui.screens
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.mateux.caparao.R
import dev.mateux.caparao.model.BrewMode
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText

@OptIn(ExperimentalTestApi::class)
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

    /** Each empty state is one line: the title alone, with no subtitle under it (#184). */
    @Test
    fun emptyStatesAreOneLine() {
        // Every mode seeds a built-in recipe, so the espresso list starts empty only once its seed is gone.
        runBlocking { recipes.recipes.first().filter { it.mode == BrewMode.ESPRESSO }.forEach { recipes.delete(it.id) } }
        open("press-ramp", 38_300)
        click(R.string.tab_brews)
        waitFor(R.string.brews_empty_title)
        compose.onNodeWithText(text(R.string.brews_empty_title)).assertIsDisplayed()
        click(R.string.tab_recipes)
        click(R.string.mode_espresso)
        waitFor(R.string.no_recipes_title)
        compose.onNodeWithText(text(R.string.no_recipes_title)).assertIsDisplayed()
        click(R.string.tab_coffees)
        waitFor(R.string.coffees_empty)
        compose.onNodeWithText(text(R.string.coffees_empty)).assertIsDisplayed()
        compose.waitForIdle()
        compose.onNodeWithContentDescription(text(R.string.coffee_add)).assertIsDisplayed()
    }

}

@Config(qualifiers = "en-w411dp-h891dp-notnight-xxhdpi")
class HomeEnLightTest : ScreenHomeTests("en", "light")

@Config(qualifiers = "pt-rBR-w411dp-h891dp-night-xxhdpi")
class HomePtBrDarkTest : ScreenHomeTests("pt-BR", "dark")

/** Home and the weigh step at a small phone (320 × 640 dp) in Brazilian Portuguese, whose copy runs longest. */
@OptIn(ExperimentalTestApi::class)
@Config(qualifiers = "pt-rBR-w320dp-h640dp-night-xxhdpi")
class HomeSmallScreenTest : ScreenTestSupport("pt-BR", "dark") {
    @Test
    fun weighStepFits() {
        open("synthetic-espresso", 0)
        click(R.string.mode_espresso)
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.free_brew)), 5_000)
        click(R.string.free_brew)
        click(R.string.next)
        val appBarClose = hasContentDescription(text(R.string.close_brew))
        val espressoTitle = hasText(text(R.string.mode_espresso))
        // Espresso shows its named milestone, not a step counter; TalkBack gets the current name as its description.
        val weighProgress = hasContentDescription(text(R.string.milestone_beans))
        val nextAction = hasTestTag("weigh-step-next")
        compose.waitUntilAtLeastOneExists(appBarClose, 5_000)
        compose.waitUntilAtLeastOneExists(espressoTitle, 5_000)
        compose.waitUntilAtLeastOneExists(weighProgress, 5_000)
        compose.waitUntilAtLeastOneExists(nextAction, 5_000)
        // The screen enters through a shared-axis transition; wait for Compose to settle before asserting.
        compose.waitForIdle()
        compose.onNode(appBarClose).assertIsDisplayed()
        compose.onNode(espressoTitle).assertIsDisplayed()
        compose.onNode(weighProgress).assertIsDisplayed()
        compose.onNode(nextAction).assertIsDisplayed()
        compose.waitForIdle()
    }

    /** The full Home selector and manual scale entry at compact 320 dp phone width. */
    @Test
    fun homeShowsEveryMode() {
        open("press-ramp", 38_300)
        listOf(R.string.mode_manual, R.string.mode_filter, R.string.mode_espresso, R.string.mode_french_press_short).forEach {
            compose.onNodeWithText(text(it)).assertIsDisplayed()
        }
        compose.waitForIdle()
    }
}
