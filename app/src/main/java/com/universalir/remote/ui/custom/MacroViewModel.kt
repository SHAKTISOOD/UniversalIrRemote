package com.universalir.remote.ui.custom

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.universalir.remote.data.catalog.CodeCatalog
import com.universalir.remote.data.repository.MacroRepository
import com.universalir.remote.data.repository.RemoteRepository
import com.universalir.remote.domain.model.Macro
import com.universalir.remote.domain.model.MacroStep
import com.universalir.remote.domain.model.RemoteButton
import com.universalir.remote.domain.model.SavedRemote
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MacroState(
    val name: String = "",
    val steps: List<MacroStep> = emptyList(),
    val isDone: Boolean = false
) {
    val canSave: Boolean get() = name.isNotBlank() && steps.isNotEmpty()
    val canAddStep: Boolean get() = steps.size < Macro.MAX_STEPS
}

/** Edits an existing macro, or a new one when the id is 0. */
class MacroViewModel(
    savedStateHandle: SavedStateHandle,
    private val catalog: CodeCatalog,
    remoteRepository: RemoteRepository,
    private val macros: MacroRepository
) : ViewModel() {

    private val macroId: Long = checkNotNull(savedStateHandle["id"])
    val isNew: Boolean = macroId == 0L

    private val _state = MutableStateFlow(MacroState())
    val state: StateFlow<MacroState> = _state.asStateFlow()

    val remotes: StateFlow<List<SavedRemote>> =
        remoteRepository.remotes.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        if (!isNew) viewModelScope.launch {
            macros.getMacro(macroId)?.let { _state.value = MacroState(it.name, it.steps) }
        }
    }

    fun buttons(remote: SavedRemote): List<RemoteButton> = catalog.buttons(remote.category, remote.codeSetId)

    fun setName(name: String) = _state.update { it.copy(name = name) }

    fun addStep(remoteId: Long, button: RemoteButton) = _state.update {
        if (it.canAddStep) it.copy(steps = it.steps + MacroStep(remoteId, button)) else it
    }

    fun removeStep(index: Int) = _state.update {
        it.copy(steps = it.steps.filterIndexed { i, _ -> i != index })
    }

    fun save() {
        val current = _state.value
        if (!current.canSave) return
        viewModelScope.launch {
            macros.save(Macro(macroId, current.name, current.steps))
            _state.update { it.copy(isDone = true) }
        }
    }

    fun delete() {
        viewModelScope.launch {
            macros.delete(macroId)
            _state.update { it.copy(isDone = true) }
        }
    }
}
