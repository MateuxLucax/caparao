package dev.mateux.caparao.ui.screens
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.mateux.caparao.R
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performScrollTo
import dev.mateux.caparao.ui.Tab
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
abstract class ScreenOnboardingTests(lang: String, theme: String, compactOnly: Boolean = false) : ScreenTestSupport(lang, theme, compactOnly) {
    @Test
    fun onboardingAndEveryTab() {
        open("press-ramp", 38_300, onboardingDone = false)
        waitFor(R.string.welcome_title)
        compose.waitForIdle()
        click(R.string.get_started)
        compose.waitForIdle()
        click(R.string.skip)
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.scale_connected)), 5_000)
        compose.waitForIdle()
        click(R.string.next)
        compose.waitForIdle()
        click(R.string.skip)
        Tab.entries.forEach { tab ->
            click(tab.label)
            compose.waitForIdle()
        }
        // Each tab must show its distinctive content.
        click(R.string.tab_home)
        compose.waitUntilAtLeastOneExists(hasContentDescription(text(R.string.tare)), 5_000)
        compose.onNodeWithContentDescription(text(R.string.tare)).assertIsDisplayed()
        click(R.string.tab_recipes)
        compose.waitUntilAtLeastOneExists(hasText("V60"), 5_000)
        compose.onAllNodesWithText("V60").onFirst().assertIsDisplayed()
        click(R.string.tab_brews)
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.brews_empty_title)), 5_000)
        compose.onNodeWithText(text(R.string.brews_empty_title)).assertIsDisplayed()
        click(R.string.tab_settings)
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.section_diagnostics)), 5_000)
        compose.onNodeWithText(text(R.string.section_diagnostics)).performScrollTo().assertIsDisplayed()
        // The built-in V60 recipe in the editor: its name, then its method on the card.
        tapBack()
        click(R.string.tab_recipes)
        compose.onAllNodesWithText("V60").onFirst().performClick()
        // The recipe loads from the database off the main thread; wait until the form is there.
        waitFor(R.string.recipe_name)
        compose.waitForIdle()
    }

    /** Home with the Manual scale action selected and the existing controls visible. */
}

@Config(qualifiers = "en-w411dp-h891dp-notnight-xxhdpi")
class OnboardingEnLightTest : ScreenOnboardingTests("en", "light")

@Config(qualifiers = "en-w411dp-h891dp-night-xxhdpi")
class OnboardingEnDarkTest : ScreenOnboardingTests("en", "dark")

@Config(qualifiers = "pt-rBR-w411dp-h891dp-notnight-xxhdpi")
class OnboardingPtBrLightTest : ScreenOnboardingTests("pt-BR", "light")

@Config(qualifiers = "pt-rBR-w411dp-h891dp-night-xxhdpi")
class OnboardingPtBrDarkTest : ScreenOnboardingTests("pt-BR", "dark")

@Config(qualifiers = "en-w320dp-h640dp-notnight-xxhdpi")
class OnboardingSmallEnLightTest : ScreenOnboardingTests("en", "light", compactOnly = true)

@Config(qualifiers = "en-w320dp-h640dp-night-xxhdpi")
class OnboardingSmallEnDarkTest : ScreenOnboardingTests("en", "dark", compactOnly = true)

@Config(qualifiers = "pt-rBR-w320dp-h640dp-notnight-xxhdpi")
class OnboardingSmallPtBrLightTest : ScreenOnboardingTests("pt-BR", "light", compactOnly = true)

@Config(qualifiers = "pt-rBR-w320dp-h640dp-night-xxhdpi")
class OnboardingSmallPtBrDarkTest : ScreenOnboardingTests("pt-BR", "dark", compactOnly = true)
