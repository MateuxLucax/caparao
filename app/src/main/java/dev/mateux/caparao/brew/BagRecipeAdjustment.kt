package dev.mateux.caparao.brew

import dev.mateux.caparao.model.BagRecipeAdjustment
import dev.mateux.caparao.model.Recipe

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
