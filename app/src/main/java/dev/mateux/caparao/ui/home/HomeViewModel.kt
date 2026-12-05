package dev.mateux.caparao.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.mateux.caparao.data.scale.ScaleSource
import dev.mateux.caparao.model.ScaleReading
import dev.mateux.caparao.model.ScaleState
import dev.mateux.caparao.watch.ScaleTimer
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class HomeUiState(
    val scale: ScaleState = ScaleState.Idle,
    val reading: ScaleReading? = null,
    val timerRunning: Boolean = false,
)

class HomeViewModel(private val scale: ScaleSource, private val timer: ScaleTimer = ScaleTimer(scale)) : ViewModel() {

    val uiState: StateFlow<HomeUiState> = combine(scale.state, scale.reading, timer.running) { state, reading, running ->
        HomeUiState(state, reading, running && state is ScaleState.Connected)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState(scale.state.value, scale.reading.value))

    fun tare() = scale.tare()

    fun toggleTimer() = timer.toggle()

    fun resetTimer() = timer.reset()

    fun retry() {
        scale.stop()
        scale.start()
    }
}
