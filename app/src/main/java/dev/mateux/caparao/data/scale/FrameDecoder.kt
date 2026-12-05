package dev.mateux.caparao.data.scale

import dev.mateux.caparao.model.ScaleBattery
import dev.mateux.caparao.model.ScaleReading

sealed class ScaleMessage {
    data class Weight(val reading: ScaleReading) : ScaleMessage()

    data class Battery(val battery: ScaleBattery) : ScaleMessage()

    data class Ack(val cmd: Int) : ScaleMessage()

    data class Model(val model: String) : ScaleMessage()

    class Unknown(val type: Int, val cmd: Int, val payload: ByteArray) : ScaleMessage() {
        override fun equals(other: Any?) =
            other is Unknown && type == other.type && cmd == other.cmd && payload.contentEquals(other.payload)

        override fun hashCode() = (type * 31 + cmd) * 31 + payload.contentHashCode()

        override fun toString() = "Unknown(type=$type, cmd=$cmd, payload=${payload.joinToString("") { "%02x".format(it) }})"
    }
}

class FrameDecoder {
    private val buffer = ByteArray(MAX_BUFFER)
    private var size = 0
    private var bufferStartOffset = 0L
    private var nextOffset = 0L

    var lastCompletedFrames: List<DecodedScaleFrame> = emptyList()
        private set
    var pendingFrameHeader: Pair<Int, Int>? = null
        private set
    var pendingFrameStartOffset: Int? = null
        private set

    val hasPendingBytes: Boolean get() = size > 0

    fun feed(chunk: ByteArray): List<ScaleMessage> {
        val chunkStartOffset = nextOffset
        nextOffset += chunk.size
        append(chunk, chunkStartOffset)
        val messages = mutableListOf<ScaleMessage>()
        val frames = mutableListOf<DecodedScaleFrame>()
        while (true) {
            val start = indexOfHeader()
            if (start < 0) {
                val keep = if (size > 0 && buffer[size - 1] == DotProtocol.HEADER_1) 1 else 0
                discard(size - keep)
                break
            }
            discard(start)
            if (size < DotProtocol.HEADER_SIZE) break
            val length = ((buffer[4].toInt() and 0xFF) shl 8) or (buffer[5].toInt() and 0xFF)
            if (length > DotProtocol.MAX_PAYLOAD) {
                discard(1)
                continue
            }
            val total = DotProtocol.HEADER_SIZE + length + DotProtocol.CRC_SIZE
            if (size < total) break
            val payload = buffer.copyOfRange(DotProtocol.HEADER_SIZE, DotProtocol.HEADER_SIZE + length)
            val message = decode(buffer[2].toInt() and 0xFF, buffer[3].toInt() and 0xFF, payload)
            val startOffset = (bufferStartOffset - chunkStartOffset).toInt()
            frames += DecodedScaleFrame(message, buffer.copyOfRange(0, total), startOffset, startOffset + total)
            messages += message
            discard(total)
        }
        lastCompletedFrames = frames
        pendingFrameHeader = if (size >= DotProtocol.HEADER_SIZE && buffer[0] == DotProtocol.HEADER_1 && buffer[1] == DotProtocol.HEADER_2) {
            (buffer[2].toInt() and 0xFF) to (buffer[3].toInt() and 0xFF)
        } else null
        pendingFrameStartOffset = if (size > 0) maxOf(0, (bufferStartOffset - chunkStartOffset).toInt()) else null
        return messages
    }

    fun reset() {
        size = 0
        bufferStartOffset = nextOffset
        lastCompletedFrames = emptyList()
        pendingFrameHeader = null
        pendingFrameStartOffset = null
    }

    private fun append(chunk: ByteArray, chunkStartOffset: Long) {
        val from = maxOf(0, chunk.size - MAX_BUFFER)
        val count = chunk.size - from
        val appendStartOffset = chunkStartOffset + from
        if (size + count > MAX_BUFFER) discard(size + count - MAX_BUFFER)
        if (size == 0) bufferStartOffset = appendStartOffset
        else if (bufferStartOffset + size != appendStartOffset) {
            discard(size)
            bufferStartOffset = appendStartOffset
        }
        chunk.copyInto(buffer, size, from)
        size += count
    }

    private fun discard(count: Int) {
        buffer.copyInto(buffer, 0, count, size)
        size -= count
        bufferStartOffset += count
    }

    private fun indexOfHeader(): Int {
        for (i in 0 until size - 1) {
            if (buffer[i] == DotProtocol.HEADER_1 && buffer[i + 1] == DotProtocol.HEADER_2) return i
        }
        return -1
    }

    private fun decode(type: Int, cmd: Int, p: ByteArray): ScaleMessage = when {
        type == DotProtocol.TYPE_NOTIFY && cmd == DotProtocol.CMD_WEIGHT && p.size in WEIGHT_SIZES ->
            ScaleMessage.Weight(
                ScaleReading(
                    weightGrams = int32(p, 0) / 10.0,
                    flowGramsPerSecond = int16(p, 4) / 10.0,
                    timerSeconds = uint16(p, 6),
                    overload = p.size > 8 && p[8].toInt() != 0,
                ),
            )
        (type == DotProtocol.TYPE_READ || type == DotProtocol.TYPE_NOTIFY) && cmd == DotProtocol.CMD_BATTERY && p.size >= 2 ->
            ScaleMessage.Battery(ScaleBattery(percent = p[1].toInt() and 0xFF, bars = p[0].toInt() and 0xFF))
        type == DotProtocol.TYPE_READ && cmd == DotProtocol.CMD_MODEL ->
            ScaleMessage.Model(String(p, Charsets.US_ASCII).trimEnd('\u0000'))
        type == DotProtocol.TYPE_WRITE -> ScaleMessage.Ack(cmd)
        else -> ScaleMessage.Unknown(type, cmd, p)
    }

    private fun uint16(p: ByteArray, at: Int) = ((p[at].toInt() and 0xFF) shl 8) or (p[at + 1].toInt() and 0xFF)

    private fun int16(p: ByteArray, at: Int) = uint16(p, at).toShort().toInt()

    private fun int32(p: ByteArray, at: Int) = (uint16(p, at) shl 16) or uint16(p, at + 2)

    private companion object {
        const val MAX_BUFFER = 512

        val WEIGHT_SIZES = 8..9
    }
}

data class DecodedScaleFrame(
    val message: ScaleMessage,
    val bytes: ByteArray,
    val startOffset: Int,
    val endOffset: Int,
)
