package dev.mateux.caparao.data.scale

import java.util.UUID

object DotProtocol {
    val SERVICE_UUID: UUID = UUID.fromString("0000fff0-0000-1000-8000-00805f9b34fb")

    val NOTIFY_UUID: UUID = UUID.fromString("0000fff1-0000-1000-8000-00805f9b34fb")

    val WRITE_UUID: UUID = UUID.fromString("0000fff2-0000-1000-8000-00805f9b34fb")

    const val HEADER_1: Byte = 0xA5.toByte()
    const val HEADER_2: Byte = 0x5A

    const val HEADER_SIZE = 6
    const val CRC_SIZE = 2

    const val MAX_PAYLOAD = 64

    const val TYPE_NOTIFY = 0x01
    const val TYPE_READ = 0x02
    const val TYPE_WRITE = 0x03

    const val CMD_WEIGHT = 0x01
    const val CMD_TIMER = 0x02
    const val CMD_BATTERY = 0x05
    const val CMD_UNIT = 0x06
    const val CMD_MODE = 0x08
    const val CMD_TARE = 0x0D
    const val CMD_MODEL = 0x13

    private const val TIMER_START = 0x01
    private const val TIMER_PAUSE = 0x02
    private const val TIMER_RESET = 0x03
    private const val UNIT_GRAMS = 0x00
    private const val MODE_STANDARD = 0x01

    fun tare(): ByteArray = frame(TYPE_WRITE, CMD_TARE)

    fun timerStart(): ByteArray = frame(TYPE_WRITE, CMD_TIMER, TIMER_START)

    fun timerPause(): ByteArray = frame(TYPE_WRITE, CMD_TIMER, TIMER_PAUSE)

    fun timerReset(): ByteArray = frame(TYPE_WRITE, CMD_TIMER, TIMER_RESET)

    fun unitGrams(): ByteArray = frame(TYPE_WRITE, CMD_UNIT, UNIT_GRAMS)

    fun standardMode(): ByteArray = frame(TYPE_WRITE, CMD_MODE, MODE_STANDARD, 0x00)

    fun readBattery(): ByteArray = frame(TYPE_READ, CMD_BATTERY)

    fun readModel(): ByteArray = frame(TYPE_READ, CMD_MODEL)

    fun crc16(data: ByteArray, offset: Int = 0, length: Int = data.size - offset): Int {
        var crc = 0xFFFF
        for (i in offset until offset + length) {
            crc = crc xor (data[i].toInt() and 0xFF)
            repeat(8) { crc = if (crc and 1 != 0) (crc ushr 1) xor 0xA001 else crc ushr 1 }
        }
        return crc
    }

    private fun frame(type: Int, cmd: Int, vararg payload: Int): ByteArray {
        val body = HEADER_SIZE + payload.size
        val out = ByteArray(body + CRC_SIZE)
        out[0] = HEADER_1
        out[1] = HEADER_2
        out[2] = type.toByte()
        out[3] = cmd.toByte()
        out[4] = (payload.size ushr 8).toByte()
        out[5] = payload.size.toByte()
        payload.forEachIndexed { i, b -> out[HEADER_SIZE + i] = b.toByte() }
        val crc = crc16(out, 0, body)
        out[body] = (crc ushr 8).toByte()
        out[body + 1] = crc.toByte()
        return out
    }
}
