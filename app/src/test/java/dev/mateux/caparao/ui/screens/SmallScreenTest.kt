package dev.mateux.caparao.ui.screens

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.mateux.caparao.R
import dev.mateux.caparao.data.local.BuiltInRecipes
import dev.mateux.caparao.data.local.CoffeeBagRepository
import dev.mateux.caparao.model.Brew
import dev.mateux.caparao.model.BrewMode
import dev.mateux.caparao.model.BrewTaste
import dev.mateux.caparao.model.CoffeeBag
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Layouts at a small phone (320 × 640 dp) in Brazilian Portuguese, whose copy runs longest: the screens that
 * leave out a picture or wrap their stats to fit. The other screen suites run at 411 dp.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "pt-rBR-w320dp-h640dp-night-xxhdpi")
class SmallScreenTest : ScreenTestSupport("pt-BR", "dark") {
    /** The summary card at 320 dp (#469): the three stats wrap instead of clipping, in pt-BR. */
    @Test
    fun coffeeSummaryFits() {
        val now = System.currentTimeMillis()
        runBlocking {
            CoffeeBagRepository(db.coffeeBags()).save(
                CoffeeBag("bag-1", "Caparaó natural", weightGrams = 250.0, createdAt = now, tastingNotes = listOf("Caramel")),
            )
            repeat(3) { index ->
                brews.save(
                    Brew(
                        "t$index", BrewMode.FILTER, now - (index + 1) * 1_000, 185_000, 20.0, 300.0, null, 1.6, 4.0,
                        interrupted = false, recipeName = "Melitta 102", bagId = "bag-1", rating = 4,
                        taste = BrewTaste.BALANCED, tastingNotesFound = listOf("Caramel"), ratedAt = now,
                    ),
                    emptyList(),
                )
            }
        }
        open("press-ramp", 38_300)
        click(R.string.tab_coffees)
        compose.waitUntilAtLeastOneExists(hasText("Caparaó natural", substring = true), 5_000)
        compose.onNodeWithText("Caparaó natural", substring = true).performClick()
        waitFor(R.string.coffee_summary_rating)
        // The tendency is the widest stat in pt-BR; it must stay fully inside the screen.
        val tendency = compose.onNodeWithText(text(R.string.coffee_tends_balanced))
        tendency.assertIsDisplayed()
        compose.waitForIdle()
        val rootWidth = compose.onRoot().fetchSemanticsNode().boundsInRoot.width
        val bounds = tendency.fetchSemanticsNode().boundsInRoot
        assertTrue("tendency clipped at 320dp: right=${bounds.right} > $rootWidth", bounds.right <= rootWidth + 0.5f)
        compose.onNodeWithText(text(R.string.coffee_summary_rating)).assertIsDisplayed()
        // The notes line proves the card renders at 320 dp, next to the wrapped stats.
        compose.onNodeWithText(
            context.getString(R.string.coffee_notes_found, context.getString(R.string.coffee_note_count, "Caramel", 3, 3)),
        ).assertIsDisplayed()
    }

    @Test
    fun portafilterPreparationFits() {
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
    fun filterPreparationFits() {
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
