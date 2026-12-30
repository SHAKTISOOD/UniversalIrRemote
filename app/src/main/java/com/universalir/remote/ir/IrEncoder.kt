package com.universalir.remote.ir

/** Turns protocol + address + command into microsecond pulse patterns. */
object IrEncoder {

    fun encode(protocol: IrProtocol, address: Int, command: Int, toggle: Boolean = false): IrSignal =
        when (protocol) {
            IrProtocol.NEC -> nec(address, command)
            IrProtocol.NECEXT -> necExtended(address, command)
            IrProtocol.SAMSUNG32 -> samsung32(address, command)
            IrProtocol.SIRC12 -> sirc(address, command, addressBits = 5)
            IrProtocol.SIRC15 -> sirc(address, command, addressBits = 8)
            IrProtocol.SIRC20 -> sirc(address, command, addressBits = 13)
            IrProtocol.RC5 -> rc5(address, command, toggle)
            IrProtocol.RC6 -> rc6(mode = 0, payload = (address and 0xFF shl 8) or (command and 0xFF), bits = 16, toggle)
            IrProtocol.RC6_SKY -> rc6(mode = 6, payload = (address and 0xFFF shl 8) or (command and 0xFF), bits = 20, toggle)
            IrProtocol.RCA -> rca(address, command)
            IrProtocol.XIAOMI -> xiaomi(address, command)
        }

    /**
     * Encodes one entry of ir_codes.json. Accepted forms:
     *  - `"0C"`: command only, using the code set's protocol and address
     *  - `"SIRC15:97:23"`: protocol, address and command, all explicit
     *  - `"PRONTO:0000 006D ..."`: a Pronto Hex string
     *  - `"RAW:38000:9000,4500,560"`: frequency, then raw microseconds
     */
    fun encodeCode(
        code: String,
        defaultProtocol: IrProtocol?,
        defaultAddress: Int,
        toggle: Boolean = false
    ): IrSignal {
        val parts = code.trim().split(":", limit = 3)
        return when {
            parts[0].equals("PRONTO", ignoreCase = true) && parts.size == 2 -> ProntoParser.parse(parts[1])
            parts[0].equals("RAW", ignoreCase = true) && parts.size == 3 -> raw(parts[1], parts[2])
            parts.size == 3 -> encode(IrProtocol.parse(parts[0]), parts[1].toInt(16), parts[2].toInt(16), toggle)
            parts.size == 1 -> encode(
                requireNotNull(defaultProtocol) { "Code '$code' needs a protocol on its code set" },
                defaultAddress,
                parts[0].toInt(16),
                toggle
            )
            else -> throw IllegalArgumentException("Unrecognised IR code: $code")
        }
    }

    private fun raw(frequency: String, timings: String): IrSignal {
        val pattern = timings.split(",").map { it.trim().toInt() }
        require(pattern.isNotEmpty() && pattern.all { it > 0 }) { "Raw timings must be positive" }
        return IrSignal(frequency.trim().toInt(), pattern.toIntArray())
    }

    private const val NEC_FRAME = 108_000

    private fun nec(address: Int, command: Int): IrSignal {
        // Addresses above FF are the 16-bit form, which has no inverted copy.
        val addressBits = if (address > 0xFF) address and 0xFFFF else withInverse(address)
        return necFrame(9000, 4500, addressBits.toLong() or (withInverse(command).toLong() shl 16))
    }

    private fun necExtended(address: Int, command: Int): IrSignal =
        necFrame(9000, 4500, (address and 0xFFFF).toLong() or ((command and 0xFFFF).toLong() shl 16))

    private fun samsung32(address: Int, command: Int): IrSignal {
        val a = address and 0xFF
        return necFrame(4500, 4500, (a or (a shl 8)).toLong() or (withInverse(command).toLong() shl 16))
    }

    private fun necFrame(headerMark: Int, headerSpace: Int, data: Long): IrSignal {
        val pulses = PulseBuilder().mark(headerMark).space(headerSpace)
            .bits(data, 32, msbFirst = false, mark = 560, one = 1690, zero = 560)
            .mark(560)
        return pulses.space(NEC_FRAME - pulses.totalMicros()).build(38_000)
    }

    private fun withInverse(value: Int): Int = (value and 0xFF) or ((value.inv() and 0xFF) shl 8)

    /** Sony receivers ignore a single frame, so each press sends three, 45 ms apart. */
    private fun sirc(address: Int, command: Int, addressBits: Int): IrSignal {
        val data = (command and 0x7F) or (address shl 7)
        val pulses = PulseBuilder()
        repeat(3) { frame ->
            pulses.mark(2400).space(600)
            for (i in 0 until 7 + addressBits) {
                pulses.mark(if ((data shr i) and 1 == 1) 1200 else 600).space(600)
            }
            pulses.space(45_000 * (frame + 1) - pulses.totalMicros())
        }
        return pulses.build(40_000)
    }

    /** RC5: 14 Manchester bits. A 1 is space then mark. Commands 64-127 clear the second start bit. */
    private fun rc5(address: Int, command: Int, toggle: Boolean): IrSignal {
        val half = 889
        val fieldBit = if (command and 0x40 == 0) 1 else 0
        val data = (1 shl 13) or (fieldBit shl 12) or ((if (toggle) 1 else 0) shl 11) or
            ((address and 0x1F) shl 6) or (command and 0x3F)
        val pulses = PulseBuilder()
        for (i in 13 downTo 0) {
            if ((data shr i) and 1 == 1) pulses.space(half).mark(half) else pulses.mark(half).space(half)
        }
        return pulses.space(89_000).build(36_000)
    }

    /** RC6: Manchester with the opposite polarity to RC5 and a double-width toggle bit. */
    private fun rc6(mode: Int, payload: Int, bits: Int, toggle: Boolean): IrSignal {
        val unit = 444
        val pulses = PulseBuilder().mark(6 * unit).space(2 * unit)
        fun bit(isOne: Boolean, width: Int) {
            if (isOne) pulses.mark(width).space(width) else pulses.space(width).mark(width)
        }
        bit(true, unit)
        for (i in 2 downTo 0) bit((mode shr i) and 1 == 1, unit)
        bit(toggle, 2 * unit)
        for (i in bits - 1 downTo 0) bit((payload shr i) and 1 == 1, unit)
        return pulses.space(82_000).build(36_000)
    }

    /** RCA: 4-bit address and 8-bit command, then both inverted. Bits are sent LSB first. */
    private fun rca(address: Int, command: Int): IrSignal {
        val data = (address and 0xF) or ((command and 0xFF) shl 4)
        val frame = data.toLong() or ((data.inv() and 0xFFF).toLong() shl 12)
        return PulseBuilder().mark(4000).space(4000)
            .bits(frame, 24, msbFirst = false, mark = 500, one = 2000, zero = 1000)
            .mark(500).space(8000)
            .build(38_000)
    }

    /** Xiaomi: address, command and an XOR checksum nibble; each space length carries two bits. */
    private fun xiaomi(address: Int, command: Int): IrSignal {
        val checksum = (address shr 4) xor address xor (command shr 4) xor command and 0xF
        val data = ((address and 0xFF) shl 12) or ((command and 0xFF) shl 4) or checksum
        val spaces = intArrayOf(590, 883, 1177, 1471)
        val pulses = PulseBuilder()
        repeat(3) {
            pulses.mark(987).space(607)
            for (shift in 18 downTo 0 step 2) pulses.mark(587).space(spaces[(data shr shift) and 0b11])
            pulses.mark(587).space(12_530)
        }
        return pulses.build(38_000)
    }
}
