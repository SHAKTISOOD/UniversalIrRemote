package com.universalir.remote.ir

import android.content.Context
import android.hardware.ConsumerIrManager
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** One transmission, kept for the on-screen debug log. */
data class IrLogEntry(
    val id: Long,
    val label: String,
    val signal: IrSignal,
    val error: String?
)

/**
 * Sends signals through the phone's IR blaster. Without one, on an emulator for example, it runs
 * in Demo Mode: everything behaves the same, but signals only go to the log.
 */
class IrTransmitter(context: Context) {

    // Some ROMs return a manager but throw when queried, so treat any failure as "no emitter".
    private val irManager: ConsumerIrManager? = runCatching {
        (context.getSystemService(Context.CONSUMER_IR_SERVICE) as? ConsumerIrManager)
            ?.takeIf { it.hasIrEmitter() }
    }.getOrNull()

    val isDemoMode: Boolean = irManager == null

    private val mutex = Mutex()
    private var nextId = 0L

    private val _log = MutableStateFlow<List<IrLogEntry>>(emptyList())
    val log: StateFlow<List<IrLogEntry>> = _log.asStateFlow()

    /** Returns null on success or a readable error. Presses queue up instead of overlapping. */
    suspend fun transmit(label: String, signal: IrSignal): String? = mutex.withLock {
        val error = withContext(Dispatchers.IO) {
            try {
                // transmit() blocks until the whole pattern has been sent.
                irManager?.transmit(signal.frequency, signal.pattern)
                null
            } catch (e: RuntimeException) {
                Log.e(TAG, "Transmit failed for $label", e)
                e.message ?: "The IR blaster rejected this signal"
            }
        }
        if (isDemoMode) {
            Log.d(TAG, "[DEMO] $label: ${signal.frequency} Hz, ${signal.pattern.joinToString(",")}")
        }
        _log.update { (listOf(IrLogEntry(nextId++, label, signal, error)) + it).take(MAX_LOG) }
        error
    }

    fun clearLog() {
        _log.value = emptyList()
    }

    private companion object {
        const val TAG = "IrTransmitter"
        const val MAX_LOG = 50
    }
}
