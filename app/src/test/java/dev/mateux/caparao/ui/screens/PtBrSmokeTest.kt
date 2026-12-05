package dev.mateux.caparao.ui.screens

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import dev.mateux.caparao.R
import dev.mateux.caparao.data.local.BuiltInRecipes
import dev.mateux.caparao.data.local.CoffeeBagRepository
import dev.mateux.caparao.model.Brew
import dev.mateux.caparao.model.BrewMode
import dev.mateux.caparao.model.BrewTaste
import dev.mateux.caparao.model.CoffeeBag
import dev.mateux.caparao.ui.Tab
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.annotation.Config

@OptIn(ExperimentalTestApi::class)
@Config(qualifiers = "pt-rBR-w320dp-h640dp-night-xxhdpi")
class PtBrSmokeTest : ScreenTestSupport("pt-BR", "dark") {
    @Test
    fun weighStepFits() {
        open("synthetic-espresso", 0)
        click(R.string.mode_espresso)
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.free_brew)), 5_000)
        click(R.string.free_brew)
        click(R.string.next)
        val appBarClose = hasContentDescription(text(R.string.close_brew))
        val espressoTitle = hasText(text(R.string.mode_espresso))
        val weighProgress = hasContentDescription(text(R.string.milestone_beans))
        val nextAction = hasTestTag("weigh-step-next")
        compose.waitUntilAtLeastOneExists(appBarClose, 5_000)
        compose.waitUntilAtLeastOneExists(espressoTitle, 5_000)
        compose.waitUntilAtLeastOneExists(weighProgress, 5_000)
        compose.waitUntilAtLeastOneExists(nextAction, 5_000)
        compose.waitForIdle()
        compose.onNode(appBarClose).assertIsDisplayed()
        compose.onNode(espressoTitle).assertIsDisplayed()
        compose.onNode(weighProgress).assertIsDisplayed()
        compose.onNode(nextAction).assertIsDisplayed()
        compose.waitForIdle()
    }

    @Test
    fun homeShowsEveryMode() {
        open("press-ramp", 38_300)
        listOf(R.string.mode_manual, R.string.mode_filter, R.string.mode_espresso, R.string.mode_french_press_short).forEach {
            compose.onNodeWithText(text(it)).assertIsDisplayed()
        }
        compose.waitForIdle()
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

    @Test
    fun filterPreparationFits() {
        settings.brew.setLastRecipeId(BrewMode.FILTER, BuiltInRecipes.V60_ID)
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
        val tendency = compose.onNodeWithText(text(R.string.coffee_tends_balanced))
        tendency.assertIsDisplayed()
        compose.waitForIdle()
        val rootWidth = compose.onRoot().fetchSemanticsNode().boundsInRoot.width
        val bounds = tendency.fetchSemanticsNode().boundsInRoot
        assertTrue("tendency clipped at 320dp: right=${bounds.right} > $rootWidth", bounds.right <= rootWidth + 0.5f)
        compose.onNodeWithText(text(R.string.coffee_summary_rating)).assertIsDisplayed()
        compose.onNodeWithText(
            context.getString(R.string.coffee_notes_found, context.getString(R.string.coffee_note_count, "Caramel", 3, 3)),
        ).assertIsDisplayed()
    }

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
        tapBack()
        click(R.string.tab_recipes)
        compose.onAllNodesWithText("V60").onFirst().performClick()
        waitFor(R.string.recipe_name)
        compose.waitForIdle()
    }
}
