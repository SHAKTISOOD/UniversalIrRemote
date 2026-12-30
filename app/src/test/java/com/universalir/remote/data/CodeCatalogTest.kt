package com.universalir.remote.data

import com.universalir.remote.data.catalog.CodeCatalog
import com.universalir.remote.domain.model.AcState
import com.universalir.remote.domain.model.DeviceCategory
import com.universalir.remote.domain.model.RemoteButton
import com.universalir.remote.ir.IrEncoder
import com.universalir.remote.ir.IrProtocol
import com.universalir.remote.ir.ac.AcEncoder
import com.universalir.remote.ir.ac.AcProtocol
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Catches typos in ir_codes.json at build time, before they reach a phone. */
class CodeCatalogTest {

    private val catalog = CodeCatalog { File("src/main/assets/ir_codes.json").readText() }

    @Test
    fun everyBundledCodeEncodes() {
        for (category in DeviceCategory.entries) {
            val brands = catalog.brands(category)
            assertTrue("$category has no brands", brands.isNotEmpty())
            for (set in brands.flatMap { it.codeSets }) {
                if (category == DeviceCategory.AC) {
                    val protocol = AcProtocol.parse(requireNotNull(set.protocol))
                    assertNotNull(AcEncoder.encode(protocol, AcState(power = true), RemoteButton.POWER))
                } else {
                    assertTrue("${set.id} has no power code", "POWER" in set.buttons)
                    for ((name, code) in set.buttons) {
                        assertNotNull("${set.id}: unknown button $name", RemoteButton.parse(name))
                        IrEncoder.encodeCode(code, set.protocol?.let(IrProtocol::parse), set.address.toInt(16))
                    }
                }
            }
        }
    }

    @Test
    fun codeSetIdsAreUnique() {
        val ids = DeviceCategory.entries.flatMap { catalog.brands(it) }.flatMap { it.codeSets }.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
    }
}
