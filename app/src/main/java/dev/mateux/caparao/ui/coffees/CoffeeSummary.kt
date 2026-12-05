package dev.mateux.caparao.ui.coffees

import dev.mateux.caparao.model.Brew
import dev.mateux.caparao.model.BrewTaste
import kotlin.math.roundToInt

data class NoteFound(val note: String, val found: Int)

fun estimatedDaysLeft(leftGrams: Double, brews: List<Brew>, now: Long, loggedUse: List<Pair<Int, Long>> = emptyList()): Int? {
    if (leftGrams <= 0.0) return null
    val recentBrews = brews.filter { now - it.startedAt in 0..(14 * DAY_MS) }
    val recentLoggedUse = loggedUse.filter { (_, at) -> now - at in 0..(14 * DAY_MS) }
    if (recentBrews.size + recentLoggedUse.size < 3) return null
    val uses = recentBrews.map { it.startedAt to it.doseGrams } + recentLoggedUse.map { (grams, at) -> at to grams.toDouble() }
    val firstUse = uses.minOf { it.first }
    val days = ((now - firstUse) / DAY_MS).coerceIn(1, 14)
    val gramsPerDay = uses.sumOf { it.second } / days
    if (gramsPerDay <= 0.0) return null
    val remaining = leftGrams / gramsPerDay
    return if (remaining < 1.0) 0 else remaining.roundToInt().coerceAtLeast(1)
}

private const val DAY_MS = 86_400_000L

data class CoffeeSummary(
    val tasted: Int,
    val tendency: BrewTaste?,
    val notesFound: List<NoteFound>,
) {
    companion object {
        const val MIN_FOR_TENDENCY = 3

        fun of(tastingNotes: List<String>, brews: List<Brew>): CoffeeSummary {
            val tastes = brews.mapNotNull { it.taste }
            val counts = tastes.groupingBy { it }.eachCount().entries.sortedByDescending { it.value }
            val tendency = counts.firstOrNull()
                ?.takeIf { tastes.size >= MIN_FOR_TENDENCY && it.value > (counts.getOrNull(1)?.value ?: 0) }
                ?.key
            val tasted = brews.filter { it.taste != null || it.tastingNotesFound.isNotEmpty() }
            val found = if (tasted.isEmpty()) {
                emptyList()
            } else {
                tastingNotes
                    .map { note -> NoteFound(note, tasted.count { brew -> brew.tastingNotesFound.any { it.equals(note, ignoreCase = true) } }) }
                    .sortedByDescending { it.found }
            }
            return CoffeeSummary(tasted.size, tendency, found)
        }
    }
}
