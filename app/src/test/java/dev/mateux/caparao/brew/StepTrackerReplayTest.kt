package dev.mateux.caparao.brew

import dev.mateux.caparao.data.scale.FrameDecoder
import dev.mateux.caparao.data.scale.ScaleMessage
import dev.mateux.caparao.model.RecipeStep
import dev.mateux.caparao.model.StepKind
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

class StepTrackerReplayTest {
    private val v60 = listOf(
        RecipeStep(StepKind.BLOOM, 50.0, 0),
        RecipeStep(StepKind.POUR, 100.0, 45_000),
        RecipeStep(StepKind.POUR, 150.0, 85_000),
        RecipeStep(StepKind.POUR, 300.0, 120_000),
    )

    @Test
    fun theFilterReplaySessionRunsAheadOfTheV60() {
        val decoder = FrameDecoder()
        val readings = File("src/test/resources/sessions/synthetic-filter-lift.jsonl").readLines().drop(1).map(::JSONObject)
            .filter { it.getString("dir") == "rx" }
            .flatMap { line ->
                decoder.feed(line.getString("hex").split(' ').map { it.toInt(16).toByte() }.toByteArray())
                    .filterIsInstance<ScaleMessage.Weight>().map { line.getLong("t_ms") to it.reading.weightGrams }
            }
        val tare = readings.first().second
        val firstWaterAt = readings.first { it.second - tare > 1.0 }.first
        val tracker = StepTracker(v60)
        val smoother = FlowSmoother()
        val paces = linkedMapOf<Int, Pace>()
        for ((at, raw) in readings.filter { it.first in firstWaterAt until firstWaterAt + 69_000 }) {
            val elapsed = at - firstWaterAt
            tracker.update(elapsed, raw - tare, smoother.add(elapsed, raw - tare))
            tracker.state.pace?.let { paces.putIfAbsent(tracker.state.index, it) }
        }
        assertEquals(3, tracker.state.index)
        assertEquals(mapOf(0 to Pace.ON_TIME, 1 to Pace.AHEAD, 2 to Pace.AHEAD, 3 to Pace.AHEAD), paces)
    }
}
