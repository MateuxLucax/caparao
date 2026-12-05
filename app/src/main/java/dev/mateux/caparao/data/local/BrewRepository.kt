package dev.mateux.caparao.data.local

import dev.mateux.caparao.model.Brew
import dev.mateux.caparao.model.BrewMode
import dev.mateux.caparao.model.BrewSample
import dev.mateux.caparao.model.BrewTaste
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class BrewRepository(
    private val dao: BrewDao,
    private val onChanged: () -> Unit = {},
) {
    val brews: Flow<List<Brew>> = dao.observeAll().map { rows -> rows.map { it.toModel() } }

    fun observe(id: String): Flow<Brew?> = dao.observe(id).map { it?.toModel() }

    fun forBag(bagId: String): Flow<List<Brew>> = dao.observeForBag(bagId).map { rows -> rows.map { it.toModel() } }

    suspend fun save(brew: Brew, samples: List<BrewSample>) {
        dao.insertWithSamples(brew.toEntity(), samples.map { BrewSampleEntity(brew.id, it.atMs, it.weightGrams, it.flowGramsPerSecond) })
        refreshAfterChange()
    }

    suspend fun get(id: String): Brew? = dao.get(id)?.toModel()

    suspend fun latest(): Brew? = dao.latest()?.toModel()

    fun notRatedYet(): Flow<List<Brew>> = dao.notRatedYet().map { rows -> rows.map { it.toModel() } }

    suspend fun samples(id: String): List<BrewSample> = dao.samples(id).map { BrewSample(it.atMs, it.weightGrams, it.flow) }

    suspend fun delete(id: String) {
        dao.delete(id)
        refreshAfterChange()
    }

    suspend fun updateNotes(brew: Brew) =
        dao.updateNotes(brew.id, brew.coffee, brew.bagId, brew.grind, brew.waterTempCelsius)

    suspend fun saveRating(brew: Brew, ratedAt: Long? = null) {
        val hasRating = brew.rating != null || !brew.notes.isNullOrBlank() || brew.taste != null || brew.tastingNotesFound.isNotEmpty()
        dao.saveRating(
            id = brew.id,
            rating = brew.rating,
            notes = brew.notes,
            taste = brew.taste?.name?.lowercase(),
            tastingNotesFound = TastingNotesConverter().encode(brew.tastingNotesFound),
            ratedAt = brew.ratedAt ?: ratedAt ?: if (hasRating) System.currentTimeMillis() else null,
        )
    }

    suspend fun markSynced(id: String, at: Long, revision: Int): Boolean = dao.markSynced(id, at, revision) > 0

    suspend fun unsyncedIds(): List<String> = dao.unsynced().map { it.id }

    private fun refreshAfterChange() {
        runCatching(onChanged)
    }

    private fun BrewEntity.toModel() = Brew(
        id = id,
        mode = BrewMode.valueOf(mode),
        startedAt = startedAt,
        durationMs = durationMs,
        doseGrams = doseGrams,
        yieldGrams = yieldGrams,
        timeToFirstDropMs = timeToFirstDropMs,
        flowAvgGramsPerSecond = flowAvg,
        flowPeakGramsPerSecond = flowPeak,
        interrupted = interrupted,
        syncedAt = syncedAt,
        recipeId = recipeId,
        recipeName = recipeName,
        coffee = coffee,
        bagId = bagId,
        grind = grind,
        waterTempCelsius = waterTempCelsius,
        rating = rating,
        notes = notes,
        taste = taste?.let { BrewTaste.valueOf(it.uppercase()) },
        tastingNotesFound = tastingNotesFound,
        ratedAt = ratedAt,
        revision = revision,
    )

    private fun Brew.toEntity() = BrewEntity(
        id = id,
        mode = mode.name,
        startedAt = startedAt,
        durationMs = durationMs,
        doseGrams = doseGrams,
        yieldGrams = yieldGrams,
        timeToFirstDropMs = timeToFirstDropMs,
        flowAvg = flowAvgGramsPerSecond,
        flowPeak = flowPeakGramsPerSecond,
        interrupted = interrupted,
        syncedAt = syncedAt,
        recipeId = recipeId,
        recipeName = recipeName,
        coffee = coffee,
        bagId = bagId,
        grind = grind,
        waterTempCelsius = waterTempCelsius,
        rating = rating,
        notes = notes,
        taste = taste?.name?.lowercase(),
        tastingNotesFound = tastingNotesFound,
        ratedAt = ratedAt,
        revision = revision,
    )
}
