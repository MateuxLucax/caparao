package dev.mateux.caparao.brew

import dev.mateux.caparao.brew.BrewAdjustmentSuggestion
import dev.mateux.caparao.brew.suggestBrewAdjustment
import dev.mateux.caparao.data.local.BagRecipeAdjustmentRepository
import dev.mateux.caparao.data.local.RecipeRepository
import dev.mateux.caparao.model.BagRecipeAdjustment
import dev.mateux.caparao.model.BagRecipeAdjustmentReason
import dev.mateux.caparao.model.Brew
import dev.mateux.caparao.model.Recipe

enum class RatingNext {
    CLOSE,

    SUGGEST,

    TUNED,
}

class BrewSuggestions(
    private val recipes: RecipeRepository,
    private val adjustments: BagRecipeAdjustmentRepository,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    data class Found(val recipe: Recipe, val current: BagRecipeAdjustment, val suggestion: BrewAdjustmentSuggestion)

    suspend fun forBrew(brew: Brew): Found? {
        val bagId = brew.bagId ?: return null
        val recipe = brew.recipeId?.let { recipes.get(it) } ?: return null
        val current = adjustments.get(bagId, recipe.id) ?: BagRecipeAdjustment(bagId, recipe.id)
        return Found(recipe, current, suggestBrewAdjustment(recipe, brew, current, LOWEST_GRIND))
    }

    suspend fun afterRating(brew: Brew): RatingNext {
        val found = forBrew(brew) ?: return RatingNext.CLOSE
        return when (found.suggestion) {
            is BrewAdjustmentSuggestion.Suggested, BrewAdjustmentSuggestion.OppositeSignals -> RatingNext.SUGGEST
            BrewAdjustmentSuggestion.Tuned -> {
                if (!found.current.tuned) {
                    adjustments.save(found.current.copy(tuned = true), clock(), BagRecipeAdjustmentReason.SUGGESTION, brew.id)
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
