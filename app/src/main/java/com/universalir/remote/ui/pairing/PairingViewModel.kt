package com.universalir.remote.ui.pairing

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.universalir.remote.data.catalog.CodeCatalog
import com.universalir.remote.data.repository.IrController
import com.universalir.remote.data.repository.RemoteRepository
import com.universalir.remote.domain.model.Brand
import com.universalir.remote.domain.model.CodeSet
import com.universalir.remote.domain.model.DeviceCategory
import com.universalir.remote.domain.model.HomeRoom
import com.universalir.remote.domain.model.SavedRemote
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class PairingStep { CATEGORY, BRAND, TEST, NO_MATCH, SAVE }

data class PairingState(
    val step: PairingStep = PairingStep.CATEGORY,
    val category: DeviceCategory? = null,
    val brands: List<Brand> = emptyList(),
    val brand: Brand? = null,
    val codeIndex: Int = 0,
    val hasTested: Boolean = false,
    val isSaving: Boolean = false,
    val savedRemoteId: Long? = null,
    val error: String? = null
) {
    val codeSet: CodeSet? get() = brand?.codeSets?.getOrNull(codeIndex)
    val codeCount: Int get() = brand?.codeSets?.size ?: 0
    val suggestedName: String get() = listOfNotNull(brand?.name, category?.label).joinToString(" ")
}

class PairingViewModel(
    private val catalog: CodeCatalog,
    private val remotes: RemoteRepository,
    private val controller: IrController
) : ViewModel() {

    private val _state = MutableStateFlow(PairingState())
    val state: StateFlow<PairingState> = _state.asStateFlow()

    val rooms: StateFlow<List<HomeRoom>> =
        remotes.rooms.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun chooseCategory(category: DeviceCategory) = _state.update {
        PairingState(step = PairingStep.BRAND, category = category, brands = catalog.brands(category))
    }

    fun chooseBrand(brand: Brand) = _state.update {
        it.copy(step = PairingStep.TEST, brand = brand, codeIndex = 0, hasTested = false, error = null)
    }

    fun sendTest() {
        val current = _state.value
        val category = current.category ?: return
        val codeSet = current.codeSet ?: return
        viewModelScope.launch {
            val error = controller.test(category, codeSet)
            _state.update { it.copy(hasTested = true, error = error) }
        }
    }

    fun tryNextCode() = _state.update {
        if (it.codeIndex < it.codeCount - 1) it.copy(codeIndex = it.codeIndex + 1, hasTested = false, error = null)
        else it.copy(step = PairingStep.NO_MATCH, error = null)
    }

    fun itWorked() = _state.update { it.copy(step = PairingStep.SAVE, error = null) }

    /** Saves the remote, first creating [newRoom] when the user typed one. */
    fun save(name: String, roomId: Long?, newRoom: String) {
        val current = _state.value
        val category = current.category ?: return
        val brand = current.brand ?: return
        val codeSet = current.codeSet ?: return
        if (current.isSaving) return
        _state.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            val room = if (newRoom.isNotBlank()) remotes.addRoom(newRoom) else roomId
            val id = remotes.addRemote(
                SavedRemote(
                    id = 0,
                    name = name.ifBlank { current.suggestedName },
                    category = category,
                    brandName = brand.name,
                    codeSetId = codeSet.id,
                    roomId = room
                )
            )
            _state.update { it.copy(savedRemoteId = id) }
        }
    }

    /** Goes back one step. Returns false on the first step, when the screen should close. */
    fun back(): Boolean {
        val previous = when (_state.value.step) {
            PairingStep.CATEGORY -> return false
            PairingStep.BRAND -> PairingStep.CATEGORY
            PairingStep.TEST -> PairingStep.BRAND
            PairingStep.NO_MATCH -> PairingStep.BRAND
            PairingStep.SAVE -> PairingStep.TEST
        }
        _state.update { it.copy(step = previous, error = null) }
        return true
    }
}
