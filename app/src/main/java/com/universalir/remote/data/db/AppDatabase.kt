package com.universalir.remote.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        RoomEntity::class, RemoteEntity::class, PinnedButtonEntity::class,
        MacroEntity::class, MacroStepEntity::class
    ],
    version = 1,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun remoteDao(): RemoteDao
    abstract fun macroDao(): MacroDao

    companion object {
        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "remotes.db").build()
    }
}
