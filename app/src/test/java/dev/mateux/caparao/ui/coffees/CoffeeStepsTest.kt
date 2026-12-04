package dev.mateux.caparao.ui.coffees

import androidx.lifecycle.SavedStateHandle
import dev.mateux.caparao.model.CoffeeBag
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The coffee form's steps (#528): where each kind of form opens, what Next and Back do, and the usual bag weight. */
class CoffeeStepsTest {
    @Test
    fun addingOpensOnStartEditingOnCoffeeAndAnotherBagOnBag() {
        assertEquals(CoffeeStep.START, CoffeeEditorViewModel(SavedStateHandle(), BagForm()).step.value)
        assertEquals(CoffeeStep.COFFEE, CoffeeEditorViewModel(SavedStateHandle(), BagForm(id = "bag", name = "x")).step.value)
        assertEquals(CoffeeStep.BAG, CoffeeEditorViewModel(SavedStateHandle(), BagForm(name = "x", sourceBagId = "old")).step.value)
    }

    @Test
    fun nextWaitsForNameAndRoasterWhenAdding() {
        val editor = CoffeeEditorViewModel(SavedStateHandle(), BagForm())
        editor.startCoffee()
        editor.change(editor.form.value.copy(name = "Mantiqueira"))
        editor.next()
        assertEquals(CoffeeStep.COFFEE, editor.step.value)
        editor.goTo(CoffeeStep.REVIEW)
        assertEquals(CoffeeStep.COFFEE, editor.step.value)
        editor.change(editor.form.value.copy(roaster = "Torra Alta"))
        editor.next()
        assertEquals(CoffeeStep.ORIGIN, editor.step.value)
    }

    @Test
    fun anEditSavesWithoutARoaster() {
        val editor = CoffeeEditorViewModel(SavedStateHandle(), BagForm(id = "bag", name = "Old", weight = "250"))
        assertTrue(editor.coffeeDone())
        assertEquals("250", editor.toSave(emptyList())?.weight)
    }

    @Test
    fun backWalksTheStepsAndLeavesFromTheFirst() {
        val editor = CoffeeEditorViewModel(SavedStateHandle(), BagForm(id = "bag", name = "Old"))
        editor.next()
        assertEquals(CoffeeStep.ORIGIN, editor.step.value)
        assertTrue(editor.back())
        assertEquals(CoffeeStep.COFFEE, editor.step.value)
        assertFalse(editor.back())
    }

    @Test
    fun aStepOpenedFromReviewReturnsThere() {
        val editor = CoffeeEditorViewModel(SavedStateHandle(), BagForm(id = "bag", name = "Old"))
        editor.goTo(CoffeeStep.REVIEW)
        editor.editFromReview(CoffeeStep.ORIGIN)
        assertTrue(editor.fromReview.value)
        editor.next()
        assertEquals(CoffeeStep.REVIEW, editor.step.value)
        editor.editFromReview(CoffeeStep.BAG)
        assertTrue(editor.back())
        assertEquals(CoffeeStep.REVIEW, editor.step.value)
        assertFalse(editor.fromReview.value)
    }

    @Test
    fun theStepSurvivesProcessDeath() {
        val saved = SavedStateHandle()
        val editor = CoffeeEditorViewModel(saved, BagForm(id = "bag", name = "Old"))
        editor.goTo(CoffeeStep.REVIEW)
        editor.editFromReview(CoffeeStep.TASTING)
        val restored = CoffeeEditorViewModel(saved, BagForm(id = "bag", name = "Old"))
        assertEquals(CoffeeStep.TASTING, restored.step.value)
        assertTrue(restored.fromReview.value)
    }

    @Test
    fun theUsualWeightIsTheRoastersLastBagThenTheLastBagThen250() {
        val bags = listOf(
            CoffeeBag("aurora-old", "x", roaster = "Café Aurora", weightGrams = 500.0, createdAt = 1),
            CoffeeBag("aurora", "x", roaster = "Cafe aurora", weightGrams = 340.0, createdAt = 2),
            CoffeeBag("other", "x", roaster = "Torra Alta", weightGrams = 1000.0, createdAt = 3),
        )
        assertEquals(340.0 to "Cafe aurora", usualBagWeight(bags, "café Aurora"))
        assertEquals(1000.0 to null, usualBagWeight(bags, "Unknown"))
        assertEquals(USUAL_BAG_GRAMS to null, usualBagWeight(emptyList(), "Café Aurora"))
        assertEquals("340", BagForm(roaster = "Café Aurora").withUsualWeight(bags).weight)
        assertEquals("200", BagForm(roaster = "Café Aurora", weight = "200").withUsualWeight(bags).weight)
    }

    @Test
    fun labelLinesFitOnlyTheirStepsBlankFields() {
        assertEquals(emptyList<LabelDestination>(), labelDestinations(CoffeeStep.BAG))
        assertFalse(BagForm(name = "x").accepts(LabelDestination.COFFEE, "y"))
        assertTrue(BagForm(name = "x").accepts(LabelDestination.ROASTER, "y"))
        assertFalse(BagForm(tastingNotes = listOf("Mel")).accepts(LabelDestination.TASTING_NOTE, "mel"))
        assertNull(CoffeeEditorViewModel(SavedStateHandle(), BagForm()).toSave(emptyList(), BagForm(name = "x")))
    }
}
