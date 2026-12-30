package com.universalir.remote.data.repository

import com.universalir.remote.data.db.PinnedButtonEntity
import com.universalir.remote.data.db.RemoteDao
import com.universalir.remote.data.db.RemoteEntity
import com.universalir.remote.data.db.RemoteWithPins
import com.universalir.remote.data.db.RoomEntity
import com.universalir.remote.domain.model.AcState
import com.universalir.remote.domain.model.HomeRoom
import com.universalir.remote.domain.model.RemoteButton
import com.universalir.remote.domain.model.SavedRemote
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RemoteRepository(private val dao: RemoteDao) {

    val rooms: Flow<List<HomeRoom>> =
        dao.observeRooms().map { rooms -> rooms.map { HomeRoom(it.id, it.name) } }

    val remotes: Flow<List<SavedRemote>> =
        dao.observeRemotes().map { remotes -> remotes.map { it.toDomain() } }

    fun remote(id: Long): Flow<SavedRemote?> = dao.observeRemote(id).map { it?.toDomain() }

    suspend fun getRemote(id: Long): SavedRemote? = dao.getRemote(id)?.toDomain()

    suspend fun addRoom(name: String): Long = dao.insertRoom(RoomEntity(name = name.trim()))

    suspend fun renameRoom(id: Long, name: String) = dao.renameRoom(id, name.trim())

    suspend fun deleteRoom(id: Long) = dao.deleteRoom(id)

    suspend fun addRemote(remote: SavedRemote): Long = dao.insertRemote(
        RemoteEntity(
            name = remote.name.trim(),
            category = remote.category,
            brandName = remote.brandName,
            codeSetId = remote.codeSetId,
            roomId = remote.roomId
        )
    )

    suspend fun updateRemote(id: Long, name: String, roomId: Long?) = dao.updateRemote(id, name.trim(), roomId)

    suspend fun saveAcState(id: Long, state: AcState) =
        dao.updateAcState(id, state.power, state.temperature, state.mode, state.fan, state.swing)

    suspend fun setPins(id: Long, buttons: List<RemoteButton>) =
        dao.replacePins(id, buttons.mapIndexed { index, button -> PinnedButtonEntity(id, button, index) })

    suspend fun deleteRemote(id: Long) = dao.deleteRemote(id)

    private fun RemoteWithPins.toDomain() = SavedRemote(
        id = remote.id,
        name = remote.name,
        category = remote.category,
        brandName = remote.brandName,
        codeSetId = remote.codeSetId,
        roomId = remote.roomId,
        acState = AcState(remote.acPower, remote.acTemperature, remote.acMode, remote.acFan, remote.acSwing),
        pinned = pins.sortedBy { it.position }.map { it.button }
    )
}
