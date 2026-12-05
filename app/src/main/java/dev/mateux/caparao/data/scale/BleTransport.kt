package dev.mateux.caparao.data.scale

import kotlinx.coroutines.flow.Flow

interface BleTransport {
    fun readiness(): BleReadiness

    suspend fun scan(timeoutMs: Long): String?

    suspend fun open(address: String)

    suspend fun write(frame: ByteArray)

    fun close()

    val events: Flow<BleEvent>
}

enum class BleReadiness { READY, BLUETOOTH_OFF, PERMISSION_MISSING }

sealed interface BleEvent {
    class Notification(val bytes: ByteArray) : BleEvent

    data object LinkLost : BleEvent
}

class BleException(val reason: Reason, message: String) : Exception(message) {
    enum class Reason {
        PAIRING_REFUSED,

        FAILED,
    }
}
