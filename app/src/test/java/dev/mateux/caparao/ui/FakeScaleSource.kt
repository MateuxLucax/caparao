package dev.mateux.caparao.ui

import dev.mateux.caparao.data.scale.ScaleSource
import dev.mateux.caparao.data.scale.TimerAction
import dev.mateux.caparao.model.ScaleReading
import dev.mateux.caparao.model.ScaleState
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow

class FakeScaleSource : ScaleSource {
    override val state = MutableStateFlow<ScaleState>(ScaleState.Idle)
    override val reading = MutableStateFlow<ScaleReading?>(null)
    override val log = MutableStateFlow<List<String>>(emptyList())
    override val readings = MutableSharedFlow<ScaleReading>(extraBufferCapacity = 64)

    fun send(reading: ScaleReading) {
        this.reading.value = reading
        check(readings.tryEmit(reading))
    }
    val commands = mutableListOf<String>()
    var nowMs = 0L

    fun pour(from: Double, to: Double, seconds: Double) {
        val steps = (seconds * 10).toInt()
        repeat(steps) { i ->
            nowMs += 100
            send(ScaleReading(Math.round((from + (to - from) * (i + 1) / steps) * 10) / 10.0, 0.0, 0, overload = false))
        }
    }

    fun hold(weight: Double, seconds: Double) = pour(weight, weight, seconds)

    override fun start() {
        commands += "start"
    }

    override fun stop() {
        commands += "stop"
    }

    override fun tare() {
        commands += "tare"
    }

    override fun timer(action: TimerAction) {
        commands += "timer ${action.name.lowercase()}"
    }
}
