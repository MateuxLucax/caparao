package dev.mateux.caparao.brew

import dev.mateux.caparao.model.BagRecipeAdjustment
import dev.mateux.caparao.model.Brew
import dev.mateux.caparao.model.BrewMode
import dev.mateux.caparao.model.BrewTaste
import dev.mateux.caparao.model.Recipe
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BrewSuggestionsTest {
    private val recipe = Recipe(
        id = "recipe",
        name = "V60",
        mode = BrewMode.FILTER,
        method = "V60",
        doseGrams = 15.0,
        targetRatio = 16.0,
        grind = 10,
        waterTempCelsius = 90,
        targetMinMs = 100_000,
        targetMaxMs = 120_000,
        createdAt = 0,
        updatedAt = 0,
    )
    private val saved = mutableListOf<Triple<BagRecipeAdjustment, Long, String>>()
    private var stored: BagRecipeAdjustment? = null

    private val suggestions = BrewSuggestions(
        recipe = { id -> recipe.takeIf { it.id == id } },
        adjustment = { bagId, recipeId -> stored?.takeIf { it.bagId == bagId && it.recipeId == recipeId } },
        markTuned = { adjustment, changedAt, brewId -> saved += Triple(adjustment, changedAt, brewId) },
        clock = { 42L },
    )

    @Test
    fun aBalancedBrewOnTargetIsTunedAndSavedOnce() = runBlocking {
        assertEquals(RatingNext.TUNED, suggestions.afterRating(brew(110_000, BrewTaste.BALANCED)))
        assertEquals(listOf(Triple(BagRecipeAdjustment("bag", "recipe", tuned = true), 42L, "brew")), saved)

        stored = BagRecipeAdjustment("bag", "recipe", tuned = true)
        assertEquals(RatingNext.TUNED, suggestions.afterRating(brew(110_000, BrewTaste.BALANCED)))
        assertEquals(1, saved.size)
    }

    @Test
    fun aSourBrewUnderTargetSuggestsAndSavesNothing() = runBlocking {
        assertEquals(RatingNext.SUGGEST, suggestions.afterRating(brew(99_000, BrewTaste.SOUR)))
        assertEquals(emptyList<Any>(), saved)
    }

    @Test
    fun aBrewWithoutBagRecipeOrTasteCloses() = runBlocking {
        assertEquals(RatingNext.CLOSE, suggestions.afterRating(brew(110_000, BrewTaste.BALANCED).copy(bagId = null)))
        assertEquals(RatingNext.CLOSE, suggestions.afterRating(brew(110_000, BrewTaste.BALANCED).copy(recipeId = "gone")))
        assertEquals(RatingNext.CLOSE, suggestions.afterRating(brew(110_000, null)))
        assertNull(suggestions.forBrew(brew(110_000, BrewTaste.BALANCED).copy(recipeId = null)))
        assertEquals(emptyList<Any>(), saved)
    }

    @Test
    fun theStoredAdjustmentIsTheStartingPoint() = runBlocking {
        stored = BagRecipeAdjustment("bag", "recipe", grind = 12)
        val found = suggestions.forBrew(brew(99_000, BrewTaste.SOUR))
        assertEquals(stored, found?.current)
        assertEquals(BrewAdjustmentSuggestion.Suggested(BagRecipeAdjustment("bag", "recipe", grind = 11)), found?.suggestion)
    }

    private fun brew(durationMs: Long, taste: BrewTaste?) = Brew(
        id = "brew",
        mode = BrewMode.FILTER,
        startedAt = 0,
        durationMs = durationMs,
        doseGrams = 15.0,
        yieldGrams = 240.0,
        timeToFirstDropMs = null,
        flowAvgGramsPerSecond = 0.0,
        flowPeakGramsPerSecond = 0.0,
        interrupted = false,
        recipeId = "recipe",
        bagId = "bag",
        taste = taste,
    )
}
