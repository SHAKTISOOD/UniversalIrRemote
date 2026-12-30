package com.universalir.remote.ui.custom

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.universalir.remote.data.catalog.CodeCatalog
import com.universalir.remote.data.repository.RemoteRepository
import com.universalir.remote.domain.model.HomeRoom
import com.universalir.remote.domain.model.RemoteButton
import com.universalir.remote.domain.model.SavedRemote
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CustomizeState(
    val remote: SavedRemote? = null,
    val buttons: List<RemoteButton> = emptyList(),
    val name: String = "",
    val roomId: Long? = null,
    val pinned: List<RemoteButton> = emptyList(),
    val isDone: Boolean = false,
    val isDeleted: Boolean = false
)

class CustomizeViewModel(
    savedStateHandle: SavedStateHandle,
    private val catalog: CodeCatalog,
    private val remotes: RemoteRepository
) : ViewModel() {

    private val remoteId: Long = checkNotNull(savedStateHandle["id"])

    private val _state = MutableStateFlow(CustomizeState())
    val state: StateFlow<CustomizeState> = _state.asStateFlow()

    val rooms: StateFlow<List<HomeRoom>> =
        remotes.rooms.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        viewModelScope.launch {
            val remote = remotes.getRemote(remoteId)
            _state.value = if (remote == null) CustomizeState(isDeleted = true) else CustomizeState(
                remote = remote,
                buttons = catalog.buttons(remote.category, remote.codeSetId),
                name = remote.name,
                roomId = remote.roomId,
                pinned = remote.pinned
            )
        }
    }

    fun setName(name: String) = _state.update { it.copy(name = name) }

    fun setRoom(roomId: Long?) = _state.update { it.copy(roomId = roomId) }

    fun togglePin(button: RemoteButton) = _state.update {
        when {
            button in it.pinned -> it.copy(pinned = it.pinned - button)
            it.pinned.size < MAX_PINS -> it.copy(pinned = it.pinned + button)
            else -> it
        }
    }

    fun save() {
        val current = _state.value
        val remote = current.remote ?: return
        viewModelScope.launch {
            remotes.updateRemote(remoteId, current.name.ifBlank { remote.name }, current.roomId)
            remotes.setPins(remoteId, current.pinned)
            _state.update { it.copy(isDone = true) }
        }
    }

    fun delete() {
        viewModelScope.launch {
            remotes.deleteRemote(remoteId)
            _state.update { it.copy(isDeleted = true) }
        }
    }

    companion object {
        const val MAX_PINS = 4
    }
}
