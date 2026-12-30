package com.universalir.remote.ir

import com.universalir.remote.domain.model.AcFan
import com.universalir.remote.domain.model.AcMode
import com.universalir.remote.domain.model.AcState
import com.universalir.remote.domain.model.RemoteButton
import com.universalir.remote.ir.ac.AcEncoder
import com.universalir.remote.ir.ac.AcProtocol
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Expected values are frames captured from real remotes or published with the protocols. */
class AcEncoderTest {

    private val on = AcState(power = true)

    private fun hex(bytes: IntArray) = bytes.joinToString(" ") { it.toString(16).uppercase().padStart(2, '0') }

    @Test
    fun voltas() {
        val state = AcState(power = false, temperature = 23, fan = AcFan.HIGH)
        assertEquals("33 28 00 17 3B 3B 3B 11 00 CB", hex(AcEncoder.voltasBytes(state)))
    }

    @Test
    fun lloyd() {
        assertEquals("36 0F F0 80 30 00 00 00 0E 08 80 00 00 00 84", hex(AcEncoder.lloydBytes(on)))
        assertEquals("36 0F F0 00 30 00 00 00 0E 08 80 00 00 00 04", hex(AcEncoder.lloydBytes(on.copy(power = false))))
        assertEquals("36 0F F5 80 30 00 00 00 0E 0C 80 00 00 00 7B", hex(AcEncoder.lloydBytes(on.copy(mode = AcMode.DRY))))
        assertEquals("36 0F 50 80 30 00 00 00 04 08 80 00 00 00 2E", hex(AcEncoder.lloydBytes(on.copy(fan = AcFan.MEDIUM))))
        assertEquals("36 0F F0 87 30 00 00 00 0E 08 80 00 00 00 7D", hex(AcEncoder.lloydBytes(on.copy(swing = true))))
        assertEquals("36 0F F0 80 3C 00 00 00 0E 08 80 00 00 00 78", hex(AcEncoder.lloydBytes(on.copy(temperature = 30))))
    }

    @Test
    fun blueStar() {
        val fixed = AcEncoder.blueStarBytes(on.copy(fan = AcFan.HIGH, swing = true))
        // Capture "fan3": cool, 24 degrees. Only the louvre position can differ.
        assertEquals("D5 FF D7 33 FA 5F FA 5F FF 7F 41 FD DC", hex(fixed))
        val dry = AcEncoder.blueStarBytes(on.copy(mode = AcMode.DRY, fan = AcFan.LOW, swing = true))
        assertEquals("D5 FF B7 3B FA 5F FA 5F FF 7F 29 FD DC", hex(dry))
    }

    @Test
    fun daikin() {
        val bytes = AcEncoder.daikinBytes(AcState(power = true, temperature = 15, mode = AcMode.DRY))
        assertEquals("11 DA 27 00 C5 00 00 D7", hex(bytes.sliceArray(0 until 8)))
        assertEquals("11 DA 27 00 42 00 00 54", hex(bytes.sliceArray(8 until 16)))
        assertEquals(bytes.slice(16 until 34).sum() and 0xFF, bytes[34])
        val short = AcEncoder.daikin152Bytes(AcState(true, 20, AcMode.COOL, AcFan.LOW, swing = true))
        assertEquals("11 DA 27 00 00 31 28 00 3F 00 00 00 00 00 00 C5 00 00 6F", hex(short))
    }

    @Test
    fun lg() {
        val state = on.copy(fan = AcFan.HIGH)
        assertEquals(0x880094D, AcEncoder.lgCode(state, RemoteButton.TEMP_UP))
        assertEquals(0x88C0051, AcEncoder.lgCode(state.copy(power = false), RemoteButton.POWER))
        assertEquals(0x8813149, AcEncoder.lgCode(state.copy(swing = true), RemoteButton.SWING))
    }

    @Test
    fun tclGreeAndCoolix() {
        assertEquals("23 CB 26 01 00 24 03 07 40 00 00 00 80 03", hex(AcEncoder.tcl112Bytes(on)))
        assertEquals(0xB2BF40, AcEncoder.coolixCode(on, RemoteButton.POWER))
        assertEquals("09 08 60 50 00 20 00 D0", hex(AcEncoder.greeBytes(on)))
    }

    @Test
    fun everyProtocolStaysWithinAndroidsTwoSecondLimit() {
        for (protocol in AcProtocol.entries) for (mode in AcMode.entries) for (fan in AcFan.entries) {
            for (temperature in 10..40) {
                val signal = AcEncoder.encode(protocol, AcState(true, temperature, mode, fan, true), RemoteButton.TEMP_UP)
                assertTrue("$protocol", signal.durationMicros < 2_000_000 && signal.pattern.all { it > 0 })
            }
        }
    }
}
