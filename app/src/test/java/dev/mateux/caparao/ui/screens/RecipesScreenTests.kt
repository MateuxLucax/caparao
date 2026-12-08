package dev.mateux.caparao.ui.screens
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.mateux.caparao.R
import dev.mateux.caparao.data.local.BuiltInRecipes
import dev.mateux.caparao.model.Brew
import dev.mateux.caparao.model.BrewMode
import dev.mateux.caparao.model.Recipe
import dev.mateux.caparao.model.RecipeStep
import dev.mateux.caparao.model.StepKind
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextReplacement
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.cancel
import dev.mateux.caparao.ui.format.Format
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
abstract class ScreenRecipesTests(lang: String, theme: String) : ScreenTestSupport(lang, theme) {
    @Test
    fun navigationBarTracksRecipeListScrollAndSettingsReturnsToRecipes() {
        repeat(12) { index ->
            val seed = checkNotNull(runBlocking { recipes.get(BuiltInRecipes.V60_ID) })
            runBlocking { recipes.save(seed.copy(id = "bar-scroll-$index", name = "Bar scroll $index")) }
        }
        open("press-ramp", 38_300)
        click(R.string.tab_recipes)
        compose.waitUntilAtLeastOneExists(hasText("Bar scroll 0"), 5_000)
        val recipeTab = hasText(text(R.string.tab_recipes)) and isSelectable()
        compose.onNode(recipeTab).assertExists()
        compose.onNodeWithTag("recipes-list").performTouchInput { swipeUp() }
        compose.waitUntil(5_000) { compose.onAllNodes(recipeTab).fetchSemanticsNodes().isEmpty() }
        compose.onNodeWithTag("recipes-list").performTouchInput { swipeDown() }
        compose.onNode(recipeTab).assertExists()
        click(R.string.tab_settings)
        tapBack()
        compose.onNode(recipeTab).assertIsSelected()
    }

    @Test
    fun recipesModeSelector() {
        open("press-ramp", 38_300)
        click(R.string.tab_recipes)
        compose.waitUntilAtLeastOneExists(hasText("V60"), 5_000)
        compose.waitForIdle()
    }

    @Test
    fun newRecipeEditor() {
        open("press-ramp", 38_300)
        click(R.string.tab_recipes)
        compose.waitForIdle()
        compose.onNodeWithContentDescription(text(R.string.new_recipe)).performClick()
        compose.waitUntilAtLeastOneExists(hasTestTag("recipe-method"), 5_000)
        compose.onNodeWithTag("recipe-method").performClick()
        waitFor(R.string.mode_espresso)
        compose.waitForIdle()
    }

    @Test
    fun lastRecipeRowScrollsAboveAddButton() {
        runBlocking {
            val recipe = checkNotNull(recipes.get(BuiltInRecipes.V60_ID))
            repeat(12) { index ->
                val name = if (index == 11) "zzzz last recipe" else "Scrollable recipe $index"
                recipes.save(recipe.copy(id = "scroll-recipe-$index", name = name))
            }
        }
        open("press-ramp", 38_300)
        click(R.string.tab_recipes)
        compose.onNodeWithTag("recipes-list").performScrollToIndex(16)
        val lastRecipe = compose.onNodeWithTag("recipe-row-scroll-recipe-11")
        lastRecipe.assert(hasText("zzzz last recipe"))
        lastRecipe.assertIsDisplayed()
        val fabTop = compose.onNodeWithContentDescription(text(R.string.new_recipe)).getUnclippedBoundsInRoot().top
        assertTrue("Last recipe row overlaps the add button", lastRecipe.getUnclippedBoundsInRoot().bottom <= fabTop)
    }

    @Test
    fun filterRecipeEditorShowsIdealTotalTime() {
        open("press-ramp", 38_300)
        click(R.string.tab_recipes)
        compose.waitUntilAtLeastOneExists(hasText("V60 One and Done"), 5_000)
        compose.onNodeWithText("V60 One and Done").performClick()
        compose.waitUntilAtLeastOneExists(hasTestTag("recipe-editor"), 5_000)
        compose.onNodeWithText(text(R.string.recipe_ideal_time)).assertIsDisplayed()
        compose.onNodeWithText("2:00").assertIsDisplayed()
        compose.onNodeWithText("2:30").assertIsDisplayed()
        compose.onNodeWithText(text(R.string.recipe_save)).assertIsDisplayed()
        compose.onNodeWithText(text(R.string.step_summary_weight, "45") + " · 0:00").assertIsDisplayed()
    }

    @Test
    fun recipeGrindCanBeSetWithIncrementAndDecrementButtons() = runBlocking {
        openV60Editor()
        compose.onNodeWithContentDescription(text(R.string.recipe_grind_increase), useUnmergedTree = true).performClick()
        compose.onNode(hasSetTextAction() and hasContentDescription(text(R.string.recipe_grind)), useUnmergedTree = true).assertTextContains("1")
        compose.onNodeWithContentDescription(text(R.string.recipe_grind_decrease), useUnmergedTree = true).performClick()
        compose.onNode(hasSetTextAction() and hasContentDescription(text(R.string.recipe_grind)), useUnmergedTree = true).assertTextContains("0")
        compose.onNodeWithContentDescription(text(R.string.recipe_grind_increase), useUnmergedTree = true).performClick()
        compose.onNodeWithText(text(R.string.recipe_save)).performClick()
        compose.waitUntil(5_000) { compose.onAllNodes(hasTestTag("recipe-editor")).fetchSemanticsNodes().isEmpty() }
        assertEquals(1, recipes.get(BuiltInRecipes.V60_ID)?.grind)
    }

    @Test
    fun frenchPressRecipeEditorOffersStir() {
        open("press-ramp", 38_300)
        click(R.string.tab_recipes)
        compose.onNodeWithContentDescription(text(R.string.mode_french_press)).performClick()
        compose.waitUntilAtLeastOneExists(hasText("French press"), 5_000)
        compose.onNode(hasText("French press")).performClick()
        compose.waitUntilAtLeastOneExists(hasTestTag("recipe-editor"), 5_000)
        compose.onAllNodesWithText(text(R.string.step_bloom)).onFirst().performClick()
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.step_stir)), 5_000)
        compose.onNodeWithText(text(R.string.step_sheet_title, 1)).assertIsDisplayed()
    }

    @Test
    fun recipeEditorAddsEditsMovesAndRemovesAStep() {
        open("press-ramp", 38_300)
        click(R.string.tab_recipes)
        compose.waitUntilAtLeastOneExists(hasText("V60 One and Done"), 5_000)
        compose.onNodeWithText("V60 One and Done").performClick()
        compose.waitUntilAtLeastOneExists(hasTestTag("recipe-editor"), 5_000)
        compose.onNodeWithText(text(R.string.add_step)).performScrollTo().performClick()
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.step_sheet_title, 4)), 5_000)
        compose.onNode(hasSetTextAction() and hasText(text(R.string.step_start))).assertTextContains("1:30")
        compose.onNode(hasSetTextAction() and hasText(text(R.string.step_weight))).performTextReplacement("300")
        compose.onNodeWithContentDescription(text(R.string.step_move_up)).performClick()
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.step_sheet_title, 3)), 5_000)
        compose.onNodeWithContentDescription(text(R.string.step_move_down)).assertIsEnabled()
        click(R.string.remove_step)
        compose.waitUntil(5_000) { compose.onAllNodesWithText(text(R.string.step_sheet_title, 3)).fetchSemanticsNodes().isEmpty() }
        compose.onAllNodesWithText(text(R.string.step_summary_weight, "300"), substring = true).assertCountEquals(0)
    }

    @Test
    fun aBrokenStepShowsItsErrorOnItsOwnRow() {
        open("press-ramp", 38_300)
        click(R.string.tab_recipes)
        compose.waitUntilAtLeastOneExists(hasText("V60 One and Done"), 5_000)
        compose.onNodeWithText("V60 One and Done").performClick()
        compose.waitUntilAtLeastOneExists(hasTestTag("recipe-editor"), 5_000)
        compose.onNodeWithText(text(R.string.step_summary_weight, "90") + " · 0:30").performClick()
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.step_sheet_title, 2)), 5_000)
        compose.onNode(hasSetTextAction() and hasText(text(R.string.step_weight))).performTextReplacement("40")
        click(R.string.done)
        compose.waitUntil(5_000) { compose.onAllNodesWithText(text(R.string.step_sheet_title, 2)).fetchSemanticsNodes().isEmpty() }
        click(R.string.recipe_save)

        val message = text(R.string.recipe_error_step_pour_above, "45")
        compose.waitUntilAtLeastOneExists(hasText(message), 5_000)
        compose.onAllNodesWithText(message, useUnmergedTree = true).assertCountEquals(1)
        val top = compose.onNodeWithText(message, useUnmergedTree = true).getUnclippedBoundsInRoot().top
        val secondStep = compose.onNodeWithText(text(R.string.step_summary_weight, "40") + " · 0:30", useUnmergedTree = true).getUnclippedBoundsInRoot().bottom
        val thirdStep = compose.onNodeWithText(text(R.string.step_summary_weight, "250") + " · 1:00", useUnmergedTree = true).getUnclippedBoundsInRoot().top
        assertTrue("The error sits on the second step", top >= secondStep && top < thirdStep)
        compose.onNodeWithTag("recipe-editor").assertExists()
    }

    @Test
    fun ratioAndWaterStayLinkedInEveryMode() {
        openV60Editor()
        val ratio = text(R.string.recipe_ratio)
        compose.onNode(hasSetTextAction() and hasContentDescription(text(R.string.recipe_dose))).performTextReplacement("20")
        compose.onNode(hasSetTextAction() and hasContentDescription(ratio)).performTextReplacement("15")
        compose.onNodeWithTag("recipe-water").assertTextEquals("${Format.grams(300.0, locale)} ${text(R.string.unit_ml)}")
        compose.onNodeWithContentDescription(context.getString(R.string.adjustment_more, ratio)).performClick()
        compose.onNodeWithTag("recipe-water").assertTextEquals("${Format.grams(310.0, locale)} ${text(R.string.unit_ml)}")
        tapBack()
        click(R.string.discard)
        compose.waitUntil(5_000) { compose.onAllNodes(hasTestTag("recipe-editor")).fetchSemanticsNodes().isEmpty() }

        click(R.string.mode_espresso)
        compose.onNodeWithContentDescription(text(R.string.new_recipe)).performClick()
        compose.waitUntilAtLeastOneExists(hasTestTag("recipe-editor"), 5_000)
        compose.onNode(hasSetTextAction() and hasContentDescription(text(R.string.recipe_dose))).performTextReplacement("18")
        compose.onNode(hasSetTextAction() and hasContentDescription(ratio)).performTextReplacement("2")
        compose.onNodeWithContentDescription(context.getString(R.string.adjustment_more, ratio)).performClick()
        compose.onNodeWithTag("recipe-water").assertTextEquals("${Format.grams(37.8, locale)} ${text(R.string.unit_grams)}")
    }

    @Test
    fun untouchedRecipeEditorBackClosesAtOnce() {
        openV60Editor()
        tapBack()
        compose.waitUntil(5_000) { compose.onAllNodes(hasTestTag("recipe-editor")).fetchSemanticsNodes().isEmpty() }
        compose.onNodeWithText(text(R.string.discard_changes_title)).assertDoesNotExist()
    }

    @Test
    fun changedRecipeEditorBackAsksBeforeDiscarding() {
        openV60Editor()
        compose.onNode(hasSetTextAction() and hasText("V60 One and Done")).performTextReplacement("V60 short")
        compose.waitForIdle()
        tapBack()
        waitFor(R.string.discard_changes_title)
        compose.onNodeWithText(text(R.string.discard)).assertIsDisplayed()
        click(R.string.cancel)
        compose.waitUntil(5_000) { compose.onAllNodesWithText(text(R.string.discard_changes_title)).fetchSemanticsNodes().isEmpty() }
        compose.onNodeWithTag("recipe-editor").assertIsDisplayed()
        tapBack()
        waitFor(R.string.discard_changes_title)
        click(R.string.discard)
        compose.waitUntil(5_000) { compose.onAllNodes(hasTestTag("recipe-editor")).fetchSemanticsNodes().isEmpty() }
    }

    @Test
    fun espressoRecipeIsReadOnly() {
        settings.brew.setLastRecipeId(BrewMode.ESPRESSO, BuiltInRecipes.ESPRESSO_ID)
        open("idle-5min", 0)
        click(R.string.mode_espresso)
        compose.waitUntilAtLeastOneExists(hasText("Espresso Oster"), 5_000)
        compose.waitForIdle()

        val grams = text(R.string.unit_grams)
        compose.onNodeWithText("${Format.grams(19.0, locale)} $grams").assertIsDisplayed().assertHasNoClickAction()
        compose.onNodeWithText("${Format.grams(19.0 * 2.2, locale)} $grams").assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.ratio_value, Format.ratio(2.2, locale))).assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.espresso_window, "27", "33")).assertIsDisplayed()
        compose.onNodeWithText("10").assertDoesNotExist()
        compose.onNodeWithText("92 ${text(R.string.unit_celsius)}").assertIsDisplayed()
        compose.onNodeWithText("Pirados por Café", substring = true).assertIsDisplayed()

        compose.onAllNodes(hasText(text(R.string.ratio_caption))).assertCountEquals(0)
        compose.onNodeWithContentDescription(text(R.string.ratio_less)).assertDoesNotExist()
        compose.onNodeWithContentDescription(text(R.string.ratio_more)).assertDoesNotExist()
    }

    @Test
    fun filterRecipeWaterScalesItsSteps() {
        val recipe = Recipe(
            id = "screen-test-water", name = "V60 water test", mode = BrewMode.FILTER, method = "V60", doseGrams = 15.0, targetRatio = 16.7,
            steps = listOf(
                RecipeStep(StepKind.BLOOM, 45.0, 0),
                RecipeStep(StepKind.POUR, 90.0, 30_000),
                RecipeStep(StepKind.POUR, 250.0, 60_000),
            ),
            createdAt = 0, updatedAt = 0,
        )
        runBlocking { recipes.save(recipe) }
        settings.brew.setLastRecipeId(BrewMode.FILTER, recipe.id)
        open("idle-5min", 0)
        click(R.string.mode_filter)
        compose.waitUntilAtLeastOneExists(hasText(recipe.name), 5_000)
        compose.onNode(hasText(recipe.name) and isSelectable()).performScrollTo().performClick()
        compose.waitForIdle()

        compose.onNodeWithText("${Format.grams(250.0, locale)} ${text(R.string.unit_ml)}").assertIsDisplayed()
        repeat(15) { compose.onNodeWithContentDescription(text(R.string.ratio_more)).performClick() }
        compose.waitUntilAtLeastOneExists(hasText("${Format.grams(400.0, locale)} ${text(R.string.unit_ml)}"), 5_000)
        compose.onNodeWithText("${Format.grams(400.0, locale)} ${text(R.string.unit_ml)}").assertIsDisplayed()
        compose.onNodeWithText("${Format.grams(24.0, locale)} ${text(R.string.unit_grams)}", substring = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("${Format.grams(72.0, locale)} ${text(R.string.unit_grams)}", substring = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("${Format.grams(144.0, locale)} ${text(R.string.unit_grams)}", substring = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("${Format.grams(400.0, locale)} ${text(R.string.unit_grams)}", substring = true).performScrollTo().assertIsDisplayed()
        compose.onAllNodesWithText("${Format.grams(45.0, locale)} ${text(R.string.unit_grams)}", substring = true).assertCountEquals(0)
        compose.onAllNodesWithText("${Format.grams(90.0, locale)} ${text(R.string.unit_grams)}", substring = true).assertCountEquals(0)
        compose.onAllNodesWithText("${Format.grams(250.0, locale)} ${text(R.string.unit_grams)}", substring = true).assertCountEquals(0)
        compose.onAllNodesWithText("${Format.grams(15.0, locale)} ${text(R.string.unit_grams)}", substring = true).assertCountEquals(0)
        compose.onAllNodesWithText("${Format.grams(24.0, locale)} ${text(R.string.unit_grams)}", substring = true).assertCountEquals(1)
        compose.onAllNodesWithText("${Format.grams(72.0, locale)} ${text(R.string.unit_grams)}", substring = true).assertCountEquals(1)
        compose.onAllNodesWithText("${Format.grams(144.0, locale)} ${text(R.string.unit_grams)}", substring = true).assertCountEquals(1)
        compose.onAllNodesWithText("${Format.grams(400.0, locale)} ${text(R.string.unit_grams)}", substring = true).assertCountEquals(1)
        val ratio = context.getString(R.string.ratio_value, Format.ratio(recipe.targetRatio, locale))
        compose.onNodeWithText(ratio).assertIsDisplayed().assertHasNoClickAction()
        compose.onNodeWithText("00:30", substring = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("01:00", substring = true).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun frenchPressRecipeSelector() {
        open("press-ramp", 38_300)
        click(R.string.tab_recipes)
        compose.onNodeWithContentDescription(text(R.string.mode_french_press)).performClick()
        compose.waitUntilAtLeastOneExists(hasText("French press"), 5_000)
        compose.waitForIdle()
    }

    @Test
    fun frenchPressRecipeWaterScalesItsSteps() {
        open("idle-5min", 0)
        compose.onNodeWithContentDescription(text(R.string.mode_french_press)).performClick()
        compose.waitUntilAtLeastOneExists(hasText("French press") and isSelectable(), 5_000)
        compose.waitForIdle()

        compose.onNodeWithText("${Format.grams(300.0, locale)} ${text(R.string.unit_ml)}").assertIsDisplayed()
        repeat(10) { compose.onNodeWithContentDescription(text(R.string.ratio_more)).performClick() }
        compose.waitUntilAtLeastOneExists(hasText("${Format.grams(400.0, locale)} ${text(R.string.unit_ml)}"), 5_000)
        compose.onNodeWithText("${Format.grams(26.7, locale)} ${text(R.string.unit_grams)}", substring = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("${Format.grams(133.3, locale)} ${text(R.string.unit_grams)}", substring = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("${Format.grams(400.0, locale)} ${text(R.string.unit_grams)}", substring = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("04:00").assertIsDisplayed()
        val ratio = context.getString(R.string.ratio_value, "15")
        compose.onNodeWithText(ratio).assertIsDisplayed().assertHasNoClickAction()
    }

    @Test
    fun frenchPressFreeBrewHasASteepFieldAndSteepsLikeARecipe() {
        val scale = open("synthetic-french-press", 0)
        compose.onNodeWithContentDescription(text(R.string.mode_french_press)).performClick()
        compose.waitUntilAtLeastOneExists(hasText("French press") and isSelectable(), 5_000)
        click(R.string.free_brew)
        compose.waitUntilAtLeastOneExists(hasTestTag("press-steep-field"), 5_000)
        compose.onNodeWithTag("press-steep-field").assertIsDisplayed()
        compose.onNodeWithText("4:00").assertIsDisplayed()
        compose.onNodeWithTag("press-steep-field").performClick()
        compose.onNodeWithTag("press-steep-input").performTextReplacement("4:30")
        compose.onNode(hasText(text(R.string.done)) and hasClickAction()).performClick()
        compose.waitUntilAtLeastOneExists(hasText("4:30"), 5_000)
        click(R.string.next)
        compose.waitUntilAtLeastOneExists(hasTestTag("weigh-step-next"), 5_000)
        compose.onNodeWithTag("weigh-step-next").performClick()
        waitForPreparation()
        click(R.string.prepare_ready)

        play(scale, 8_000)
        compose.waitForIdle()
        waitFor(R.string.brewing_press)
        compose.onAllNodesWithText(text(R.string.guide_steep_text)).assertCountEquals(0)
        play(scale, 80_000)
        waitFor(R.string.guide_steep_text)
        compose.onAllNodesWithText(text(R.string.brewing_press)).assertCountEquals(0)
        compose.onNode(hasText(text(R.string.done)) and hasClickAction()).assertIsDisplayed()
    }


    @Test
    fun theMostBrewedRecipeLeadsTheListAndBrewsWithOneTap() {
        repeat(2) { linkBrew("melitta-$it", "no-bag", 15.0, recipeId = BuiltInRecipes.MELITTA_ID) }
        open("press-ramp", 38_300)
        click(R.string.tab_recipes)
        compose.waitUntilAtLeastOneExists(hasTestTag("recipe-top-brew"), 5_000)
        val melitta = checkNotNull(runBlocking { recipes.get(BuiltInRecipes.MELITTA_ID) })
        compose.onNodeWithTag("recipe-row-${melitta.id}").assert(hasText(melitta.name, substring = true))
        compose.onNodeWithText(context.resources.getQuantityString(R.plurals.coffee_brew_count, 2, 2)).assertIsDisplayed()
        compose.onNodeWithTag("recipe-top-brew").performClick()
        compose.waitUntil(5_000) { compose.onAllNodes(hasTestTag("recipes-list")).fetchSemanticsNodes().isEmpty() }
        assertEquals(BuiltInRecipes.MELITTA_ID, settings.brew.lastRecipeId(BrewMode.FILTER))
    }
}

@Config(qualifiers = "en-w411dp-h891dp-notnight-xxhdpi")
class RecipesEnLightTest : ScreenRecipesTests("en", "light")

@Config(qualifiers = "pt-rBR-w411dp-h891dp-night-xxhdpi")
class RecipesPtBrDarkTest : ScreenRecipesTests("pt-BR", "dark")

