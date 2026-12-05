package dev.mateux.caparao.brew

import dev.mateux.caparao.model.BagRecipeAdjustment
import dev.mateux.caparao.model.BrewLimits
import dev.mateux.caparao.model.BrewMode
import dev.mateux.caparao.model.Recipe
import dev.mateux.caparao.model.RecipeStep
import dev.mateux.caparao.model.StepKind

class BrewPlan private constructor(
    val mode: BrewMode,
    val recipe: Recipe?,
    val scaledRecipe: Recipe?,
    val doseGrams: Double,
    val targetRatio: Double,
    val steepMs: Long,
    private val freeDoseGrams: Double,
    private val freeTargetRatio: Double,
    val editedForThisBrew: Boolean,
) {
    val brewRecipe: Recipe? get() = scaledRecipe ?: recipe

    fun withRecipe(recipe: Recipe?, freeDose: Double, freeRatio: Double, freeSteep: Long) =
        create(mode, recipe, freeDose, freeRatio, freeSteep)

    fun withSavedRecipe(recipe: Recipe, beforeBrew: Boolean): BrewPlan {
        if (!beforeBrew || editedForThisBrew || this.recipe?.id != recipe.id) return this
        val current = recipe.withDefaultFrenchPressSteep()
        return BrewPlan(mode, current, null, current.doseGrams, current.targetRatio, steepMs, freeDoseGrams, freeTargetRatio, false)
    }

    fun withWater(waterGrams: Double): BrewPlan? {
        val base = recipe?.takeIf { mode == BrewMode.FILTER || mode == BrewMode.FRENCH_PRESS } ?: return null
        if (waterGrams !in BrewLimits.WATER_GRAMS || waterGrams / base.targetRatio !in BrewLimits.DOSE_GRAMS) return null
        val scaled = scaleRecipeToWater(base, waterGrams)
        return BrewPlan(mode, base, scaled, scaled.doseGrams, scaled.targetRatio, steepMs, freeDoseGrams, freeTargetRatio, true)
    }

    fun withAdjustment(adjustment: BagRecipeAdjustment?): BrewPlan {
        val base = recipe?.takeIf { mode != BrewMode.FRENCH_PRESS } ?: return this
        if (adjustment == null || adjustment.recipeId != base.id) return this
        val current = brewRecipe ?: base
        val tuned = current.copy(
            grind = adjustment.grind ?: current.grind,
            waterTempCelsius = adjustment.waterTempCelsius ?: current.waterTempCelsius,
        )
        val dose = adjustment.doseGrams?.takeIf { !editedForThisBrew && doseFitsScale(mode, it, tuned.targetRatio) }
        val adjusted = when {
            dose == null -> tuned
            mode == BrewMode.ESPRESSO -> tuned.copy(doseGrams = dose)
            else -> scaleRecipeToWater(tuned, dose * tuned.targetRatio)
        }
        return BrewPlan(mode, base, adjusted, dose ?: doseGrams, targetRatio, steepMs, freeDoseGrams, freeTargetRatio, editedForThisBrew)
    }

    fun withTweak(tweak: BrewTweak): BrewPlan {
        if (tweak.isEmpty) return this
        val current = brewRecipe
        val tuned = current?.copy(
            grind = tweak.grind ?: current.grind,
            waterTempCelsius = tweak.waterTempCelsius ?: current.waterTempCelsius,
        )
        val dose = tweak.doseGrams?.takeIf { doseFitsScale(mode, it, targetRatio) }
        val adjusted = when {
            tuned == null || dose == null || dose == tuned.doseGrams -> tuned
            mode == BrewMode.ESPRESSO -> tuned.copy(doseGrams = dose)
            else -> scaleRecipeToWater(tuned, dose * tuned.targetRatio)
        }
        return BrewPlan(mode, recipe, adjusted ?: scaledRecipe, dose ?: doseGrams, targetRatio, steepMs,
            if (recipe == null && dose != null) dose else freeDoseGrams, freeTargetRatio, editedForThisBrew)
    }

    fun withDose(grams: Double) = BrewPlan(
        mode, recipe, scaledRecipe, grams, targetRatio, steepMs,
        if (recipe == null) grams else freeDoseGrams, freeTargetRatio, editedForThisBrew,
    )

    fun withRatio(ratio: Double): BrewPlan {
        val clamped = ratio.coerceIn(BrewLimits.RATIO.start, BrewLimits.RATIO.endInclusive)
        return BrewPlan(mode, recipe, scaledRecipe, doseGrams, clamped, steepMs, freeDoseGrams,
            if (recipe == null) clamped else freeTargetRatio, editedForThisBrew)
    }

    fun withSteep(ms: Long): BrewPlan = if (mode == BrewMode.FRENCH_PRESS && recipe == null && ms in BrewLimits.STEEP_MS) {
        BrewPlan(mode, null, null, doseGrams, targetRatio, ms, freeDoseGrams, freeTargetRatio, false)
    } else {
        this
    }

    fun createSession(): BrewSession {
        val steps = brewRecipe?.steps.orEmpty()
        val targetMinMs = brewRecipe?.targetMinMs
        val targetMaxMs = brewRecipe?.targetMaxMs
        return if (mode == BrewMode.FRENCH_PRESS) {
            FrenchPressSession(
                doseGrams, targetRatio, steps, targetMinMs, targetMaxMs,
                freeWaterGrams = if (recipe == null) doseGrams * targetRatio else null,
                freeSteepMs = if (recipe == null) steepMs else null,
            )
        } else {
            DetectorBrewSession(mode, doseGrams, targetRatio, steps, targetMinMs, targetMaxMs)
        }
    }

    companion object {
        fun preselected(
            mode: BrewMode,
            recipes: List<Recipe>,
            lastRecipeId: String?,
            freeDose: Double,
            freeRatio: Double,
            freeSteep: Long,
        ): BrewPlan {
            val chosen = if (mode == BrewMode.FILTER) null else
                if (lastRecipeId == null) recipes.firstOrNull() else recipes.firstOrNull { it.id == lastRecipeId }
            return create(mode, chosen, freeDose, freeRatio, freeSteep)
        }

        fun create(
            mode: BrewMode,
            recipe: Recipe?,
            freeDose: Double,
            freeRatio: Double,
            freeSteep: Long,
        ): BrewPlan {
            require(recipe == null || recipe.mode == mode)
            val selected = recipe?.withDefaultFrenchPressSteep()
            return BrewPlan(mode, selected, null, selected?.doseGrams ?: freeDose,
                selected?.targetRatio ?: freeRatio, freeSteep, freeDose, freeRatio, false)
        }
    }
}

data class BrewTweak(val grind: Int? = null, val waterTempCelsius: Int? = null, val doseGrams: Double? = null) {
    val isEmpty: Boolean get() = grind == null && waterTempCelsius == null && doseGrams == null
}

private fun Recipe.withDefaultFrenchPressSteep(): Recipe =
    if (mode == BrewMode.FRENCH_PRESS && steps.lastOrNull()?.kind != StepKind.PRESS) {
        copy(steps = steps + RecipeStep(StepKind.PRESS, targetWeightGrams = null, targetAtMs = BrewLimits.DEFAULT_STEEP_MS))
    } else {
        this
    }

fun doseFitsScale(mode: BrewMode, doseGrams: Double, targetRatio: Double): Boolean =
    doseGrams in BrewLimits.DOSE_GRAMS && (mode == BrewMode.ESPRESSO || doseGrams * targetRatio in BrewLimits.WATER_GRAMS)
