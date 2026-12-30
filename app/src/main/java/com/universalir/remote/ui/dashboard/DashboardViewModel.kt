package com.universalir.remote.ui.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.universalir.remote.data.repository.IrController
import com.universalir.remote.data.repository.MacroRepository
import com.universalir.remote.data.repository.RemoteRepository
import com.universalir.remote.domain.model.HomeRoom
import com.universalir.remote.domain.model.Macro
import com.universalir.remote.domain.model.RemoteButton
import com.universalir.remote.domain.model.SavedRemote
import com.universalir.remote.ir.IrLogEntry
import com.universalir.remote.ir.IrTransmitter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Remotes in one room; [room] is null for remotes that have none. */
data class RoomSection(val room: HomeRoom?, val remotes: List<SavedRemote>)

data class DashboardState(
    val isLoading: Boolean = true,
    val sections: List<RoomSection> = emptyList(),
    val macros: List<Macro> = emptyList()
) {
    val hasRemotes: Boolean get() = sections.any { it.remotes.isNotEmpty() }
}

class DashboardViewModel(
    private val remotes: RemoteRepository,
    private val macros: MacroRepository,
    private val controller: IrController,
    private val transmitter: IrTransmitter
) : ViewModel() {

    val isDemoMode: Boolean = transmitter.isDemoMode
    val log: StateFlow<List<IrLogEntry>> = transmitter.log

    val state: StateFlow<DashboardState> =
        combine(remotes.rooms, remotes.remotes, macros.macros) { rooms, saved, macroList ->
            val byRoom = saved.groupBy { it.roomId }
            val sections = rooms.map { RoomSection(it, byRoom[it.id].orEmpty()) } +
                listOfNotNull(byRoom[null]?.let { RoomSection(null, it) })
            DashboardState(isLoading = false, sections = sections, macros = macroList)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DashboardState())

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    fun press(remote: SavedRemote, button: RemoteButton) {
        viewModelScope.launch { _message.value = controller.press(remote.id, button) }
    }

    fun run(macro: Macro) {
        viewModelScope.launch { _message.value = controller.run(macro) ?: "${macro.name} sent" }
    }

    fun addRoom(name: String) {
        viewModelScope.launch { remotes.addRoom(name) }
    }

    fun renameRoom(room: HomeRoom, name: String) {
        viewModelScope.launch { remotes.renameRoom(room.id, name) }
    }

    /** Remotes in the room are kept and move to "Other remotes". */
    fun deleteRoom(room: HomeRoom) {
        viewModelScope.launch { remotes.deleteRoom(room.id) }
    }

    fun clearLog() = transmitter.clearLog()

    fun messageShown() {
        _message.value = null
    }
}
