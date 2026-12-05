package dev.mateux.caparao.ui.screens
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertTextEquals
import dev.mateux.caparao.data.local.BagRecipeAdjustmentRepository
import androidx.compose.ui.test.performTextReplacement
import android.provider.Settings
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isOn
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.semantics.SemanticsActions
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.mateux.caparao.R
import dev.mateux.caparao.data.local.BuiltInRecipes
import dev.mateux.caparao.model.BrewMode
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.performScrollTo
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.cancel
import dev.mateux.caparao.data.local.BrewPrefs
import dev.mateux.caparao.ui.format.Format
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
abstract class ScreenEspressoTests(lang: String, theme: String) : ScreenTestSupport(lang, theme) {
    @Test
    fun espresso() {
        val scale = open("synthetic-espresso", 0)
        click(R.string.mode_espresso)
        compose.waitForIdle()
        click(R.string.next)
        compose.waitForIdle()
        click(R.string.next)
        click(R.string.prepare_ready)
        play(scale, 21_000)
        compose.waitForIdle()
        playUntilShown(scale, R.string.brew_saved, 60_000)
        compose.waitForIdle()
        compose.onNode(hasText(text(R.string.done)) and hasClickAction()).performSemanticsAction(SemanticsActions.OnClick)
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.tab_brews)), 5_000)
        compose.onNodeWithText(text(R.string.tab_brews)).performSemanticsAction(SemanticsActions.OnClick)
        compose.waitUntilAtLeastOneExists(hasText(" ${text(R.string.unit_grams)} →", substring = true), 5_000)
        compose.onAllNodes(hasText(" ${text(R.string.unit_grams)} →", substring = true))[0].performSemanticsAction(SemanticsActions.OnClick)
        waitFor(R.string.delete)
        compose.waitForIdle()
    }

    @Test
    fun savedSummaryShowsReminderInsteadOfRatingForm() {
        settings.ratingReminder.remindToRate = true
        espressoSummary()
        compose.onNodeWithText(text(R.string.brew_saved)).assertIsDisplayed()
        compose.onNodeWithText(text(R.string.brew_coffee)).assertDoesNotExist()
        compose.onNodeWithText(text(R.string.brew_rating)).assertDoesNotExist()
        compose.onNodeWithText(text(R.string.recipe_notes)).assertDoesNotExist()
        compose.onNodeWithText(text(R.string.brew_rate_now)).assertIsDisplayed()
        compose.onNodeWithText(text(R.string.brew_remind_to_rate)).assertIsDisplayed()
        assertTrue(settings.ratingReminder.remindToRate)
        compose.onNode(isToggleable() and isOn()).performClick()
        assertFalse(settings.ratingReminder.remindToRate)
        tapBack()
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.tab_brews)), 5_000)
        compose.onNodeWithText(text(R.string.discard_brew_title)).assertDoesNotExist()
        compose.onNodeWithText(text(R.string.brew_saved)).assertDoesNotExist()
        assertNotNull(runBlocking { brews.latest() })
    }

    @Test
    fun summaryDiscardStillAsks() {
        espressoSummary()
        compose.onNode(hasText(text(R.string.discard)) and hasClickAction()).performSemanticsAction(SemanticsActions.OnClick)
        waitFor(R.string.discard_brew_title)
        click(R.string.cancel)
        compose.waitUntil(5_000) { compose.onAllNodesWithText(text(R.string.discard_brew_title)).fetchSemanticsNodes().isEmpty() }
        compose.onNodeWithText(text(R.string.brew_saved)).assertIsDisplayed()
    }

    @Test
    fun doseBackClosesTheBrew() {
        espressoDose()
        tapBack()
        waitForBrewClosed()
    }

    @Test
    fun doseCloseBrewClosesTheBrew() {
        espressoDose()
        tapCloseBrew()
        waitForBrewClosed()
    }

    @Test
    fun beansBackReturnsToTheDoseStep() {
        espressoDose()
        click(R.string.next)
        compose.waitUntilAtLeastOneExists(hasTestTag("weigh-step-next"), 5_000)
        tapBack()
        compose.waitUntil(5_000) { compose.onAllNodes(hasTestTag("weigh-step-next")).fetchSemanticsNodes().isEmpty() }
        compose.onNodeWithText(text(R.string.ratio_caption)).assertIsDisplayed()
        click(R.string.next)
        compose.waitUntilAtLeastOneExists(hasTestTag("weigh-step-next"), 5_000)
    }

    @Test
    fun beansCloseBrewClosesTheBrew() {
        espressoDose()
        click(R.string.next)
        compose.waitUntilAtLeastOneExists(hasTestTag("weigh-step-next"), 5_000)
        tapCloseBrew()
        waitForBrewClosed()
    }

    @Test
    fun portafilterBackReturnsToTheBeansStep() {
        espressoDose()
        click(R.string.next)
        compose.onNodeWithTag("weigh-step-next").performClick()
        walkPreparation()
        compose.onNodeWithTag("prep-step-puck-screen").assertIsDisplayed()
        listOf("tamp", "wdt", "grind", "rdt").forEach { tag ->
            tapBack()
            compose.waitUntilAtLeastOneExists(hasTestTag("prep-step-$tag"), 5_000)
            compose.waitForIdle()
            compose.onNodeWithTag("prep-next").assertIsDisplayed()
        }
        tapBack()
        compose.waitUntilAtLeastOneExists(hasTestTag("weigh-step-next"), 5_000)
        compose.onNodeWithTag("prep-ready").assertDoesNotExist()
    }

    @Test
    fun portafilterCloseBrewClosesTheBrew() {
        espressoDose()
        click(R.string.next)
        compose.onNodeWithTag("weigh-step-next").performClick()
        walkPreparation()
        tapCloseBrew()
        waitForBrewClosed()
    }

    @Test
    fun liveBackAsksToRestartAndCancelKeepsBrewing() {
        espressoLive()
        tapBack()
        waitFor(R.string.restart_brew_title)
        compose.onNodeWithText(text(R.string.restart_brew_text)).assertIsDisplayed()
        click(R.string.cancel)
        compose.waitUntil(5_000) { compose.onAllNodesWithText(text(R.string.restart_brew_title)).fetchSemanticsNodes().isEmpty() }
        compose.onNodeWithText(text(R.string.brewing_espresso)).assertIsDisplayed()
    }

    @Test
    fun liveRestartReturnsToPrepareAndSavesNothing() {
        espressoLive()
        tapBack()
        waitFor(R.string.restart_brew_title)
        click(R.string.restart)
        walkPreparation()
        compose.onAllNodesWithText(text(R.string.restart_brew_title)).assertCountEquals(0)
        compose.onAllNodesWithText(text(R.string.brew_saved)).assertCountEquals(0)
        assertTrue(runBlocking { brews.latest() } == null)
    }

    @Test
    fun summaryHasNoCloseBrewButton() {
        espressoSummary()
        compose.onAllNodes(hasContentDescription(text(R.string.close_brew))).assertCountEquals(0)
    }

    @Test
    fun espressoFreeBrewCalculatesWater() {
        settings.brew.setLastRecipeId(BrewMode.ESPRESSO, BrewPrefs.FREE_BREW)
        open("idle-5min", 0)
        click(R.string.mode_espresso)
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.free_brew)), 5_000)
        compose.waitForIdle()

        fun water(ratio: Double) = "${Format.grams(18.0 * ratio, locale)} ${text(R.string.unit_ml)}"
        compose.onNodeWithText(water(2.0)).assertIsDisplayed().assertHasNoClickAction()
        compose.onNodeWithContentDescription(text(R.string.ratio_more)).performClick()
        compose.waitUntilAtLeastOneExists(hasText(water(2.1)), 5_000)

        compose.onNodeWithText("${Format.grams(18.0, locale)} ${text(R.string.unit_grams)}").performClick()
        compose.onNodeWithText(text(R.string.dose_field)).assertExists()
    }

    @Test
    fun aPreparationStepTurnedOffInSettingsLeavesTheWalk() {
        open("synthetic-espresso-guide", 0)
        compose.onNodeWithContentDescription(text(R.string.tab_settings)).performClick()
        compose.onNodeWithTag("prep-steps").performScrollTo().assert(hasText(text(R.string.settings_prep_steps_all), substring = true)).performClick()
        waitFor(R.string.settings_prep_steps_text)
        compose.onAllNodesWithText(text(R.string.settings_prep_step_always)).assertCountEquals(3)
        compose.onNodeWithTag("prep-espresso-wdt").assertIsOn().performClick()
        compose.onNodeWithTag("prep-espresso-wdt").assertIsOff()
        compose.onNodeWithTag("prep-filter-rinse").performScrollTo().assertIsOn()
        assertEquals(setOf("WDT"), settings.brew.hiddenPrepSteps(dev.mateux.caparao.model.BrewMode.ESPRESSO))
        Espresso.pressBack()
        val oneOff = context.resources.getQuantityString(R.plurals.settings_prep_steps_off, 1, 1)
        compose.waitUntilAtLeastOneExists(hasText(oneOff), 5_000)
        Espresso.pressBack()
        click(R.string.mode_espresso)
        compose.waitUntilAtLeastOneExists(hasText("Espresso Oster") and isSelectable(), 5_000)
        compose.onNode(hasText("Espresso Oster") and isSelectable()).performClick()
        click(R.string.next)
        click(R.string.next)
        waitForPreparation()
        listOf(R.string.prep_rdt_title, R.string.prep_grind_title, R.string.prep_tamp_title, R.string.prep_puck_screen_title)
            .forEachIndexed { i, title ->
                compose.onNodeWithText(text(title)).assertIsDisplayed()
                compose.onNodeWithText(text(R.string.prep_step_count, i + 1, 4)).assertIsDisplayed()
                compose.onNodeWithText(text(R.string.prep_wdt_title)).assertDoesNotExist()
                if (i < 3) {
                    compose.onNodeWithTag("prep-next").performClick()
                    compose.waitForIdle()
                }
            }
        compose.onNodeWithTag("prep-ready").assertIsDisplayed()
    }

    @Test
    fun espressoGuide() {
        val scale = open("synthetic-espresso-guide", 0)
        click(R.string.mode_espresso)
        compose.waitUntilAtLeastOneExists(hasText("Espresso Oster") and isSelectable(), 5_000)
        compose.onNode(hasText("Espresso Oster") and isSelectable()).performClick()
        click(R.string.next)
        click(R.string.next)
        waitForPreparation()
        compose.onNode(hasContentDescription(text(R.string.milestone_and_step, text(R.string.milestone_portafilter), text(R.string.prep_rdt_title)))).assertIsDisplayed()
        val counterPrefix = context.getString(R.string.step_of_named, 1, 8, "").substringBefore("1")
        compose.onAllNodes(hasText(counterPrefix, substring = true)).assertCountEquals(0)
        compose.onNodeWithTag("prep-dose").assertExists()
        listOf(R.string.prep_rdt_title, R.string.prep_grind_title, R.string.prep_wdt_title, R.string.prep_tamp_title, R.string.prep_puck_screen_title)
            .forEachIndexed { i, title ->
                compose.onNodeWithText(text(title)).assertIsDisplayed()
                compose.onNodeWithText(text(R.string.prep_step_count, i + 1, 5)).assertIsDisplayed()
                if (title == R.string.prep_grind_title) {
                    compose.onNodeWithTag("prep-grind").assertTextEquals("–")
                } else {
                    compose.onNodeWithTag("prep-grind").assertDoesNotExist()
                }
                if (i < 4) {
                    compose.onNodeWithTag("prep-ready").assertDoesNotExist()
                    compose.onNodeWithTag("prep-next").performClick()
                    compose.waitForIdle()
                }
            }
        compose.onNodeWithTag("prep-ready").assertIsDisplayed()
        click(R.string.prepare_ready)
        compose.waitForIdle()
        compose.onNodeWithText(text(R.string.espresso_place_cup)).assertIsDisplayed()
        playUntilShown(scale, R.string.taring, 15_000)
        compose.waitForIdle()
        compose.onNodeWithText(text(R.string.espresso_place_cup)).assertIsDisplayed()
        playUntilShown(scale, R.string.espresso_ready, 20_000)
        compose.waitForIdle()
        compose.onAllNodes(hasText(text(R.string.espresso_place_cup))).assertCountEquals(0)
        compose.onAllNodes(hasText(text(R.string.taring))).assertCountEquals(0)
    }

    @Test
    fun adjustmentFromPreparationUpdatesShotAndCoffeeDetail() {
        seedCoffeeBags()
        runBlocking {
            recipes.get(BuiltInRecipes.ESPRESSO_ID)?.let { recipes.save(it.copy(grind = 10)) }
            linkBrew("prior-espresso", "bag-1", 19.0, recipeId = BuiltInRecipes.ESPRESSO_ID)
        }
        val scale = open("synthetic-espresso-guide", 0)
        click(R.string.mode_espresso)
        compose.waitUntilAtLeastOneExists(hasText("Espresso Oster") and isSelectable(), 5_000)
        compose.onNode(hasText("Espresso Oster") and isSelectable()).performClick()
        click(R.string.next)
        waitFor(R.string.coffee_step_title)
        compose.onNodeWithTag("coffee-step-next").performClick()
        compose.waitUntilAtLeastOneExists(hasTestTag("weigh-step-next"), 5_000)
        compose.onNodeWithTag("weigh-step-next").performClick()
        waitForPreparation()
        compose.onNodeWithTag("prep-next").performClick()
        compose.waitUntilAtLeastOneExists(hasTestTag("prep-step-grind"), 5_000)
        compose.onNodeWithTag("prep-grind").assertTextContains("10")
        compose.onNodeWithText(text(R.string.adjustment_edit)).assertIsDisplayed().performClick()
        waitFor(R.string.adjustment_title)
        compose.waitUntil(5_000) { compose.onAllNodes(hasContentDescription(text(R.string.adjustment_more, text(R.string.recipe_grind)) )).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithContentDescription(text(R.string.adjustment_more, text(R.string.recipe_grind)), useUnmergedTree = true).performClick()
        click(R.string.save)
        compose.waitUntilAtLeastOneExists(hasTestTag("prep-step-grind"), 5_000)
        compose.onNodeWithTag("prep-dose").assertTextContains(text(R.string.brew_strip_grind, "11"), substring = true)
        compose.onNodeWithTag("prep-grind").assertTextContains("11")
        click(R.string.prepare_ready)
        compose.waitForIdle()
        playUntilShown(scale, R.string.brewing_espresso, 60_000)
        compose.onNodeWithText(text(R.string.brewing_espresso)).assertIsDisplayed()
        tapCloseBrew()
        waitFor(R.string.stop_brew_title)
        clickLast(R.string.stop)
        waitFor(R.string.brew_saved)
        compose.onNode(hasText(text(R.string.done)) and hasClickAction()).performSemanticsAction(SemanticsActions.OnClick)
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.tab_home)), 5_000)
        compose.onNodeWithText(text(R.string.tab_coffees)).performClick()
        compose.waitUntilAtLeastOneExists(hasText("Caparaó natural", substring = true), 5_000)
        compose.onNodeWithText("Caparaó natural", substring = true).performClick()
        waitFor(R.string.adjustments_title)
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.adjustment_grind_recipe, "11", "10"), substring = true), 5_000)
        compose.onNodeWithText("Espresso Oster").assertExists()
    }

    @Test
    fun preparationChangesAskToSaveToTheCoffee() {
        seedCoffeeBags()
        runBlocking { recipes.get(BuiltInRecipes.ESPRESSO_ID)?.let { recipes.save(it.copy(grind = 10)) } }
        open("synthetic-espresso-guide", 0)
        click(R.string.mode_espresso)
        compose.waitUntilAtLeastOneExists(hasText("Espresso Oster") and isSelectable(), 5_000)
        compose.onNode(hasText("Espresso Oster") and isSelectable()).performClick()
        click(R.string.next)
        waitFor(R.string.coffee_step_title)
        compose.onNodeWithTag("coffee-step-next").performClick()
        compose.waitUntilAtLeastOneExists(hasTestTag("weigh-step-next"), 5_000)
        compose.onNodeWithTag("weigh-step-next").performClick()
        waitForPreparation()
        compose.onNodeWithTag("prep-next").performClick()
        compose.waitUntilAtLeastOneExists(hasTestTag("prep-step-grind"), 5_000)

        compose.onNodeWithTag("grind-less").performClick()
        compose.onNodeWithTag("prep-grind").assertTextContains("9")
        compose.onNodeWithTag("prep-grind").performClick()
        compose.waitUntilAtLeastOneExists(hasTestTag("grind-input"), 5_000)
        compose.onNodeWithTag("grind-input").performTextReplacement("80")
        compose.onNodeWithTag("grind-input-done").performClick()
        compose.onNodeWithTag("prep-grind").assertTextContains("80")

        compose.onNodeWithTag("prep-dose").performClick()
        compose.waitUntilAtLeastOneExists(hasTestTag("dose-sheet"), 5_000)
        compose.onNodeWithTag("dose-less").performClick()
        compose.onNodeWithTag("dose-less").performClick()
        compose.onNodeWithTag("dose-use").performClick()
        compose.waitUntilAtLeastOneExists(hasTestTag("trim-dose"), 5_000)
        compose.onNodeWithTag("trim-done").performClick()
        compose.waitUntilAtLeastOneExists(hasTestTag("prep-step-grind"), 5_000)

        compose.onNodeWithTag("prep-next").performClick()
        compose.waitUntilAtLeastOneExists(hasTestTag("save-adjustment-sheet"), 5_000)
        compose.onNodeWithTag("save-adjustment-changes").assertTextContains("10 → 80", substring = true)
        compose.onNodeWithTag("prep-step-grind").assertExists()
        compose.onNodeWithTag("save-adjustment-save").performClick()
        compose.waitUntilAtLeastOneExists(hasTestTag("prep-step-wdt"), 5_000)
        compose.onNodeWithTag("save-adjustment-sheet").assertDoesNotExist()
        val stored = runBlocking { BagRecipeAdjustmentRepository(db.bagRecipeAdjustments()).get("bag-1", BuiltInRecipes.ESPRESSO_ID) }
        assertEquals(80, stored?.grind)
        assertNotNull("the lower dose is kept for the coffee", stored?.doseGrams)
    }

    @Test
    fun preparationHidesAdjustmentWithoutCoffee() {
        espressoDose()
        click(R.string.next)
        compose.onNodeWithTag("weigh-step-next").performClick()
        walkPreparation()
        compose.onNodeWithText(text(R.string.adjustment_edit)).assertDoesNotExist()
    }

    @Test
    fun espressoOffersTareNowWhileWaitingForTheCup() {
        val scale = open("synthetic-espresso-guide", 0)
        click(R.string.mode_espresso)
        click(R.string.next)
        click(R.string.next)
        click(R.string.prepare_ready)
        compose.waitForIdle()
        compose.onAllNodes(hasText(text(R.string.tare_now))).assertCountEquals(0)
        compose.mainClock.advanceTimeBy(5_100)
        compose.onNodeWithText(text(R.string.tare_now)).assertIsDisplayed().performClick()
        playUntilShown(scale, R.string.taring, 5_000)
    }

    @Test
    fun espressoMotionStill() {
        val scale = open("synthetic-espresso-guide", 0)
        click(R.string.mode_espresso)
        compose.waitUntilAtLeastOneExists(hasText("Espresso Oster") and isSelectable(), 5_000)
        compose.onNode(hasText("Espresso Oster") and isSelectable()).performClick()
        click(R.string.next)
        click(R.string.next)
        click(R.string.prepare_ready)
        compose.waitForIdle()
        playUntilShown(scale, R.string.taring, 15_000)
        compose.waitForIdle()
        playUntilShown(scale, R.string.espresso_ready, 20_000)
        compose.waitForIdle()
        compose.onNode(hasContentDescription(text(R.string.milestone_shot))).assertIsDisplayed()
        compose.onNodeWithText(text(R.string.label_flow)).assertIsDisplayed()
        playUntilShown(scale, R.string.brewing_espresso, 60_000)
        compose.waitForIdle()
        compose.onNodeWithText(text(R.string.label_flow)).assertIsDisplayed()
        compose.onNodeWithText(text(R.string.label_ratio)).assertIsDisplayed()
        compose.onNodeWithText(text(R.string.stop)).assertIsDisplayed()
    }

    @Test
    fun portafilterStepsWithoutMotion() {
        open("synthetic-espresso-guide", 0)
        click(R.string.mode_espresso)
        compose.waitUntilAtLeastOneExists(hasText("Espresso Oster") and isSelectable(), 5_000)
        compose.onNode(hasText("Espresso Oster") and isSelectable()).performClick()
        click(R.string.next)
        click(R.string.next)
        waitForPreparation()
        compose.onNodeWithTag("prep-next").performClick()
        compose.onNodeWithTag("prep-step-grind").assertIsDisplayed()
        tapBack()
        compose.onNodeWithTag("prep-step-rdt").assertIsDisplayed()
        walkPreparation()
        compose.onNodeWithTag("prep-step-puck-screen").assertIsDisplayed()
        compose.onNodeWithTag("prep-ready").assertIsDisplayed().assertIsEnabled()
        compose.onNodeWithText(text(R.string.prepare_ready)).assertIsDisplayed()
    }

    @Test
    fun espressoMotionAnimated() {
        val before = Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        Settings.Global.putFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        try {
            val scale = open("synthetic-espresso-guide", 0)
            click(R.string.mode_espresso)
            compose.waitUntilAtLeastOneExists(hasText("Espresso Oster") and isSelectable(), 5_000)
            compose.onNode(hasText("Espresso Oster") and isSelectable()).performClick()
            click(R.string.next)
            click(R.string.next)
            click(R.string.prepare_ready)
            compose.waitForIdle()
            playUntilShown(scale, R.string.taring, 15_000)
            compose.waitForIdle()
            while (compose.onAllNodes(hasText(Format.grams(0.0, locale))).fetchSemanticsNodes().isEmpty()) {
                check(scale.nowMs < 20_000) { "the weight never rolled to zero" }
                compose.onNodeWithText(text(R.string.label_flow)).assertIsDisplayed()
                compose.onNodeWithText(text(R.string.label_ratio)).assertIsDisplayed()
                play(scale, scale.nowMs + 100)
                compose.waitForIdle()
            }
            compose.onNode(textMatching(Regex("\\d+[.,]\\d"))).assertIsDisplayed()
            compose.onNodeWithText(text(R.string.taring)).assertIsDisplayed()
            compose.onNodeWithText(text(R.string.label_flow)).assertIsDisplayed()
            compose.onNodeWithText(text(R.string.label_ratio)).assertIsDisplayed()
            playUntilShown(scale, R.string.espresso_ready, 20_000)
            compose.waitForIdle()
            compose.onNode(hasContentDescription(text(R.string.milestone_shot))).assertIsDisplayed()
            assertWeightAndTimerShown()
            compose.onNodeWithText(text(R.string.label_flow)).assertIsDisplayed()
            playUntilShown(scale, R.string.brewing_espresso, 60_000)
            compose.waitForIdle()
            compose.onNode(hasContentDescription(text(R.string.milestone_shot))).assertIsDisplayed()
            assertWeightAndTimerShown()
            compose.onNodeWithText(text(R.string.label_flow)).assertIsDisplayed()
            compose.onNodeWithText(text(R.string.label_ratio)).assertIsDisplayed()
            compose.onNodeWithText(text(R.string.stop)).assertIsDisplayed()
        } finally {
            Settings.Global.putFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, before)
        }
    }

}

@Config(qualifiers = "en-w411dp-h891dp-notnight-xxhdpi")
class EspressoEnLightTest : ScreenEspressoTests("en", "light")

@Config(qualifiers = "pt-rBR-w411dp-h891dp-night-xxhdpi")
class EspressoPtBrDarkTest : ScreenEspressoTests("pt-BR", "dark")

