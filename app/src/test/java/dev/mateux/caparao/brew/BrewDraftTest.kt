package dev.mateux.caparao.brew

import dev.mateux.caparao.model.BagRecipeAdjustment
import dev.mateux.caparao.model.BrewMode
import dev.mateux.caparao.model.Recipe
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BrewDraftTest {
    private val espresso = Recipe(
        id = "esp", name = "Espresso", mode = BrewMode.ESPRESSO, method = "Espresso", doseGrams = 18.0, targetRatio = 2.0,
        grind = 12, waterTempCelsius = 93, createdAt = 0, updatedAt = 0,
    )

    private fun draft(recipe: Recipe? = espresso) = BrewDraft(BrewPlan.create(BrewMode.ESPRESSO, recipe, 18.0, 2.0, 240_000))

    @Test
    fun typedGrindIsKeptWithinTheGrinderLimits() {
        val draft = draft()
        draft.setGrind(80)
        assertEquals(80, draft.shown.brewRecipe?.grind)
        draft.setGrind(0)
        assertEquals(1, draft.shown.brewRecipe?.grind)
        draft.setGrind(12)
        assertTrue("back at the recipe's number, nothing is changed", draft.tweak.isEmpty)
    }

    @Test
    fun theTemperatureStepsFromTheShownValueAndMatchingTheRecipeClearsIt() {
        val draft = draft()
        draft.stepTemp(93, 2)
        assertEquals(95, draft.shown.brewRecipe?.waterTempCelsius)
        draft.stepTemp(95, -2)
        assertNull(draft.tweak.waterTempCelsius)
    }

    @Test
    fun theTweakSitsOnTopOfThePlanAndSurvivesANewPlan() {
        val draft = draft()
        draft.setGrind(10)
        draft.use(draft.plan.withAdjustment(BagRecipeAdjustment("a", "esp", grind = 14, waterTempCelsius = 95)))
        assertEquals(10, draft.shown.brewRecipe?.grind)
        assertEquals(95, draft.shown.brewRecipe?.waterTempCelsius)
        assertEquals("the plan itself keeps the adjustment", 14, draft.plan.brewRecipe?.grind)
    }

    @Test
    fun theSaveQuestionComparesWithTheAdjustmentInUseOrTheRecipe() {
        val draft = draft()
        draft.setGrind(11)
        assertEquals(SavePrompt.Change(12, 11), draft.pendingSave("a", null)?.grind)
        val active = BagRecipeAdjustment("a", "esp", grind = 11)
        assertNull("the same as the coffee's adjustment changes nothing", draft.pendingSave("a", active))
    }

    @Test
    fun anAnsweredChangeIsNotAskedAgainUntilItChanges() {
        val draft = draft()
        draft.setGrind(11)
        draft.answered()
        assertNull(draft.pendingSave("a", null))
        draft.setGrind(10)
        assertEquals(SavePrompt.Change(12, 10), draft.pendingSave("a", null)?.grind)
    }

    @Test
    fun withoutABagOrARecipeNothingIsAsked() {
        assertNull(draft().apply { setGrind(11) }.pendingSave(null, null))
        assertNull(draft(recipe = null).apply { confirmDose(17.0, 17.1) }.pendingSave("a", null))
    }

    @Test
    fun theDoseQuestionUsesTheChosenDoseAndTheBrewUsesTheWeighedOne() {
        val draft = draft()
        draft.confirmDose(chosen = 17.0, weighed = 17.1)
        assertEquals(SavePrompt.Change(18.0, 17.0), draft.pendingSave("a", null)?.dose)
        assertEquals(17.1, draft.shown.doseGrams, 0.0)
        assertEquals(17.0, draft.adjustmentToStore("a", null)?.doseGrams)
    }

    @Test
    fun aNewWeighingDropsTheDoseChosenOnThePreparation() {
        val draft = draft()
        draft.confirmDose(chosen = 17.0, weighed = 17.1)
        draft.weighed(18.2)
        assertNull(draft.tweak.doseGrams)
        assertNull(draft.pendingSave("a", null))
        assertEquals(18.2, draft.shown.doseGrams, 0.0)
    }

    @Test
    fun theStoredAdjustmentKeepsTheBagsOtherValuesAndIsNoLongerTuned() {
        val draft = draft()
        draft.setGrind(11)
        val stored = BagRecipeAdjustment("a", "esp", waterTempCelsius = 94, tuned = true)
        val saved = draft.adjustmentToStore("a", stored)!!
        assertEquals(11, saved.grind)
        assertEquals(94, saved.waterTempCelsius)
        assertNull(saved.doseGrams)
        assertFalse(saved.tuned)
    }

    @Test
    fun goingBackBeforeTheCoffeeRestoresTheDosePlanAndDropsTheTweak() {
        val draft = draft()
        draft.startCoffee()
        draft.use(draft.withAdjustment(BagRecipeAdjustment("a", "esp", grind = 14)))
        draft.setGrind(10)
        draft.backBeforeCoffee()
        assertEquals(12, draft.shown.brewRecipe?.grind)
        assertTrue(draft.tweak.isEmpty)
    }

    @Test
    fun theAdjustmentAppliesToThePlanTheDoseStepLeft() {
        val draft = draft()
        draft.startCoffee()
        draft.use(draft.withAdjustment(BagRecipeAdjustment("a", "esp", grind = 14)))
        assertEquals(15, draft.withAdjustment(BagRecipeAdjustment("b", "esp", grind = 15)).brewRecipe?.grind)
        assertEquals(12, draft.withAdjustment(null).brewRecipe?.grind)
    }
}
