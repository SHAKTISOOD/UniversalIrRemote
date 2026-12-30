package com.universalir.remote.domain.model

/** A room in the user's home. */
data class HomeRoom(val id: Long, val name: String)

/** A remote the user has paired. [acState] only matters for air conditioners. */
data class SavedRemote(
    val id: Long,
    val name: String,
    val category: DeviceCategory,
    val brandName: String,
    val codeSetId: String,
    val roomId: Long?,
    val acState: AcState = AcState(),
    val pinned: List<RemoteButton> = emptyList()
)

data class MacroStep(val remoteId: Long, val button: RemoteButton, val delayAfterMs: Long = 600)

data class Macro(val id: Long, val name: String, val steps: List<MacroStep>) {
    companion object {
        const val MAX_STEPS = 5
    }
}
