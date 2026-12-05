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
