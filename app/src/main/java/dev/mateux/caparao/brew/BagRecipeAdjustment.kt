package dev.mateux.caparao.brew

import dev.mateux.caparao.model.BagRecipeAdjustment
import dev.mateux.caparao.model.Recipe

/** Applies a coffee's overrides to a recipe; only a changed dose rescales its cumulative pour targets. */
fun applyBagRecipeAdjustment(recipe: Recipe, adjustment: BagRecipeAdjustment): Recipe {
    require(adjustment.recipeId == recipe.id) { "Adjustment belongs to a different recipe" }

    val dose = adjustment.doseGrams
    val adjustedRecipe = if (dose == null || dose == recipe.doseGrams) {
        // A no-op override leaves the steps alone: rescaling would rewrite custom step targets.
        recipe
    } else {
        require(dose > 0.0)
        scaleRecipeToWater(recipe, dose * recipe.targetRatio).copy(doseGrams = dose)
    }
    return adjustedRecipe.copy(
        grind = adjustment.grind ?: recipe.grind,
        waterTempCelsius = adjustment.waterTempCelsius ?: recipe.waterTempCelsius,
    )
}

/**
 * The adjustment that brews [recipe] with [grind], [waterTempCelsius] and [doseGrams] for one bag: a value equal to the
 * recipe's is stored as null, so it follows the recipe if the recipe changes later.
 */
fun bagRecipeAdjustment(
    bagId: String,
    recipe: Recipe,
    grind: Int?,
    waterTempCelsius: Int?,
    doseGrams: Double,
    tuned: Boolean,
) = BagRecipeAdjustment(
    bagId = bagId,
    recipeId = recipe.id,
    grind = grind.takeIf { it != recipe.grind },
    waterTempCelsius = waterTempCelsius.takeIf { it != recipe.waterTempCelsius },
    doseGrams = doseGrams.takeIf { it != recipe.doseGrams },
    tuned = tuned,
)
