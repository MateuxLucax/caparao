package dev.mateux.caparao.data.scale

import dev.mateux.caparao.model.ScaleReading
import dev.mateux.caparao.model.ScaleState
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow

interface ScaleSource {
    val state: StateFlow<ScaleState>

    val reading: StateFlow<ScaleReading?>

    val readings: SharedFlow<ScaleReading>

    val log: StateFlow<List<String>>

    fun start()

    fun stop()

    fun tare()

    fun timer(action: TimerAction)
}

enum class TimerAction { START, PAUSE, RESET }
