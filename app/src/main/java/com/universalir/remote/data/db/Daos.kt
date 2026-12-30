package com.universalir.remote.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import com.universalir.remote.domain.model.AcFan
import com.universalir.remote.domain.model.AcMode
import kotlinx.coroutines.flow.Flow

@Dao
interface RemoteDao {
    @Query("SELECT * FROM rooms ORDER BY id")
    fun observeRooms(): Flow<List<RoomEntity>>

    @Insert
    suspend fun insertRoom(room: RoomEntity): Long

    @Query("UPDATE rooms SET name = :name WHERE id = :id")
    suspend fun renameRoom(id: Long, name: String)

    @Query("DELETE FROM rooms WHERE id = :id")
    suspend fun deleteRoom(id: Long)

    @Transaction
    @Query("SELECT * FROM remotes ORDER BY id")
    fun observeRemotes(): Flow<List<RemoteWithPins>>

    @Transaction
    @Query("SELECT * FROM remotes WHERE id = :id")
    fun observeRemote(id: Long): Flow<RemoteWithPins?>

    @Transaction
    @Query("SELECT * FROM remotes WHERE id = :id")
    suspend fun getRemote(id: Long): RemoteWithPins?

    @Insert
    suspend fun insertRemote(remote: RemoteEntity): Long

    @Query("UPDATE remotes SET name = :name, roomId = :roomId WHERE id = :id")
    suspend fun updateRemote(id: Long, name: String, roomId: Long?)

    @Query(
        "UPDATE remotes SET acPower = :power, acTemperature = :temperature, acMode = :mode, " +
            "acFan = :fan, acSwing = :swing WHERE id = :id"
    )
    suspend fun updateAcState(id: Long, power: Boolean, temperature: Int, mode: AcMode, fan: AcFan, swing: Boolean)

    @Query("DELETE FROM remotes WHERE id = :id")
    suspend fun deleteRemote(id: Long)

    @Insert
    suspend fun insertPins(pins: List<PinnedButtonEntity>)

    @Query("DELETE FROM pinned_buttons WHERE remoteId = :remoteId")
    suspend fun clearPins(remoteId: Long)

    @Transaction
    suspend fun replacePins(remoteId: Long, pins: List<PinnedButtonEntity>) {
        clearPins(remoteId)
        insertPins(pins)
    }
}

@Dao
interface MacroDao {
    @Transaction
    @Query("SELECT * FROM macros ORDER BY id")
    fun observeMacros(): Flow<List<MacroWithSteps>>

    @Transaction
    @Query("SELECT * FROM macros WHERE id = :id")
    suspend fun getMacro(id: Long): MacroWithSteps?

    @Insert
    suspend fun insertMacro(macro: MacroEntity): Long

    @Query("UPDATE macros SET name = :name WHERE id = :id")
    suspend fun renameMacro(id: Long, name: String)

    @Insert
    suspend fun insertSteps(steps: List<MacroStepEntity>)

    @Query("DELETE FROM macro_steps WHERE macroId = :macroId")
    suspend fun clearSteps(macroId: Long)

    @Query("DELETE FROM macros WHERE id = :id")
    suspend fun deleteMacro(id: Long)

    @Transaction
    suspend fun saveMacro(id: Long, name: String, steps: List<MacroStepEntity>) {
        val macroId = if (id == 0L) insertMacro(MacroEntity(name = name)) else id.also { renameMacro(it, name) }
        clearSteps(macroId)
        insertSteps(steps.map { it.copy(macroId = macroId) })
    }
}
