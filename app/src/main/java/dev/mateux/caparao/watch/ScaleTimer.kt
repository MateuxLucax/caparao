package dev.mateux.caparao.watch

import dev.mateux.caparao.data.scale.ScaleSource
import dev.mateux.caparao.data.scale.TimerAction
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class ScaleTimer(private val scale: ScaleSource) {
    private val _running = MutableStateFlow(false)
    val running: StateFlow<Boolean> = _running.asStateFlow()

    fun toggle() {
        val running = !_running.value
        scale.timer(if (running) TimerAction.START else TimerAction.PAUSE)
        _running.value = running
    }

    fun reset() {
        scale.timer(TimerAction.RESET)
        _running.value = false
    }
}
