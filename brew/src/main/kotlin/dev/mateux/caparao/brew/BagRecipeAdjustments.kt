package dev.mateux.caparao.brew

import dev.mateux.caparao.model.BagRecipeAdjustment
import dev.mateux.caparao.model.Recipe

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
