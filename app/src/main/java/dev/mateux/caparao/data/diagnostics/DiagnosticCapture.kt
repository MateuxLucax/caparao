package dev.mateux.caparao.data.diagnostics

import kotlinx.coroutines.flow.StateFlow

data class CaptureHistory(val pendingUploads: Int = 0, val lastSentAtEpochMillis: Long = 0L)

interface DiagnosticCapture {
    val state: StateFlow<CaptureWriterState>
    val history: StateFlow<CaptureHistory>

    suspend fun start(): Boolean

    suspend fun stop(): CaptureWriterState

    suspend fun refresh()

    suspend fun clear()
}
