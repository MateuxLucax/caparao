package dev.mateux.caparao.model

sealed interface ScaleState {
    data object Idle : ScaleState

    data object Searching : ScaleState

    data object Connecting : ScaleState

    data class Connected(val battery: ScaleBattery?) : ScaleState

    data class Failed(val error: ScaleError, val retrying: Boolean) : ScaleState
}

enum class ScaleError {
    BLUETOOTH_OFF,

    PERMISSION_MISSING,

    NOT_FOUND,

    PAIRED_ELSEWHERE,

    CONNECTION_LOST,
}
