package dev.mateux.caparao.brew

import dev.mateux.caparao.model.BagRecipeAdjustment
import dev.mateux.caparao.model.BrewLimits
import dev.mateux.caparao.model.BrewMode

data class SavePrompt(val grind: Change<Int>?, val temp: Change<Int>?, val dose: Change<Double>?) {
    data class Change<T : Any>(val from: T?, val to: T)
}

class BrewDraft(initial: BrewPlan) {
    var plan: BrewPlan = initial
        private set
    var basePlan: BrewPlan? = null
        private set
    var tweak: BrewTweak = BrewTweak()
        private set
    var bagAdjustments: Map<String, BagRecipeAdjustment> = emptyMap()
    private var tweakAnswered: BrewTweak? = null
    private var chosenDose: Double? = null

    val mode: BrewMode get() = plan.mode
    val shown: BrewPlan get() = plan.withTweak(tweak)

    fun use(next: BrewPlan) {
        plan = next
    }

    fun startCoffee() {
        basePlan = plan
    }

    fun forgetCoffee() {
        basePlan = null
    }

    fun withAdjustment(adjustment: BagRecipeAdjustment?): BrewPlan = (basePlan ?: plan).withAdjustment(adjustment)

    fun backBeforeCoffee() {
        clearTweak()
        plan = basePlan ?: plan
    }

    fun weighed(grams: Double) {
        plan = plan.withDose(grams)
        tweak = tweak.copy(doseGrams = null)
        chosenDose = null
    }

    fun setGrind(value: Int) {
        val grind = value.coerceIn(BrewLimits.GRIND)
        tweak = tweak.copy(grind = grind.takeIf { it != plan.brewRecipe?.grind })
    }

    fun stepTemp(current: Int, by: Int) {
        val temp = (current + by).coerceIn(BrewLimits.TEMPERATURE_CELSIUS)
        tweak = tweak.copy(waterTempCelsius = temp.takeIf { it != plan.brewRecipe?.waterTempCelsius })
    }

    fun confirmDose(chosen: Double, weighed: Double) {
        chosenDose = chosen
        tweak = tweak.copy(doseGrams = weighed)
    }

    fun clearTweak() {
        tweak = BrewTweak()
        chosenDose = null
        tweakAnswered = null
    }

    fun answered() {
        tweakAnswered = tweak
    }

    fun pendingSave(bagId: String?, active: BagRecipeAdjustment?): SavePrompt? {
        if (mode == BrewMode.FRENCH_PRESS || bagId == null || tweak.isEmpty || tweak == tweakAnswered) return null
        val recipe = plan.recipe ?: return null
        val fromGrind = active?.grind ?: recipe.grind
        val fromTemp = active?.waterTempCelsius ?: recipe.waterTempCelsius
        val fromDose = active?.doseGrams ?: recipe.doseGrams
        return SavePrompt(
            grind = tweak.grind?.takeIf { it != fromGrind }?.let { SavePrompt.Change(fromGrind, it) },
            temp = tweak.waterTempCelsius?.takeIf { it != fromTemp }?.let { SavePrompt.Change(fromTemp, it) },
            dose = chosenDose?.takeIf { tweak.doseGrams != null && it != fromDose }?.let { SavePrompt.Change(fromDose, it) },
        ).takeIf { it.grind != null || it.temp != null || it.dose != null }
    }

    fun adjustmentToStore(bagId: String?, stored: BagRecipeAdjustment?): BagRecipeAdjustment? {
        val recipe = plan.recipe ?: return null
        if (bagId == null) return null
        return bagRecipeAdjustment(
            bagId,
            recipe,
            grind = tweak.grind ?: stored?.grind ?: recipe.grind,
            waterTempCelsius = tweak.waterTempCelsius ?: stored?.waterTempCelsius ?: recipe.waterTempCelsius,
            doseGrams = chosenDose?.takeIf { tweak.doseGrams != null } ?: stored?.doseGrams ?: recipe.doseGrams,
            tuned = false,
        )
    }

    fun createSession(doseGrams: Double): BrewSession = plan.withTweak(tweak).withDose(doseGrams).createSession()

    fun reset(initial: BrewPlan) {
        plan = initial
        basePlan = null
        bagAdjustments = emptyMap()
        clearTweak()
    }
}
