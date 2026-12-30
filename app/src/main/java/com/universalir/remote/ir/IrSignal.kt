package com.universalir.remote.ir

/**
 * A ready-to-send signal: the carrier in Hz, then alternating on/off times in microseconds,
 * starting with "on". This is exactly what ConsumerIrManager.transmit() expects.
 */
class IrSignal(val frequency: Int, val pattern: IntArray) {

    val durationMicros: Long get() = pattern.sumOf { it.toLong() }

    override fun equals(other: Any?): Boolean =
        other is IrSignal && other.frequency == frequency && other.pattern.contentEquals(pattern)

    override fun hashCode(): Int = 31 * frequency + pattern.contentHashCode()
}

/** Collects marks (LED on) and spaces (LED off), merging neighbours of the same kind. */
internal class PulseBuilder {
    private val durations = ArrayList<Int>()

    /** Even indexes are marks, so the next append is a mark when the size is even. */
    fun mark(micros: Int): PulseBuilder {
        if (durations.size % 2 == 0) durations.add(micros)
        else durations[durations.lastIndex] += micros
        return this
    }

    fun space(micros: Int): PulseBuilder {
        when {
            durations.isEmpty() -> Unit // A signal cannot start with silence.
            durations.size % 2 == 1 -> durations.add(micros)
            else -> durations[durations.lastIndex] += micros
        }
        return this
    }

    /** Appends [bits] bits of [value] using pulse-distance coding. */
    fun bits(value: Long, bits: Int, msbFirst: Boolean, mark: Int, one: Int, zero: Int): PulseBuilder {
        for (i in 0 until bits) {
            val shift = if (msbFirst) bits - 1 - i else i
            mark(mark)
            space(if ((value shr shift) and 1L == 1L) one else zero)
        }
        return this
    }

    fun bytes(data: IntArray, msbFirst: Boolean, mark: Int, one: Int, zero: Int): PulseBuilder {
        for (byte in data) bits(byte.toLong(), 8, msbFirst, mark, one, zero)
        return this
    }

    fun totalMicros(): Int = durations.sum()

    fun build(frequency: Int): IrSignal = IrSignal(frequency, durations.toIntArray())
}
