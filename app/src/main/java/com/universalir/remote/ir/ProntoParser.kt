package com.universalir.remote.ir

import kotlin.math.roundToInt

/** Converts learned ("0000") Pronto Hex codes to and from microsecond patterns. */
object ProntoParser {

    private const val PRONTO_CLOCK = 0.241246
    private const val LEARNED = 0x0000

    fun parse(pronto: String): IrSignal {
        val words = pronto.trim().split(Regex("\\s+")).map { word ->
            word.toIntOrNull(16)?.takeIf { it in 0..0xFFFF }
                ?: throw IllegalArgumentException("Not a Pronto word: '$word'")
        }
        require(words.size >= 6) { "Pronto code is too short" }
        require(words[0] == LEARNED) { "Only learned Pronto codes (starting 0000) are supported" }
        require(words[1] > 0) { "Pronto frequency word must not be zero" }

        val oncePairs = words[2]
        val repeatPairs = words[3]
        val expected = 4 + 2 * (oncePairs + repeatPairs)
        require(words.size == expected) { "Pronto code has ${words.size} words, expected $expected" }

        val periodMicros = words[1] * PRONTO_CLOCK
        // One press sends the intro sequence, or the repeat sequence when there is no intro.
        val range = if (oncePairs > 0) 4 until 4 + 2 * oncePairs else 4 until expected
        val pattern = range.map { (words[it] * periodMicros).roundToInt().coerceAtLeast(1) }
        return IrSignal((1_000_000 / periodMicros).roundToInt(), pattern.toIntArray())
    }

    /** Formats a signal as Pronto Hex, handy for sharing codes from the debug log. */
    fun format(signal: IrSignal): String {
        val frequencyWord = (1_000_000 / (signal.frequency * PRONTO_CLOCK)).roundToInt()
        val periodMicros = frequencyWord * PRONTO_CLOCK
        val timings = if (signal.pattern.size % 2 == 0) signal.pattern else signal.pattern + 10_000
        val words = listOf(LEARNED, frequencyWord, timings.size / 2, 0) +
            timings.map { (it / periodMicros).roundToInt().coerceIn(1, 0xFFFF) }
        return words.joinToString(" ") { it.toString(16).uppercase().padStart(4, '0') }
    }
}
