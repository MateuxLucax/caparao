package dev.mateux.caparao.ui.screens
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertTextEquals
import dev.mateux.caparao.data.local.BagRecipeAdjustmentRepository
import androidx.compose.ui.test.performTextReplacement
import android.content.Context
import android.os.Looper
import android.provider.Settings
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.luminance
import dev.mateux.caparao.ui.components.PressArt
import android.view.View
import android.widget.TextView
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isNotSelected
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.assertAll
import androidx.compose.ui.test.isOn
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.mateux.caparao.BrewWidgetProvider
import dev.mateux.caparao.BuildConfig
import dev.mateux.caparao.R
import dev.mateux.caparao.data.diagnostics.CaptureWriter
import dev.mateux.caparao.data.local.BrewDatabase
import dev.mateux.caparao.data.local.BrewEntity
import dev.mateux.caparao.data.local.BrewRepository
import dev.mateux.caparao.data.local.BuiltInRecipes
import dev.mateux.caparao.data.local.CoffeeBagRepository
import dev.mateux.caparao.data.local.RecipeRepository
import dev.mateux.caparao.data.local.SeedBuiltInRecipes
import dev.mateux.caparao.model.Brew
import dev.mateux.caparao.model.BrewMode
import dev.mateux.caparao.model.CoffeeBag
import dev.mateux.caparao.model.BrewSample
import dev.mateux.caparao.model.Recipe
import dev.mateux.caparao.model.RecipeStep
import dev.mateux.caparao.model.ScaleError
import dev.mateux.caparao.model.ScaleState
import dev.mateux.caparao.model.StepKind
import dev.mateux.caparao.ui.recipes.RecipeEditorViewModel
import dev.mateux.caparao.ui.coffees.CoffeeBagDetailViewModel
import dev.mateux.caparao.ui.coffees.CoffeeBagsViewModel
import dev.mateux.caparao.ui.recipes.RecipesViewModel
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.performScrollTo
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import dev.mateux.caparao.data.local.SettingsStore
import dev.mateux.caparao.ui.App
import dev.mateux.caparao.ui.components.AppActions
import dev.mateux.caparao.ui.Tab
import dev.mateux.caparao.brew.StepState
import dev.mateux.caparao.brew.Pace
import dev.mateux.caparao.brew.BrewPhase
import dev.mateux.caparao.ui.components.BrewNumbers
import dev.mateux.caparao.ui.brew.BrewStep
import dev.mateux.caparao.ui.brew.BrewUiState
import dev.mateux.caparao.ui.brew.BrewViewModel
import dev.mateux.caparao.ui.brew.FlowChart
import dev.mateux.caparao.ui.brew.FlowPoint
import dev.mateux.caparao.ui.brew.GuidedStep
import dev.mateux.caparao.ui.brews.BrewDetailViewModel
import dev.mateux.caparao.ui.brews.BrewsViewModel
import dev.mateux.caparao.ui.format.Format
import dev.mateux.caparao.ui.home.HomeViewModel
import dev.mateux.caparao.ui.onboarding.OnboardingViewModel
import dev.mateux.caparao.ui.settings.ScaleStatusViewModel
import dev.mateux.caparao.ui.server.ServerViewModel
import dev.mateux.caparao.ui.settings.TargetRatioViewModel
import dev.mateux.caparao.ui.theme.AppTheme
import dev.mateux.caparao.ui.components.ScaleReadout
import dev.mateux.caparao.ui.components.readableOn
import dev.mateux.caparao.ui.components.ringStroke
import dev.mateux.caparao.brew.ratioBand
import dev.mateux.caparao.brew.RatioBand
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.rules.TestName
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import java.time.LocalDate
import java.time.ZoneId

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
abstract class ScreenEspressoTests(lang: String, theme: String, compactOnly: Boolean = false) : ScreenTestSupport(lang, theme, compactOnly) {
    @Test
    fun espresso() {
        val scale = open("synthetic-espresso", 0)
        click(R.string.mode_espresso)
        compose.waitForIdle()
        click(R.string.next)
        compose.waitForIdle()
        // Weigh the beans: the scale shows nothing yet, so Next keeps the planned dose.
        click(R.string.next)
        click(R.string.prepare_ready)
        // The shot starts 14 s into the session and pours for about 25 s.
        play(scale, 21_000)
        compose.waitForIdle()
        playUntilShown(scale, R.string.brew_saved, 60_000)
        compose.waitForIdle()
        // By action, not touch: the saved summary can still shift while the flow transition settles.
        compose.onNode(hasText(text(R.string.done)) and hasClickAction()).performSemanticsAction(SemanticsActions.OnClick)
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.tab_brews)), 5_000)
        compose.onNodeWithText(text(R.string.tab_brews)).performSemanticsAction(SemanticsActions.OnClick)
        // The list loads the brew from the database off the main thread, so wait for its row before taking it.
        compose.waitUntilAtLeastOneExists(hasText(" ${text(R.string.unit_grams)} →", substring = true), 5_000)
        // The dose is what the scale showed on the weigh step, so take the only brew in the list.
        compose.onAllNodes(hasText(" ${text(R.string.unit_grams)} →", substring = true))[0].performSemanticsAction(SemanticsActions.OnClick)
        // The brew loads from the database off the main thread.
        waitFor(R.string.delete)
        compose.waitForIdle()
    }

    /** The espresso summary keeps its numbers and reminder, with rating entry deferred to its own screen (#464). */
    @Test
    fun savedSummaryShowsReminderInsteadOfRatingForm() {
        settings.remindToRate = true
        espressoSummary()
        compose.onNodeWithText(text(R.string.brew_saved)).assertIsDisplayed()
        compose.onNodeWithText(text(R.string.brew_coffee)).assertDoesNotExist()
        compose.onNodeWithText(text(R.string.brew_rating)).assertDoesNotExist()
        compose.onNodeWithText(text(R.string.recipe_notes)).assertDoesNotExist()
        compose.onNodeWithText(text(R.string.brew_rate_now)).assertIsDisplayed()
        compose.onNodeWithText(text(R.string.brew_remind_to_rate)).assertIsDisplayed()
        assertTrue(settings.remindToRate)
        compose.onNode(isToggleable() and isOn()).performClick()
        assertFalse(settings.remindToRate)
        tapBack()
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.tab_brews)), 5_000)
        compose.onNodeWithText(text(R.string.discard_brew_title)).assertDoesNotExist()
        compose.onNodeWithText(text(R.string.brew_saved)).assertDoesNotExist()
        assertNotNull(runBlocking { brews.latest() })
    }

    /** Discard on the summary still asks first, and Cancel keeps the brew (#181, A1). */
    @Test
    fun summaryDiscardStillAsks() {
        espressoSummary()
        // By action, not touch: the curve pushes Discard below the fold.
        compose.onNode(hasText(text(R.string.discard)) and hasClickAction()).performSemanticsAction(SemanticsActions.OnClick)
        waitFor(R.string.discard_brew_title)
        click(R.string.cancel)
        compose.waitUntil(5_000) { compose.onAllNodesWithText(text(R.string.discard_brew_title)).fetchSemanticsNodes().isEmpty() }
        compose.onNodeWithText(text(R.string.brew_saved)).assertIsDisplayed()
    }

    /** An espresso on its dose step, before anything is weighed (#185). */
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

    /** Back on the beans step returns to the dose (#185, Beans row); the X closes the brew. */
    @Test
    fun beansBackReturnsToTheDoseStep() {
        espressoDose()
        click(R.string.next)
        compose.waitUntilAtLeastOneExists(hasTestTag("weigh-step-next"), 5_000)
        tapBack()
        compose.waitUntil(5_000) { compose.onAllNodes(hasTestTag("weigh-step-next")).fetchSemanticsNodes().isEmpty() }
        compose.onNodeWithText(text(R.string.ratio_caption)).assertIsDisplayed()
        // Next from the dose weighs the beans again.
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

    /**
     * Back on the espresso preparation walks its screens back one at a time, then returns to the beans (#185, #567), and
     * the X closes the brew.
     */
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

    /** The guided espresso from the synthetic session, on its brewing shot (#287). */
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

    /** Restart drops the shot and returns to Prepare, and nothing is saved (#287). */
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

    /** The filter checklist keeps its marks through a step back and forward again (#185, Prepare row). */
    @Test
    fun summaryHasNoCloseBrewButton() {
        espressoSummary()
        compose.onAllNodes(hasContentDescription(text(R.string.close_brew))).assertCountEquals(0)
    }

    /** Espresso with a recipe: a target, so its values are shown and nothing changes the dose or ratio (#189). */
    @Test
    fun espressoFreeBrewCalculatesWater() {
        settings.setLastRecipeId(BrewMode.ESPRESSO, SettingsStore.FREE_BREW)
        open("idle-5min", 0)
        click(R.string.mode_espresso)
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.free_brew)), 5_000)
        compose.waitForIdle()

        fun water(ratio: Double) = "${Format.grams(18.0 * ratio, locale)} ${text(R.string.unit_ml)}"
        compose.onNodeWithText(water(2.0)).assertIsDisplayed().assertHasNoClickAction()
        compose.onNodeWithContentDescription(text(R.string.ratio_more)).performClick()
        compose.waitUntilAtLeastOneExists(hasText(water(2.1)), 5_000)

        // The dose is still the user's to set.
        compose.onNodeWithText("${Format.grams(18.0, locale)} ${text(R.string.unit_grams)}").performClick()
        compose.onNodeWithText(text(R.string.dose_field)).assertExists()
    }

    /**
     * Preparation steps in Settings (#571): WDT turned off leaves espresso Grind → Tamp, counted out of four; Grind has
     * no switch, and the Settings row says how many are off.
     */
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
        assertEquals(setOf("WDT"), settings.hiddenPrepSteps(dev.mateux.caparao.model.BrewMode.ESPRESSO))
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

    /** The 320dp runner width from #145: keep the weigh action in the rendered viewport. */
    @Test
    fun espressoGuide() {
        val scale = open("synthetic-espresso-guide", 0)
        click(R.string.mode_espresso)
        compose.waitUntilAtLeastOneExists(hasText("Espresso Oster") and isSelectable(), 5_000)
        compose.onNode(hasText("Espresso Oster") and isSelectable()).performClick()
        click(R.string.next)
        // Weigh the beans: the scale shows nothing yet, so Next keeps the planned dose.
        click(R.string.next)
        waitForPreparation()
        // The milestone announces the preparation screen it stands on (#567).
        compose.onNode(hasContentDescription(text(R.string.milestone_and_step, text(R.string.milestone_portafilter), text(R.string.prep_rdt_title)))).assertIsDisplayed()
        // The localized counter's own prefix ("Step " or "Etapa "), so the check means something in pt-BR too.
        val counterPrefix = context.getString(R.string.step_of_named, 1, 8, "").substringBefore("1")
        compose.onAllNodes(hasText(counterPrefix, substring = true)).assertCountEquals(0)
        compose.onNodeWithTag("prep-dose").assertExists()
        // One screen per step, each with its title, and a count of where it stands.
        listOf(R.string.prep_rdt_title, R.string.prep_grind_title, R.string.prep_wdt_title, R.string.prep_tamp_title, R.string.prep_puck_screen_title)
            .forEachIndexed { i, title ->
                compose.onNodeWithText(text(title)).assertIsDisplayed()
                compose.onNodeWithText(text(R.string.prep_step_count, i + 1, 5)).assertIsDisplayed()
                // This recipe sets no grind: the Grind screen shows none yet, and one can be set for this brew (#568).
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
        // One screen from the cup to the first drop (#458): it asks for the cup with no button to confirm it.
        compose.onNodeWithText(text(R.string.espresso_place_cup)).assertIsDisplayed()
        // The cup lands at 8 s and is tared as soon as it is still; the cup's words stay through the tare.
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
        // Back on the Grind screen it left, with the new setting.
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

    /**
     * In-brew changes (#568): the grind stepped and typed, a lower dose brought to on the scale, then Next asks whether
     * the coffee keeps them, and Save stores them as a change by hand.
     */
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

        // A lower dose: the sheet, then the beans brought to it on the scale.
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

    /** A cup already on the scale never reads as a rise: after a short wait the screen offers the tare by hand (#458). */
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

    /**
     * With animations off, the espresso pictures are still frames: the cup, the LED and the open ring show the same
     * state as the animated ones, and the weight, timer and flow stay on screen through the shot (#194).
     */
    /**
     * With animations off, the espresso pictures are still frames: the cup, the LED and the open ring show the same
     * state as the animated ones, and the weight, timer and flow stay on screen through the shot (#194).
     */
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

    /**
     * With animations off, the preparation screens still walk forward and back at once, and Ready on the last one stays
     * on screen and enabled (#198, #567).
     */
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

    /** At 640 dp tall, the picture is omitted and the five rows and Ready fit without scrolling. */
    /**
     * The same espresso path with animations on (#194): the cup lands, the tare rolls the weight to zero and the first
     * drop falls. The milestone, weight, timer and flow stay on screen through each stage. The ring's open state is
     * covered by ScaleReadoutRingTest, since the Canvas has no semantics to query here.
     */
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
            // The tare rolls the weight down to zero on its 400 ms tween; the readout keeps its labels while it does.
            while (compose.onAllNodes(hasText(Format.grams(0.0, locale))).fetchSemanticsNodes().isEmpty()) {
                check(scale.nowMs < 20_000) { "the weight never rolled to zero" }
                compose.onNodeWithText(text(R.string.label_flow)).assertIsDisplayed()
                compose.onNodeWithText(text(R.string.label_ratio)).assertIsDisplayed()
                play(scale, scale.nowMs + 100)
                compose.waitForIdle()
            }
            // While it tares, "Taring…" stands where the timer will run (#458); the weight stays.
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

    /** Retry is greyed out while the scale is disconnected, and the error stays on screen; it works again once connected. */
}

@Config(qualifiers = "en-w411dp-h891dp-notnight-xxhdpi")
class EspressoEnLightTest : ScreenEspressoTests("en", "light")

@Config(qualifiers = "en-w411dp-h891dp-night-xxhdpi")
class EspressoEnDarkTest : ScreenEspressoTests("en", "dark")

@Config(qualifiers = "pt-rBR-w411dp-h891dp-notnight-xxhdpi")
class EspressoPtBrLightTest : ScreenEspressoTests("pt-BR", "light")

@Config(qualifiers = "pt-rBR-w411dp-h891dp-night-xxhdpi")
class EspressoPtBrDarkTest : ScreenEspressoTests("pt-BR", "dark")

@Config(qualifiers = "en-w320dp-h640dp-notnight-xxhdpi")
class EspressoSmallEnLightTest : ScreenEspressoTests("en", "light", compactOnly = true)

@Config(qualifiers = "en-w320dp-h640dp-night-xxhdpi")
class EspressoSmallEnDarkTest : ScreenEspressoTests("en", "dark", compactOnly = true)

@Config(qualifiers = "pt-rBR-w320dp-h640dp-notnight-xxhdpi")
class EspressoSmallPtBrLightTest : ScreenEspressoTests("pt-BR", "light", compactOnly = true)

@Config(qualifiers = "pt-rBR-w320dp-h640dp-night-xxhdpi")
class EspressoSmallPtBrDarkTest : ScreenEspressoTests("pt-BR", "dark", compactOnly = true)
