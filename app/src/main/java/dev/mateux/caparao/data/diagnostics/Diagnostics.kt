package dev.mateux.caparao.data.diagnostics

import dev.mateux.caparao.model.BrewMode
import dev.mateux.caparao.model.BrewPhase
import dev.mateux.caparao.model.SyncError
import java.util.Locale

sealed interface DiagnosticEvent {
    data object AppForeground : DiagnosticEvent
    data object AppBackground : DiagnosticEvent
    data object ScaleStarted : DiagnosticEvent
    data object ScanStarted : DiagnosticEvent
    data object ScaleNotFound : DiagnosticEvent
    data object ScaleConnecting : DiagnosticEvent
    data object ScaleConnected : DiagnosticEvent
    data object ScaleConnectionFailed : DiagnosticEvent
    data object ScaleLinkLost : DiagnosticEvent
    data object ScaleStopped : DiagnosticEvent
    data object BrewScreenOpened : DiagnosticEvent
    data object BrewScreenClosed : DiagnosticEvent
    data object BrewArmed : DiagnosticEvent
    data object BrewStopRequested : DiagnosticEvent
    data object BrewLiftEnded : DiagnosticEvent
    data object BrewInterrupted : DiagnosticEvent
    data object BrewResultReady : DiagnosticEvent
    data object UploadSucceeded : DiagnosticEvent
    data class UploadFailed(val kind: SyncError.Kind) : DiagnosticEvent
    data object UploadRetried : DiagnosticEvent
    data object SessionStarted : DiagnosticEvent

    data class BrewPhaseChanged(val mode: BrewMode, val phase: BrewPhase) : DiagnosticEvent
}

internal val BrewMode.note: String
    get() = when (this) {
        BrewMode.ESPRESSO -> "espresso"
        BrewMode.FILTER -> "filter"
        BrewMode.FRENCH_PRESS -> "french_press"
    }

internal val BrewPhase.note: String
    get() = when (this) {
        BrewPhase.WAITING_FOR_CUP -> "waiting_for_cup"
        BrewPhase.TARING -> "taring"
        BrewPhase.READY -> "ready"
        BrewPhase.BREWING, BrewPhase.PAUSED -> "brewing"
        BrewPhase.DONE -> "done"
    }

enum class DiagnosticErrorContext {
    SCALE,
    UPLOAD,
    APP,
}

interface Diagnostics {
    fun event(event: DiagnosticEvent)

    fun notification(bytes: ByteArray, classification: DiagnosticFrameClassification)

    fun command(bytes: ByteArray)

    fun disconnect()

    fun error(throwable: Throwable, context: DiagnosticErrorContext)
}

enum class DiagnosticFrameType { WEIGHT, BATTERY, ACK, MODEL, UNKNOWN }

data class DiagnosticFrameClassification(
    val completedFrames: List<DiagnosticFrameType>,
    val hasPartialFrame: Boolean,
    val pendingFrameType: DiagnosticFrameType? = null,
    val discardPendingBytes: Boolean = false,
)

object NoDiagnostics : Diagnostics {
    override fun event(event: DiagnosticEvent) = Unit
    override fun notification(bytes: ByteArray, classification: DiagnosticFrameClassification) = Unit
    override fun command(bytes: ByteArray) = Unit
    override fun disconnect() = Unit
    override fun error(throwable: Throwable, context: DiagnosticErrorContext) = Unit
}

class FanOutDiagnostics(private val sinks: List<Diagnostics>) : Diagnostics {
    constructor(vararg sinks: Diagnostics) : this(sinks.toList())

    override fun event(event: DiagnosticEvent) = sinks.forEach { it.event(event) }
    override fun notification(bytes: ByteArray, classification: DiagnosticFrameClassification) =
        sinks.forEach { it.notification(bytes, classification) }
    override fun command(bytes: ByteArray) = sinks.forEach { it.command(bytes) }
    override fun disconnect() = sinks.forEach { it.disconnect() }
    override fun error(throwable: Throwable, context: DiagnosticErrorContext) = sinks.forEach { it.error(throwable, context) }
}

internal fun DiagnosticEvent.note(): String = when (this) {
    DiagnosticEvent.AppForeground -> "app_foreground"
    DiagnosticEvent.AppBackground -> "app_background"
    DiagnosticEvent.ScaleStarted -> "scale_started"
    DiagnosticEvent.ScanStarted -> "scan_started"
    DiagnosticEvent.ScaleNotFound -> "scale_not_found"
    DiagnosticEvent.ScaleConnecting -> "scale_connecting"
    DiagnosticEvent.ScaleConnected -> "scale_connected"
    DiagnosticEvent.ScaleConnectionFailed -> "scale_connection_failed"
    DiagnosticEvent.ScaleLinkLost -> "scale_link_lost"
    DiagnosticEvent.ScaleStopped -> "scale_stopped"
    DiagnosticEvent.BrewScreenOpened -> "brew_screen_opened"
    DiagnosticEvent.BrewScreenClosed -> "brew_screen_closed"
    DiagnosticEvent.BrewArmed -> "brew_armed"
    DiagnosticEvent.BrewStopRequested -> "brew_stop_requested"
    DiagnosticEvent.BrewLiftEnded -> "brew_lift_end"
    DiagnosticEvent.BrewInterrupted -> "brew_interrupted"
    DiagnosticEvent.BrewResultReady -> "brew_result_ready"
    DiagnosticEvent.UploadSucceeded -> "upload_succeeded"
    is DiagnosticEvent.UploadFailed -> "upload_failed_${kind.name.lowercase(Locale.ROOT)}"
    DiagnosticEvent.UploadRetried -> "upload_retried"
    DiagnosticEvent.SessionStarted -> "session_started"
    is DiagnosticEvent.BrewPhaseChanged -> "brew_${mode.note}_${phase.note}"
}

internal fun DiagnosticEvent.category(): String = when (this) {
    DiagnosticEvent.AppForeground,
    DiagnosticEvent.AppBackground,
    DiagnosticEvent.SessionStarted,
    -> "app"

    DiagnosticEvent.ScaleStarted,
    DiagnosticEvent.ScanStarted,
    DiagnosticEvent.ScaleNotFound,
    DiagnosticEvent.ScaleConnecting,
    DiagnosticEvent.ScaleConnected,
    DiagnosticEvent.ScaleConnectionFailed,
    DiagnosticEvent.ScaleLinkLost,
    DiagnosticEvent.ScaleStopped,
    -> "scale"

    DiagnosticEvent.UploadSucceeded,
    DiagnosticEvent.UploadRetried,
    is DiagnosticEvent.UploadFailed,
    -> "upload"

    DiagnosticEvent.BrewScreenOpened,
    DiagnosticEvent.BrewScreenClosed,
    DiagnosticEvent.BrewArmed,
    DiagnosticEvent.BrewStopRequested,
    DiagnosticEvent.BrewLiftEnded,
    DiagnosticEvent.BrewInterrupted,
    DiagnosticEvent.BrewResultReady,
    is DiagnosticEvent.BrewPhaseChanged,
    -> "brew"
}
