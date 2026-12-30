package com.universalir.remote.data.db

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.universalir.remote.domain.model.AcFan
import com.universalir.remote.domain.model.AcMode
import com.universalir.remote.domain.model.DeviceCategory
import com.universalir.remote.domain.model.RemoteButton

@Entity(tableName = "rooms")
data class RoomEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String
)

@Entity(
    tableName = "remotes",
    foreignKeys = [
        ForeignKey(
            entity = RoomEntity::class,
            parentColumns = ["id"],
            childColumns = ["roomId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [Index("roomId")]
)
data class RemoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val category: DeviceCategory,
    val brandName: String,
    val codeSetId: String,
    val roomId: Long?,
    val acPower: Boolean = false,
    val acTemperature: Int = 24,
    val acMode: AcMode = AcMode.COOL,
    val acFan: AcFan = AcFan.AUTO,
    val acSwing: Boolean = false
)

@Entity(
    tableName = "pinned_buttons",
    primaryKeys = ["remoteId", "button"],
    foreignKeys = [
        ForeignKey(
            entity = RemoteEntity::class,
            parentColumns = ["id"],
            childColumns = ["remoteId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class PinnedButtonEntity(
    val remoteId: Long,
    val button: RemoteButton,
    val position: Int
)

data class RemoteWithPins(
    @Embedded val remote: RemoteEntity,
    @Relation(parentColumn = "id", entityColumn = "remoteId") val pins: List<PinnedButtonEntity>
)

@Entity(tableName = "macros")
data class MacroEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String
)

@Entity(
    tableName = "macro_steps",
    foreignKeys = [
        ForeignKey(
            entity = MacroEntity::class,
            parentColumns = ["id"],
            childColumns = ["macroId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = RemoteEntity::class,
            parentColumns = ["id"],
            childColumns = ["remoteId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("macroId"), Index("remoteId")]
)
data class MacroStepEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val macroId: Long,
    val position: Int,
    val remoteId: Long,
    val button: RemoteButton,
    val delayAfterMs: Long
)

data class MacroWithSteps(
    @Embedded val macro: MacroEntity,
    @Relation(parentColumn = "id", entityColumn = "macroId") val steps: List<MacroStepEntity>
)
