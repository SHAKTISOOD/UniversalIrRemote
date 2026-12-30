package com.universalir.remote.data.repository

import com.universalir.remote.data.catalog.CodeCatalog
import com.universalir.remote.domain.model.AcState
import com.universalir.remote.domain.model.CodeSet
import com.universalir.remote.domain.model.DeviceCategory
import com.universalir.remote.domain.model.Macro
import com.universalir.remote.domain.model.RemoteButton
import com.universalir.remote.ir.IrEncoder
import com.universalir.remote.ir.IrProtocol
import com.universalir.remote.ir.IrSignal
import com.universalir.remote.ir.IrTransmitter
import com.universalir.remote.ir.ac.AcEncoder
import com.universalir.remote.ir.ac.AcProtocol
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Turns "the user pressed this button" into an IR signal. Every function returns null on success
 * or a message to show the user.
 */
class IrController(
    private val catalog: CodeCatalog,
    private val remotes: RemoteRepository,
    private val transmitter: IrTransmitter
) {
    private val pressLock = Mutex()
    private var toggle = false

    /** Set [isRepeat] while a button is held, so toggle-bit protocols see one long press. */
    suspend fun press(remoteId: Long, button: RemoteButton, isRepeat: Boolean = false): String? =
        pressLock.withLock {
            val remote = remotes.getRemote(remoteId) ?: return "This remote no longer exists"
            val codeSet = catalog.codeSet(remote.codeSetId)
                ?: return "The codes for ${remote.name} are no longer in the app. Please pair it again."
            val label = "${remote.name}: ${button.label}"

            if (remote.category == DeviceCategory.AC) {
                pressAc(remoteId, codeSet, remote.acState, button, label)
            } else {
                if (!isRepeat) toggle = !toggle
                send(label) { buttonSignal(codeSet, button) }
            }
        }

    private suspend fun pressAc(
        remoteId: Long,
        codeSet: CodeSet,
        current: AcState,
        button: RemoteButton,
        label: String
    ): String? {
        val protocol = try {
            AcProtocol.parse(codeSet.protocol.orEmpty())
        } catch (e: IllegalArgumentException) {
            return e.message
        }
        val next = current.after(button, protocol.minTemp, protocol.maxTemp)
            ?: return "${button.label} is not available on this AC"
        remotes.saveAcState(remoteId, next)
        val isPowerButton = button in POWER_BUTTONS
        // Changing settings while the AC is off is only remembered; nothing is sent.
        if (!next.power && !isPowerButton) return null
        return send(label) { AcEncoder.encode(protocol, next, button) }
    }

    /** Sends a power signal from a code set that has not been saved yet. */
    suspend fun test(category: DeviceCategory, codeSet: CodeSet): String? = pressLock.withLock {
        toggle = !toggle
        send("Test ${codeSet.name}: Power") {
            if (category == DeviceCategory.AC) {
                val state = AcState(power = true)
                AcEncoder.encode(AcProtocol.parse(codeSet.protocol.orEmpty()), state, RemoteButton.POWER_ON)
            } else {
                buttonSignal(codeSet, RemoteButton.POWER)
            }
        }
    }

    /** Runs each step in order and stops at the first failure. */
    suspend fun run(macro: Macro): String? {
        macro.steps.forEachIndexed { index, step ->
            press(step.remoteId, step.button)?.let { return it }
            if (index < macro.steps.lastIndex) delay(step.delayAfterMs)
        }
        return null
    }

    fun temperatureRange(codeSetId: String): IntRange =
        catalog.codeSet(codeSetId)?.protocol
            ?.let { name -> AcProtocol.entries.firstOrNull { it.name == name } }
            ?.let { it.minTemp..it.maxTemp }
            ?: 16..30

    private fun buttonSignal(codeSet: CodeSet, button: RemoteButton): IrSignal {
        val code = requireNotNull(codeSet.buttons[button.name]) { "This remote has no ${button.label} button" }
        return IrEncoder.encodeCode(
            code = code,
            defaultProtocol = codeSet.protocol?.let(IrProtocol::parse),
            defaultAddress = codeSet.address.toInt(16),
            toggle = toggle
        )
    }

    private suspend fun send(label: String, signal: () -> IrSignal): String? = try {
        transmitter.transmit(label, signal())
    } catch (e: IllegalArgumentException) {
        e.message ?: "This code is not valid"
    }

    private companion object {
        val POWER_BUTTONS = setOf(RemoteButton.POWER, RemoteButton.POWER_ON, RemoteButton.POWER_OFF)
    }
}
