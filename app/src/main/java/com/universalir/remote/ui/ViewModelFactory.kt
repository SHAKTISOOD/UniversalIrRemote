package com.universalir.remote.ui

import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.universalir.remote.IrRemoteApp
import com.universalir.remote.di.AppContainer
import com.universalir.remote.ui.custom.CustomizeViewModel
import com.universalir.remote.ui.custom.MacroViewModel
import com.universalir.remote.ui.dashboard.DashboardViewModel
import com.universalir.remote.ui.pairing.PairingViewModel
import com.universalir.remote.ui.remote.RemoteViewModel

/** Builds every ViewModel from the AppContainer. */
val AppViewModelFactory = viewModelFactory {
    initializer {
        val app = container()
        DashboardViewModel(app.remoteRepository, app.macroRepository, app.irController, app.transmitter)
    }
    initializer {
        val app = container()
        PairingViewModel(app.catalog, app.remoteRepository, app.irController)
    }
    initializer {
        val app = container()
        RemoteViewModel(createSavedStateHandle(), app.catalog, app.remoteRepository, app.irController)
    }
    initializer {
        val app = container()
        CustomizeViewModel(createSavedStateHandle(), app.catalog, app.remoteRepository)
    }
    initializer {
        val app = container()
        MacroViewModel(createSavedStateHandle(), app.catalog, app.remoteRepository, app.macroRepository)
    }
}

private fun CreationExtras.container(): AppContainer = (this[APPLICATION_KEY] as IrRemoteApp).container
