package dev.mateux.caparao.brew

import dev.mateux.caparao.model.BrewPhase
import dev.mateux.caparao.model.ScaleReading

data class TimedReading(val atMs: Long, val reading: ScaleReading)

enum class ScaleCommand { TARE }

data class BrewResult(
    val startedAtMs: Long,
    val endedAtMs: Long,
    val yieldGrams: Double,
    val taredAtMs: Long?,
    val interrupted: Boolean,
)

data class BrewPauseState(val startedAtMs: Long, val waterWeightGrams: Double)

interface BrewDetector {
    val phase: BrewPhase

    val pauseState: BrewPauseState? get() = null

    val result: BrewResult?

    fun onReading(reading: TimedReading): ScaleCommand?

    val tareTimedOut: Boolean

    fun retryTare(atMs: Long): ScaleCommand

    fun stop(atMs: Long)

    fun interrupt(atMs: Long)
}
