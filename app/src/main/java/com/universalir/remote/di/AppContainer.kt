package com.universalir.remote.di

import android.content.Context
import com.universalir.remote.data.catalog.CodeCatalog
import com.universalir.remote.data.db.AppDatabase
import com.universalir.remote.data.repository.IrController
import com.universalir.remote.data.repository.MacroRepository
import com.universalir.remote.data.repository.RemoteRepository
import com.universalir.remote.ir.IrTransmitter

/** Creates the app's long-lived objects. Small enough that a DI framework would add only overhead. */
class AppContainer(context: Context) {
    private val database = AppDatabase.create(context)

    val catalog = CodeCatalog {
        context.assets.open("ir_codes.json").bufferedReader().use { it.readText() }
    }
    val transmitter = IrTransmitter(context)
    val remoteRepository = RemoteRepository(database.remoteDao())
    val macroRepository = MacroRepository(database.macroDao())
    val irController = IrController(catalog, remoteRepository, transmitter)
}
