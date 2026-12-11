package dev.mateux.caparao.model

data class CoffeeBag(
    val id: String,
    val name: String,
    val roaster: String? = null,
    val country: String? = null,
    val region: String? = null,
    val farm: String? = null,
    val variety: String? = null,
    val process: String? = null,
    val altitudeMeters: Int? = null,
    val roastedAt: Long? = null,
    val weightGrams: Double,
    val notes: String? = null,
    val finished: Boolean = false,
    val createdAt: Long,
    val usedGrams: Double = 0.0,
    val brewCount: Int = 0,
    val lastBrewedAt: Long? = null,
    val averageRating: Double? = null,
    val tastingNotes: List<String> = emptyList(),
    val caffeineMgPerGram: Int? = null,
) {
    val leftGrams: Double get() = (weightGrams - usedGrams).coerceAtLeast(0.0)

    fun daysSinceRoast(now: Long): Long? = roastedAt?.let { ((now - it) / DAY_MS).coerceAtLeast(0) }

    private companion object {
        const val DAY_MS = 86_400_000L
    }
}
