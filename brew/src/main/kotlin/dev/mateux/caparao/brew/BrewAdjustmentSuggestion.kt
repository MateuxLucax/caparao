package dev.mateux.caparao.brew

import dev.mateux.caparao.model.BagRecipeAdjustment
import dev.mateux.caparao.model.Brew
import dev.mateux.caparao.model.BrewTaste
import dev.mateux.caparao.model.Recipe
import kotlin.math.abs

sealed interface BrewAdjustmentSuggestion {
    data class Suggested(val adjustment: BagRecipeAdjustment) : BrewAdjustmentSuggestion
    object Tuned : BrewAdjustmentSuggestion
    object OppositeSignals : BrewAdjustmentSuggestion
    object NothingToSuggest : BrewAdjustmentSuggestion
}

fun suggestBrewAdjustment(
    recipe: Recipe,
    brew: Brew,
    adjustment: BagRecipeAdjustment,
    lowestGrindNumber: Int,
): BrewAdjustmentSuggestion {
    require(adjustment.recipeId == recipe.id) { "Adjustment belongs to a different recipe" }

    if (brew.interrupted) return BrewAdjustmentSuggestion.NothingToSuggest
    val min = recipe.targetMinMs ?: return BrewAdjustmentSuggestion.NothingToSuggest
    val max = recipe.targetMaxMs ?: return BrewAdjustmentSuggestion.NothingToSuggest
    if (min > max) return BrewAdjustmentSuggestion.NothingToSuggest
    val taste = brew.taste ?: return BrewAdjustmentSuggestion.NothingToSuggest
    val current = adjustment.copy(tuned = false)

    val brewedGrind = brew.grind?.toIntOrNull()
    val brewedTemperature = brew.waterTempCelsius
    val recipeGrind = recipe.grind

    val grindAgrees = brewedGrind == null || adjustment.grind == brewedGrind || recipeGrind == brewedGrind
    val temperatureAgrees = brewedTemperature == null || adjustment.waterTempCelsius == brewedTemperature ||
        recipe.waterTempCelsius == brewedTemperature
    if (!grindAgrees || !temperatureAgrees) return BrewAdjustmentSuggestion.NothingToSuggest

    val usedAdjustment = (adjustment.grind == null || brewedGrind == null || adjustment.grind == brewedGrind) &&
        (adjustment.waterTempCelsius == null || brewedTemperature == null || adjustment.waterTempCelsius == brewedTemperature) &&
        (adjustment.doseGrams?.let { abs(it - brew.doseGrams) < 0.5 } ?: true)

    val base = if (usedAdjustment) {
        current
    } else {
        BagRecipeAdjustment(
            adjustment.bagId,
            recipe.id,
            grind = brewedGrind?.takeIf { it != recipeGrind },
            waterTempCelsius = brewedTemperature?.takeIf { it != recipe.waterTempCelsius },
            doseGrams = brew.doseGrams.takeIf { it != recipe.doseGrams },
        )
    }
    val grindNow = brewedGrind ?: adjustment.grind ?: recipeGrind

    return when {
        brew.durationMs < min && (taste == BrewTaste.SOUR || taste == BrewTaste.BALANCED) -> {
            val grind = grindNow ?: return BrewAdjustmentSuggestion.NothingToSuggest
            if (grind <= lowestGrindNumber) return BrewAdjustmentSuggestion.NothingToSuggest
            BrewAdjustmentSuggestion.Suggested(base.copy(grind = grind - 1))
        }
        brew.durationMs > max && (taste == BrewTaste.BITTER || taste == BrewTaste.BALANCED) -> {
            val grind = grindNow ?: return BrewAdjustmentSuggestion.NothingToSuggest
            BrewAdjustmentSuggestion.Suggested(base.copy(grind = grind + 1))
        }
        brew.durationMs < min && taste == BrewTaste.BITTER -> BrewAdjustmentSuggestion.OppositeSignals
        brew.durationMs > max && taste == BrewTaste.SOUR -> BrewAdjustmentSuggestion.OppositeSignals
        brew.durationMs in min..max && taste == BrewTaste.SOUR -> {
            val recipeTemperature = recipe.waterTempCelsius ?: return BrewAdjustmentSuggestion.NothingToSuggest
            val temperature = brewedTemperature ?: adjustment.waterTempCelsius ?: recipeTemperature
            val hotter = (temperature + 1).coerceAtMost(MAX_WATER_TEMPERATURE_CELSIUS)
            if (hotter == temperature) BrewAdjustmentSuggestion.NothingToSuggest
            else BrewAdjustmentSuggestion.Suggested(base.copy(waterTempCelsius = hotter))
        }
        brew.durationMs in min..max && taste == BrewTaste.BITTER -> {
            val recipeTemperature = recipe.waterTempCelsius ?: return BrewAdjustmentSuggestion.NothingToSuggest
            val temperature = brewedTemperature ?: adjustment.waterTempCelsius ?: recipeTemperature
            val cooler = (temperature - 1).coerceAtLeast(MIN_WATER_TEMPERATURE_CELSIUS)
            if (cooler == temperature) BrewAdjustmentSuggestion.NothingToSuggest
            else BrewAdjustmentSuggestion.Suggested(base.copy(waterTempCelsius = cooler))
        }
        brew.durationMs in min..max && taste == BrewTaste.BALANCED ->
            if (usedAdjustment) BrewAdjustmentSuggestion.Tuned else BrewAdjustmentSuggestion.NothingToSuggest
        else -> BrewAdjustmentSuggestion.NothingToSuggest
    }
}

private const val MIN_WATER_TEMPERATURE_CELSIUS = 1
private const val MAX_WATER_TEMPERATURE_CELSIUS = 100
