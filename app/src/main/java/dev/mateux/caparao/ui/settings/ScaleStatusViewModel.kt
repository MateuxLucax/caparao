package dev.mateux.caparao.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.mateux.caparao.data.scale.ScaleSource
import dev.mateux.caparao.model.ScaleReading
import dev.mateux.caparao.model.ScaleState
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class ScaleStatusUiState(val scale: ScaleState = ScaleState.Idle, val reading: ScaleReading? = null, val log: List<String> = emptyList())

class ScaleStatusViewModel(private val scale: ScaleSource) : ViewModel() {
    val uiState: StateFlow<ScaleStatusUiState> = combine(scale.state, scale.reading, scale.log, ::ScaleStatusUiState)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ScaleStatusUiState(scale.state.value, scale.reading.value, scale.log.value))

    fun reconnect() {
        scale.stop()
        scale.start()
    }
}
