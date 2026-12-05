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

