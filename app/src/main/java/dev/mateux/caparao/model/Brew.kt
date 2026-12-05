package dev.mateux.caparao.model

data class Brew(
    val id: String,
    val mode: BrewMode,
    val startedAt: Long,
    val durationMs: Long,
    val doseGrams: Double,
    val yieldGrams: Double,
    val timeToFirstDropMs: Long?,
    val flowAvgGramsPerSecond: Double,
    val flowPeakGramsPerSecond: Double,
    val interrupted: Boolean,
    val syncedAt: Long? = null,
    val recipeId: String? = null,
    val recipeName: String? = null,
    val coffee: String? = null,
    val bagId: String? = null,
    val grind: String? = null,
    val waterTempCelsius: Int? = null,
    val rating: Int? = null,
    val notes: String? = null,
    val taste: BrewTaste? = null,
    val tastingNotesFound: List<String> = emptyList(),
    val ratedAt: Long? = null,
    val revision: Int = 0,
) {
    val ratio: Double get() = yieldGrams / doseGrams
}

enum class BrewTaste {
    SOUR,
    BALANCED,
    BITTER,
}

data class BrewSample(val atMs: Long, val weightGrams: Double, val flowGramsPerSecond: Double)
