package dev.mateux.caparao.watch

import java.nio.ByteBuffer

enum class WatchState {
    DISCONNECTED,

    SCALE,

    READY,

    BREWING,

    DONE,
}

enum class WatchStepKind { BLOOM, POUR, WAIT, SWIRL, PRESS, STIR }

data class WatchGuide(
    val index: Int,
    val count: Int,
    val kind: WatchStepKind?,
    val targetGrams: Float?,
    val dueInMs: Long?,
    val paceMs: Long?,
)

data class WatchSnapshot(
    val state: WatchState,
    val weightGrams: Float,
    val flowGramsPerSecond: Float,
    val elapsedMs: Long,
    val timerRunning: Boolean,
    val guide: WatchGuide? = null,
) {
    fun encode(): ByteArray = ByteBuffer.allocate(SIZE)
        .put(VERSION)
        .put(state.ordinal.toByte())
        .putFloat(weightGrams)
        .putFloat(flowGramsPerSecond)
        .putLong(elapsedMs)
        .put(if (timerRunning) 1 else 0)
        .put((guide?.index ?: -1).toByte())
        .put((guide?.count ?: -1).toByte())
        .put((guide?.kind?.ordinal ?: -1).toByte())
        .putFloat(guide?.targetGrams ?: Float.NaN)
        .putLong(guide?.dueInMs ?: Long.MIN_VALUE)
        .putLong(guide?.paceMs ?: Long.MIN_VALUE)
        .array()

    companion object {
        private const val VERSION: Byte = 3
        private const val SIZE = 43

        fun decode(bytes: ByteArray): WatchSnapshot? {
            if (bytes.size != SIZE) return null
            val buffer = ByteBuffer.wrap(bytes)
            if (buffer.get() != VERSION) return null
            val state = WatchState.entries.getOrNull(buffer.get().toInt()) ?: return null
            val weight = buffer.getFloat()
            val flow = buffer.getFloat()
            val elapsed = buffer.getLong()
            val timerRunning = buffer.get() == 1.toByte()
            val index = buffer.get().toInt()
            val count = buffer.get().toInt()
            val kind = buffer.get().toInt()
            val target = buffer.getFloat()
            val due = buffer.getLong()
            val pace = buffer.getLong()
            val guide = if (count < 0) null else WatchGuide(
                index,
                count,
                WatchStepKind.entries.getOrNull(kind),
                target.takeUnless { it.isNaN() },
                due.takeUnless { it == Long.MIN_VALUE },
                pace.takeUnless { it == Long.MIN_VALUE },
            )
            return WatchSnapshot(state, weight, flow, elapsed, timerRunning, guide)
        }
    }
}
