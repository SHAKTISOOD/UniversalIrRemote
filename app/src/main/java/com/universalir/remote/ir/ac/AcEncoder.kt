package com.universalir.remote.ir.ac

import com.universalir.remote.domain.model.AcFan
import com.universalir.remote.domain.model.AcMode
import com.universalir.remote.domain.model.AcState
import com.universalir.remote.domain.model.RemoteButton
import com.universalir.remote.ir.IrSignal
import com.universalir.remote.ir.PulseBuilder

/** AC protocols, with the temperature range each one can express. */
enum class AcProtocol(val minTemp: Int, val maxTemp: Int) {
    VOLTAS(16, 30),
    DAIKIN(18, 32),
    DAIKIN152(18, 32),
    LG(16, 30),
    LG2(16, 30),
    BLUESTAR(16, 30),
    LLOYD(16, 30),
    TCL112(16, 31),
    GREE(16, 30),
    COOLIX(17, 30);

    companion object {
        fun parse(name: String): AcProtocol =
            entries.firstOrNull { it.name.equals(name.trim(), ignoreCase = true) }
                ?: throw IllegalArgumentException("Unknown AC protocol: $name")
    }
}

/**
 * Builds AC signals. Unlike a TV remote, an AC remote sends its whole state on every press, so
 * these frames are assembled from [AcState] and finished with each brand's checksum.
 *
 * Frame layouts follow the public protocol research in IRremoteESP8266, Flipper-IRDB (Lloyd) and
 * harshbhosale01/Bluestar-AC-IR-codes (Blue Star).
 */
object AcEncoder {

    private const val KHZ_38 = 38_000
    private const val TRAILING_GAP = 40_000

    /** [button] is the key just pressed. LG and Coolix send swing as a separate command. */
    fun encode(protocol: AcProtocol, state: AcState, button: RemoteButton): IrSignal {
        val safe = state.copy(temperature = state.temperature.coerceIn(protocol.minTemp, protocol.maxTemp))
        return when (protocol) {
            AcProtocol.VOLTAS -> voltasPulses(voltasBytes(safe))
            AcProtocol.LLOYD -> voltasPulses(lloydBytes(safe))
            AcProtocol.DAIKIN -> daikin(safe)
            AcProtocol.DAIKIN152 -> daikin152(safe)
            AcProtocol.LG -> lg(lgCode(safe, button), headerMark = 8500, headerSpace = 4250, bitMark = 550)
            AcProtocol.LG2 -> lg(lgCode(safe, button), headerMark = 3200, headerSpace = 9900, bitMark = 480)
            AcProtocol.BLUESTAR -> blueStar(safe)
            AcProtocol.TCL112 -> tcl112(safe)
            AcProtocol.GREE -> gree(safe)
            AcProtocol.COOLIX -> coolix(coolixCode(safe, button))
        }
    }

    private fun IntArray.sum(from: Int, untilIndex: Int): Int {
        var total = 0
        for (i in from until untilIndex) total += this[i]
        return total and 0xFF
    }

    // --- Voltas and Lloyd: no header, long marks, checksum is the inverted byte sum ---

    internal fun voltasBytes(state: AcState): IntArray {
        val mode = when (state.mode) {
            AcMode.COOL, AcMode.AUTO -> 8 // This remote has no auto mode; cool is its default.
            AcMode.DRY -> 4
            AcMode.FAN -> 1
        }
        val fan = when {
            state.mode == AcMode.DRY -> 4
            state.fan == AcFan.LOW -> 4
            state.fan == AcFan.MEDIUM -> 2
            state.fan == AcFan.HIGH || state.mode == AcMode.FAN -> 1
            else -> 7
        }
        val temperature = if (state.mode == AcMode.DRY) 24 else state.temperature
        val bytes = intArrayOf(
            0x33,
            (fan shl 5) or mode,
            (if (state.power) 0x80 else 0) or (if (state.swing) 0x07 else 0),
            0x10 or (temperature - 16),
            0x3B, 0x3B, 0x3B, 0x11, 0x00, 0
        )
        bytes[9] = bytes.sum(0, 9).inv() and 0xFF
        return bytes
    }

    internal fun lloydBytes(state: AcState): IntArray {
        val mode = when (state.mode) {
            AcMode.COOL -> 0
            AcMode.DRY -> 5
            AcMode.FAN -> 4
            AcMode.AUTO -> 8
        }
        val fan = when (state.fan) {
            AcFan.AUTO -> 0xF
            AcFan.LOW -> 0x3
            AcFan.MEDIUM -> 0x5
            AcFan.HIGH -> 0x9
        }
        val bytes = intArrayOf(
            0x36, 0x0F,
            (fan shl 4) or mode,
            (if (state.power) 0x80 else 0) or (if (state.swing) 0x07 else 0),
            0x20 + (state.temperature - 16) * 2,
            0, 0, 0,
            fan and 0xE,
            if (state.mode == AcMode.DRY) 0x0C else 0x08,
            0x80,
            0, 0, 0, 0
        )
        bytes[14] = bytes.sum(0, 14).inv() and 0xFF
        return bytes
    }

    private fun voltasPulses(bytes: IntArray): IrSignal =
        PulseBuilder().bytes(bytes, msbFirst = true, mark = 1026, one = 2553, zero = 554)
            .mark(1026).space(TRAILING_GAP).build(KHZ_38)

    // --- Daikin ---

    private fun daikinMode(mode: AcMode) = when (mode) {
        AcMode.AUTO -> 0
        AcMode.DRY -> 2
        AcMode.COOL -> 3
        AcMode.FAN -> 6
    }

    private fun daikinFan(fan: AcFan) = when (fan) {
        AcFan.AUTO -> 0xA
        AcFan.LOW -> 3
        AcFan.MEDIUM -> 5
        AcFan.HIGH -> 7
    }

    internal fun daikinBytes(state: AcState): IntArray {
        val b = IntArray(35)
        for (start in intArrayOf(0, 8, 16)) {
            b[start] = 0x11
            b[start + 1] = 0xDA
            b[start + 2] = 0x27
        }
        b[4] = 0xC5
        b[12] = 0x42
        b[21] = 0x08 or (daikinMode(state.mode) shl 4) or (if (state.power) 1 else 0)
        b[22] = state.temperature * 2
        b[24] = (daikinFan(state.fan) shl 4) or (if (state.swing) 0xF else 0)
        b[27] = 0x06
        b[28] = 0x60
        b[31] = 0xC0
        b[7] = b.sum(0, 7)
        b[15] = b.sum(8, 15)
        b[34] = b.sum(16, 34)
        return b
    }

    private fun daikin(state: AcState): IrSignal {
        val bytes = daikinBytes(state)
        val pulses = PulseBuilder()
            .bits(0, 5, msbFirst = false, mark = 428, one = 1280, zero = 428)
            .mark(428).space(29_428)
        for (section in listOf(0 until 8, 8 until 16, 16 until 35)) {
            pulses.mark(3650).space(1623)
                .bytes(bytes.sliceArray(section), msbFirst = false, mark = 428, one = 1280, zero = 428)
                .mark(428).space(29_428)
        }
        return pulses.build(KHZ_38)
    }

    internal fun daikin152Bytes(state: AcState): IntArray {
        val b = IntArray(19)
        b[0] = 0x11
        b[1] = 0xDA
        b[2] = 0x27
        b[5] = (daikinMode(state.mode) shl 4) or (if (state.power) 1 else 0)
        b[6] = when (state.mode) {
            AcMode.FAN -> 0x60 shl 1
            AcMode.DRY -> 18 shl 1
            else -> state.temperature shl 1
        }
        b[8] = (daikinFan(state.fan) shl 4) or (if (state.swing) 0xF else 0)
        b[15] = 0xC5
        b[18] = b.sum(0, 18)
        return b
    }

    private fun daikin152(state: AcState): IrSignal = PulseBuilder()
        .bits(0, 5, msbFirst = false, mark = 433, one = 1529, zero = 433)
        .mark(433).space(25_182)
        .mark(3492).space(1718)
        .bytes(daikin152Bytes(state), msbFirst = false, mark = 433, one = 1529, zero = 433)
        .mark(433).space(25_182)
        .build(KHZ_38)

    // --- LG: 28 bits, the last four being the sum of the previous four nibbles ---

    private const val LG_OFF = 0x88C0051
    private const val LG_SWING_ON = 0x8813149
    private const val LG_SWING_OFF = 0x881315A

    internal fun lgCode(state: AcState, button: RemoteButton): Int {
        if (!state.power) return LG_OFF
        if (button == RemoteButton.SWING) return if (state.swing) LG_SWING_ON else LG_SWING_OFF
        val mode = when (state.mode) {
            AcMode.COOL -> 0
            AcMode.DRY -> 1
            AcMode.FAN -> 2
            AcMode.AUTO -> 3
        }
        val fan = when (state.fan) {
            AcFan.AUTO -> 5
            AcFan.LOW -> 0
            AcFan.MEDIUM -> 2
            AcFan.HIGH -> 4
        }
        val command = (mode shl 8) or ((state.temperature - 15) shl 4) or fan
        val checksum = ((command shr 8) + (command shr 4 and 0xF) + (command and 0xF)) and 0xF
        return (0x88 shl 20) or (command shl 4) or checksum
    }

    private fun lg(code: Int, headerMark: Int, headerSpace: Int, bitMark: Int): IrSignal = PulseBuilder()
        .mark(headerMark).space(headerSpace)
        .bits(code.toLong(), 28, msbFirst = true, mark = bitMark, one = 1600, zero = 550)
        .mark(bitMark).space(TRAILING_GAP)
        .build(KHZ_38)

    // --- Blue Star: 13 bytes; the remote transmits every bit inverted ---

    internal fun blueStarBytes(state: AcState): IntArray {
        val mode = when (state.mode) {
            AcMode.AUTO -> 0
            AcMode.COOL -> 2
            AcMode.DRY -> 4
            AcMode.FAN -> 6
        }
        val fan = when (state.fan) {
            AcFan.AUTO -> 0x10
            AcFan.LOW -> 0x04
            AcFan.MEDIUM -> 0x08
            AcFan.HIGH -> 0x0C
        }
        val swing = if (state.swing) 0xC0 else 0x60 // Moving louvre, or parked near the middle.
        val bytes = intArrayOf(
            0x2A,
            if (state.power) 0 else 1,
            (mode shl 4) or (state.temperature - 16),
            swing or fan,
            0x05, 0xA0, 0x05, 0xA0, 0x00, 0x80, 0, 0x02, 0x23
        )
        bytes[10] = (bytes.sum(0, bytes.size) + 0xB1) and 0xFF
        return bytes.map { it.inv() and 0xFF }.toIntArray()
    }

    private fun blueStar(state: AcState): IrSignal = PulseBuilder()
        .mark(4958).space(5034)
        .bytes(blueStarBytes(state), msbFirst = true, mark = 468, one = 1550, zero = 554)
        .mark(4958).space(TRAILING_GAP)
        .build(KHZ_38)

    // --- TCL112: common to many ACs built by TCL for other brands ---

    internal fun tcl112Bytes(state: AcState): IntArray {
        val mode = when (state.mode) {
            AcMode.DRY -> 2
            AcMode.COOL -> 3
            AcMode.FAN -> 7
            AcMode.AUTO -> 8
        }
        val fan = when {
            state.fan == AcFan.LOW -> 2
            state.fan == AcFan.MEDIUM -> 3
            state.fan == AcFan.HIGH || state.mode == AcMode.FAN -> 5
            else -> 0
        }
        val bytes = intArrayOf(
            0x23, 0xCB, 0x26, 0x01, 0x00,
            if (state.power) 0x24 else 0x20,
            mode,
            31 - state.temperature,
            0x40 or fan or (if (state.swing) 0x38 else 0),
            0, 0, 0, 0x80, 0
        )
        bytes[13] = bytes.sum(0, 13)
        return bytes
    }

    private fun tcl112(state: AcState): IrSignal = PulseBuilder()
        .mark(3000).space(1650)
        .bytes(tcl112Bytes(state), msbFirst = false, mark = 500, one = 1050, zero = 325)
        .mark(500).space(TRAILING_GAP)
        .build(KHZ_38)

    // --- Gree ---

    internal fun greeBytes(state: AcState): IntArray {
        val mode = when (state.mode) {
            AcMode.AUTO -> 0
            AcMode.COOL -> 1
            AcMode.DRY -> 2
            AcMode.FAN -> 3
        }
        val fan = when {
            state.mode == AcMode.DRY || state.fan == AcFan.LOW -> 1
            state.fan == AcFan.MEDIUM -> 2
            state.fan == AcFan.HIGH -> 3
            else -> 0
        }
        val temperature = if (state.mode == AcMode.AUTO) 25 else state.temperature
        val b = intArrayOf(
            mode or (if (state.power) 0x08 else 0) or (fan shl 4) or (if (state.swing) 0x40 else 0),
            temperature - 16,
            0x20 or (if (state.power) 0x40 else 0),
            0x50,
            if (state.swing) 0x01 else 0x00,
            0x20,
            0x00,
            0x00
        )
        var sum = 10
        for (i in 0..3) sum += b[i] and 0xF
        for (i in 4..6) sum += b[i] shr 4
        b[7] = (sum and 0xF) shl 4
        return b
    }

    private fun gree(state: AcState): IrSignal {
        val bytes = greeBytes(state)
        return PulseBuilder().mark(9000).space(4500)
            .bytes(bytes.sliceArray(0 until 4), msbFirst = false, mark = 620, one = 1600, zero = 540)
            .bits(0b010, 3, msbFirst = false, mark = 620, one = 1600, zero = 540)
            .mark(620).space(19_980)
            .bytes(bytes.sliceArray(4 until 8), msbFirst = false, mark = 620, one = 1600, zero = 540)
            .mark(620).space(TRAILING_GAP)
            .build(KHZ_38)
    }

    // --- Coolix (Midea family): 24 bits, each byte followed by its inverse, frame sent twice ---

    private const val COOLIX_OFF = 0xB27BE0
    private const val COOLIX_SWING_TOGGLE = 0xB26BE0
    private val COOLIX_TEMPERATURES = intArrayOf(0, 1, 3, 2, 6, 7, 5, 4, 12, 13, 9, 8, 10, 11)

    internal fun coolixCode(state: AcState, button: RemoteButton): Int {
        if (!state.power) return COOLIX_OFF
        if (button == RemoteButton.SWING) return COOLIX_SWING_TOGGLE
        // Fan-only is sent as "dry" with a special temperature code.
        val mode = when (state.mode) {
            AcMode.COOL -> 0
            AcMode.DRY, AcMode.FAN -> 1
            AcMode.AUTO -> 2
        }
        val fan = when {
            state.mode == AcMode.DRY || state.mode == AcMode.AUTO -> 0
            state.fan == AcFan.AUTO -> 5
            state.fan == AcFan.LOW -> 4
            state.fan == AcFan.MEDIUM -> 2
            else -> 1
        }
        val temperature = if (state.mode == AcMode.FAN) 0xE else COOLIX_TEMPERATURES[state.temperature - 17]
        return 0xB20000 or (fan shl 13) or 0x1F00 or (temperature shl 4) or (mode shl 2)
    }

    private fun coolix(code: Int): IrSignal {
        val pulses = PulseBuilder()
        repeat(2) {
            pulses.mark(4692).space(4416)
            for (shift in intArrayOf(16, 8, 0)) {
                val byte = (code shr shift) and 0xFF
                pulses.bytes(intArrayOf(byte, byte.inv() and 0xFF), msbFirst = true, mark = 552, one = 1656, zero = 552)
            }
            pulses.mark(552).space(5244)
        }
        return pulses.build(KHZ_38)
    }
}
