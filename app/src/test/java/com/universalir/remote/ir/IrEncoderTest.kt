package com.universalir.remote.ir

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class IrEncoderTest {

    /** Reads pulse-distance data back out of a pattern, LSB first. */
    private fun decode(pattern: IntArray, bits: Int, threshold: Int): Long {
        var value = 0L
        for (i in 0 until bits) if (pattern[3 + 2 * i] > threshold) value = value or (1L shl i)
        return value
    }

    /** Captures drift by some microseconds, so compare within a tolerance. */
    private fun assertClose(expected: IntArray, actual: IntArray, tolerance: Int = 60) {
        assertTrue("pattern too short", actual.size >= expected.size)
        expected.forEachIndexed { i, micros ->
            assertTrue("index $i: expected $micros, got ${actual[i]}", kotlin.math.abs(micros - actual[i]) <= tolerance)
        }
    }

    @Test
    fun necSendsAddressAndCommandWithInverses() {
        val signal = IrEncoder.encode(IrProtocol.NEC, 0x04, 0x08)
        assertEquals(38_000, signal.frequency)
        assertEquals(9000, signal.pattern[0])
        assertEquals(4500, signal.pattern[1])
        assertEquals(68, signal.pattern.size)
        assertEquals(108_000L, signal.durationMicros)
        assertEquals(0xF708FB04L, decode(signal.pattern, 32, 1000))
    }

    @Test
    fun extendedNecSendsSixteenBitFieldsUnchanged() {
        val signal = IrEncoder.encode(IrProtocol.NECEXT, 0xF300, 0x6E91)
        assertEquals(0x6E91F300L, decode(signal.pattern, 32, 1000))
    }

    @Test
    fun samsungRepeatsItsAddress() {
        val signal = IrEncoder.encode(IrProtocol.SAMSUNG32, 0x07, 0x02)
        assertEquals(4500, signal.pattern[0])
        assertEquals(0xFD020707L, decode(signal.pattern, 32, 1000))
    }

    @Test
    fun sonyPowerIsSentThreeTimes() {
        val signal = IrEncoder.encode(IrProtocol.SIRC12, 0x01, 0x15)
        assertEquals(40_000, signal.frequency)
        // 0x15 then address 1, LSB first: 1010100 10000
        val bits = (0 until 12).map { if (signal.pattern[2 + 2 * it] == 1200) '1' else '0' }.joinToString("")
        assertEquals("101010010000", bits)
        assertEquals(3, signal.pattern.count { it == 2400 })
        assertEquals(135_000L, signal.durationMicros)
    }

    @Test
    fun rc5PowerMatchesKnownPattern() {
        // Address 0, command 12, toggle 0: bits 1 1 0 00000 001100
        val signal = IrEncoder.encode(IrProtocol.RC5, 0, 12)
        val expected = intArrayOf(
            889, 889, 1778, 889,
            889, 889, 889, 889, 889, 889, 889, 889, 889, 889, 889, 889, 889, 1778,
            889, 889, 1778, 889, 889
        )
        assertClose(expected, signal.pattern, tolerance = 0)
    }

    @Test
    fun rc5ToggleChangesTheSignal() {
        assertNotEquals(
            IrEncoder.encode(IrProtocol.RC5, 0, 12, toggle = false),
            IrEncoder.encode(IrProtocol.RC5, 0, 12, toggle = true)
        )
    }

    @Test
    fun rc6ModeZeroStartsWithLeaderAndStartBit() {
        val signal = IrEncoder.encode(IrProtocol.RC6, 0, 12)
        assertEquals(36_000, signal.frequency)
        assertClose(intArrayOf(2664, 888, 444, 888, 444, 444, 444, 444, 444, 888, 888), signal.pattern, 0)
    }

    @Test
    fun tataSkyPowerMatchesCapture() {
        val capture = intArrayOf(
            2663, 888, 444, 444, 444, 444, 444, 888, 444, 888, 888, 444, 444, 444, 444, 444, 444, 444, 444, 444,
            444, 444, 444, 444, 444, 444, 444, 444, 444, 444, 444, 444, 444, 444, 444, 444, 444, 444, 444, 444,
            444, 444, 888, 444, 444, 888, 444, 444, 444
        )
        assertClose(capture, IrEncoder.encode(IrProtocol.RC6_SKY, 0, 0x0C).pattern, tolerance = 2)
    }

    @Test
    fun xiaomiHomeMatchesCapture() {
        val capture = intArrayOf(
            987, 609, 586, 1177, 587, 589, 586, 882, 587, 1177, 587, 588,
            587, 588, 588, 1471, 586, 884, 586, 590, 586, 1471, 586
        )
        assertClose(capture, IrEncoder.encode(IrProtocol.XIAOMI, 0x86, 0x0D).pattern, tolerance = 10)
    }

    @Test
    fun rcaInvertsItsPayload() {
        val signal = IrEncoder.encode(IrProtocol.RCA, 0x0F, 0x54)
        assertEquals(0xAB054FL, decode(signal.pattern, 24, 1500))
    }

    @Test
    fun codeStringsCanOverrideTheirCodeSet() {
        assertEquals(
            IrEncoder.encode(IrProtocol.SIRC15, 0x97, 0x23),
            IrEncoder.encodeCode("SIRC15:97:23", IrProtocol.SIRC12, 1)
        )
        assertEquals(
            IrEncoder.encode(IrProtocol.NEC, 4, 8),
            IrEncoder.encodeCode("08", IrProtocol.NEC, 4)
        )
        assertEquals(IrSignal(38_000, intArrayOf(9000, 4500, 560)), IrEncoder.encodeCode("RAW:38000:9000, 4500,560", null, 0))
    }

    @Test
    fun prontoRoundTrips() {
        val original = IrEncoder.encode(IrProtocol.NEC, 4, 8)
        val parsed = ProntoParser.parse(ProntoParser.format(original))
        assertTrue(kotlin.math.abs(parsed.frequency - original.frequency) < 300)
        assertClose(original.pattern, parsed.pattern, tolerance = 30)
    }

    @Test(expected = IllegalArgumentException::class)
    fun prontoRejectsWrongLength() {
        ProntoParser.parse("0000 006D 0002 0000 0010 0010")
    }
}
