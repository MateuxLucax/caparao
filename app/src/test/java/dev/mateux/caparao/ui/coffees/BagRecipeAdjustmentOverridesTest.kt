package dev.mateux.caparao.ui.coffees

import dev.mateux.caparao.model.BagRecipeAdjustment
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BagRecipeAdjustmentOverridesTest {
    @Test
    fun aValueOverrideCounts() {
        assertTrue(BagRecipeAdjustment("bag", "recipe", grind = 9).overrides)
    }

    @Test
    fun tunedAloneCountsSoTheDetailKeepsItsMark() {
        assertTrue(BagRecipeAdjustment("bag", "recipe", tuned = true).overrides)
    }

    @Test
    fun anEmptyAdjustmentDoesNot() {
        assertFalse(BagRecipeAdjustment("bag", "recipe").overrides)
    }
}
