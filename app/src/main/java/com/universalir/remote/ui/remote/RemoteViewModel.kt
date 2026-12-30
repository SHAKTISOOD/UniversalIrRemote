package com.universalir.remote.ui.remote

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.universalir.remote.data.catalog.CodeCatalog
import com.universalir.remote.data.repository.IrController
import com.universalir.remote.data.repository.RemoteRepository
import com.universalir.remote.domain.model.RemoteButton
import com.universalir.remote.domain.model.SavedRemote
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class RemoteState(
    val isLoading: Boolean = true,
    val remote: SavedRemote? = null,
    val available: Set<RemoteButton> = emptySet(),
    val temperatureRange: IntRange = 16..30
)

class RemoteViewModel(
    savedStateHandle: SavedStateHandle,
    private val catalog: CodeCatalog,
    remotes: RemoteRepository,
    private val controller: IrController
) : ViewModel() {

    private val remoteId: Long = checkNotNull(savedStateHandle["id"])

    val state: StateFlow<RemoteState> = remotes.remote(remoteId).map { remote ->
        RemoteState(
            isLoading = false,
            remote = remote,
            available = remote?.let { catalog.buttons(it.category, it.codeSetId).toSet() }.orEmpty(),
            temperatureRange = remote?.let { controller.temperatureRange(it.codeSetId) } ?: 16..30
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RemoteState())

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private var lastPress: Job? = null

    /** Repeats from a held button are dropped while a signal is still going out. */
    fun press(button: RemoteButton, isRepeat: Boolean) {
        if (isRepeat && lastPress?.isActive == true) return
        lastPress = viewModelScope.launch {
            controller.press(remoteId, button, isRepeat)?.let { _message.value = it }
        }
    }

    fun messageShown() {
        _message.value = null
    }
}
