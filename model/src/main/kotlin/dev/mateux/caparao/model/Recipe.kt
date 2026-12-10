package dev.mateux.caparao.model

data class Recipe(
    val id: String,
    val name: String,
    val mode: BrewMode,
    val method: String,
    val doseGrams: Double,
    val targetRatio: Double,
    val grind: Int? = null,
    val waterTempCelsius: Int? = null,
    val notes: String? = null,
    val targetMinMs: Long? = null,
    val targetMaxMs: Long? = null,
    val steps: List<RecipeStep> = emptyList(),
    val createdAt: Long,
    val updatedAt: Long,
) {
    val targetYieldGrams: Double get() = doseGrams * targetRatio
}

data class RecipeStep(
    val kind: StepKind,
    val targetWeightGrams: Double?,
    val targetAtMs: Long,
    val targetFlowGramsPerSecond: Double? = null,
)

enum class StepKind {
    BLOOM, POUR, WAIT, SWIRL, STIR, PRESS;

    val pours: Boolean get() = this == BLOOM || this == POUR
}
