package dev.mateux.caparao.brew

import dev.mateux.caparao.model.Brew
import dev.mateux.caparao.model.BrewMode
import dev.mateux.caparao.model.BrewSample

data class BrewSummary(
    val durationMs: Long,
    val yieldGrams: Double,
    val timeToFirstDropMs: Long?,
    val flowAvgGramsPerSecond: Double,
    val flowPeakGramsPerSecond: Double,
    val curve: List<BrewSample>,
) {
    fun toBrew(id: String, mode: BrewMode, startedAtEpochMs: Long, doseGrams: Double, interrupted: Boolean) = Brew(
        id = id,
        mode = mode,
        startedAt = startedAtEpochMs,
        durationMs = durationMs,
        doseGrams = doseGrams,
        yieldGrams = yieldGrams,
        timeToFirstDropMs = timeToFirstDropMs,
        flowAvgGramsPerSecond = flowAvgGramsPerSecond,
        flowPeakGramsPerSecond = flowPeakGramsPerSecond,
        interrupted = interrupted,
    )

    companion object {
        const val MAX_SAMPLE_HZ = 10
        private const val MIN_SAMPLE_GAP_MS = 1_000L / MAX_SAMPLE_HZ

        fun of(
            mode: BrewMode,
            readings: List<TimedReading>,
            result: BrewResult,
            flowResetTimesMs: List<Long> = emptyList(),
        ): BrewSummary {
            val start = result.startedAtMs
            val end = result.endedAtMs
            val durationMs = end - start
            val smoother = FlowSmoother()
            var peak = 0.0
            val curve = ArrayList<BrewSample>()
            val lastInBrew = readings.lastOrNull { it.atMs in start..end }
            val resets = flowResetTimesMs.sorted()
            var nextReset = 0
            for (r in readings) {
                if (r.atMs < start || r.atMs > end) continue
                while (nextReset < resets.size && r.atMs >= resets[nextReset]) {
                    smoother.reset()
                    nextReset++
                }
                val flow = smoother.add(r)
                peak = maxOf(peak, flow)
                val sample = BrewSample(r.atMs - start, r.reading.weightGrams, flow)
                val last = curve.lastOrNull()
                when {
                    last == null || sample.atMs - last.atMs >= MIN_SAMPLE_GAP_MS -> curve.add(sample)
                    r === lastInBrew && curve.size > 1 -> curve[curve.lastIndex] = sample
                }
            }
            return BrewSummary(
                durationMs = durationMs,
                yieldGrams = result.yieldGrams,
                timeToFirstDropMs = when (mode) {
                    BrewMode.ESPRESSO -> result.taredAtMs?.let { start - it }
                    BrewMode.FILTER, BrewMode.FRENCH_PRESS -> null
                },
                flowAvgGramsPerSecond = if (durationMs > 0) result.yieldGrams / (durationMs / 1000.0) else 0.0,
                flowPeakGramsPerSecond = peak,
                curve = curve,
            )
        }
    }
}
