package dev.mateux.caparao.model

data class BagRecipeAdjustment(
    val bagId: String,
    val recipeId: String,
    val grind: Int? = null,
    val waterTempCelsius: Int? = null,
    val doseGrams: Double? = null,
    val tuned: Boolean = false,
)

enum class BagRecipeAdjustmentReason {
    MANUAL,
    SUGGESTION,
    COPIED_FROM_ANOTHER_BAG,
}

data class BagRecipeAdjustmentHistory(
    val id: Long,
    val bagId: String,
    val recipeId: String,
    val changedAt: Long,
    val oldGrind: Int?,
    val newGrind: Int?,
    val oldWaterTempCelsius: Int?,
    val newWaterTempCelsius: Int?,
    val oldDoseGrams: Double?,
    val newDoseGrams: Double?,
    val oldTuned: Boolean,
    val newTuned: Boolean,
    val reason: BagRecipeAdjustmentReason,
    val brewId: String?,
)
