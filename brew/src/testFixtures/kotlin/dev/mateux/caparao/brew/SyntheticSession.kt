package dev.mateux.caparao.brew

import dev.mateux.caparao.model.ScaleReading
import kotlin.math.round
import kotlin.random.Random

class SyntheticSession(startMs: Long = 0, seed: Int = 1) {
    val readings = mutableListOf<TimedReading>()

    var nowMs = startMs
        private set

    private val random = Random(seed)

    fun hold(weight: Double, seconds: Double, noise: Double = 0.0, flow: Double? = null, overload: Boolean = false) =
        apply { emit(seconds, noise, flow, overload) { weight } }

    fun ramp(
        from: Double,
        to: Double,
        seconds: Double,
        noise: Double = 0.0,
        flow: Double? = null,
        overload: Boolean = false,
    ) = apply { emit(seconds, noise, flow ?: ((to - from) / seconds).coerceIn(0.0, 99.9), overload) { from + (to - from) * it } }

    private fun emit(seconds: Double, noise: Double, flow: Double?, overload: Boolean, weightAt: (Double) -> Double) {
        val n = round(seconds * 10).toInt()
        for (k in 1..n) {
            val jitter = if (noise > 0) random.nextDouble(-noise, noise) else 0.0
            val grams = round((weightAt(k.toDouble() / n) + jitter) * 10) / 10
            readings += TimedReading(nowMs, ScaleReading(grams, flow ?: 0.0, 0, overload))
            nowMs += STEP_MS
        }
    }

    companion object {
        const val STEP_MS = 100L
    }
}

fun BrewDetector.feed(readings: List<TimedReading>): List<Pair<Long, ScaleCommand>> =
    readings.mapNotNull { r -> onReading(r)?.let { r.atMs to it } }

fun BrewDetector.feed(session: SyntheticSession) = feed(session.readings.toList()).also { session.readings.clear() }
