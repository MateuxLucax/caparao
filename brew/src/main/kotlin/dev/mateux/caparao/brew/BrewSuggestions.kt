package dev.mateux.caparao.brew

import dev.mateux.caparao.model.BagRecipeAdjustment
import dev.mateux.caparao.model.Brew
import dev.mateux.caparao.model.Recipe

enum class RatingNext {
    CLOSE,

    SUGGEST,

    TUNED,
}

class BrewSuggestions(
    private val recipe: suspend (recipeId: String) -> Recipe?,
    private val adjustment: suspend (bagId: String, recipeId: String) -> BagRecipeAdjustment?,
    private val markTuned: suspend (adjustment: BagRecipeAdjustment, changedAt: Long, brewId: String) -> Unit,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    data class Found(val recipe: Recipe, val current: BagRecipeAdjustment, val suggestion: BrewAdjustmentSuggestion)

    suspend fun forBrew(brew: Brew): Found? {
        val bagId = brew.bagId ?: return null
        val recipe = brew.recipeId?.let { recipe(it) } ?: return null
        val current = adjustment(bagId, recipe.id) ?: BagRecipeAdjustment(bagId, recipe.id)
        return Found(recipe, current, suggestBrewAdjustment(recipe, brew, current, LOWEST_GRIND))
    }

    suspend fun afterRating(brew: Brew): RatingNext {
        val found = forBrew(brew) ?: return RatingNext.CLOSE
        return when (found.suggestion) {
            is BrewAdjustmentSuggestion.Suggested, BrewAdjustmentSuggestion.OppositeSignals -> RatingNext.SUGGEST
            BrewAdjustmentSuggestion.Tuned -> {
                if (!found.current.tuned) {
                    markTuned(found.current.copy(tuned = true), clock(), brew.id)
                }
                RatingNext.TUNED
            }
            BrewAdjustmentSuggestion.NothingToSuggest -> RatingNext.CLOSE
        }
    }

    companion object {
        const val LOWEST_GRIND = 1
    }
}
