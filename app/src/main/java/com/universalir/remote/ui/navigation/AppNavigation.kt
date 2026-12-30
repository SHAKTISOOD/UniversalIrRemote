package com.universalir.remote.ui.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.universalir.remote.ui.custom.CustomizeScreen
import com.universalir.remote.ui.custom.MacroScreen
import com.universalir.remote.ui.dashboard.DashboardScreen
import com.universalir.remote.ui.dashboard.LogScreen
import com.universalir.remote.ui.pairing.PairingScreen
import com.universalir.remote.ui.remote.RemoteScreen

private const val DASHBOARD = "dashboard"
private const val PAIR = "pair"
private const val LOG = "log"
private const val REMOTE = "remote"
private const val CUSTOMIZE = "customize"
private const val MACRO = "macro"

@Composable
fun AppNavigation() {
    val nav = rememberNavController()
    val idArgument = listOf(navArgument("id") { type = NavType.LongType })

    NavHost(navController = nav, startDestination = DASHBOARD) {
        composable(DASHBOARD) {
            DashboardScreen(
                onAddRemote = { nav.navigate(PAIR) },
                onOpenRemote = { nav.navigate("$REMOTE/$it") },
                onEditMacro = { nav.navigate("$MACRO/$it") },
                onOpenLog = { nav.navigate(LOG) }
            )
        }
        composable(PAIR) {
            PairingScreen(
                onClose = { nav.popBackStack() },
                onSaved = { id -> nav.navigate("$REMOTE/$id") { popUpTo(DASHBOARD) } }
            )
        }
        composable(LOG) { LogScreen(onBack = { nav.popBackStack() }) }
        composable("$REMOTE/{id}", arguments = idArgument) {
            RemoteScreen(
                onBack = { nav.popBackStack() },
                onCustomize = { nav.navigate("$CUSTOMIZE/$it") }
            )
        }
        composable("$CUSTOMIZE/{id}", arguments = idArgument) {
            CustomizeScreen(
                onBack = { nav.popBackStack() },
                onDeleted = { nav.popBackStack(DASHBOARD, inclusive = false) }
            )
        }
        composable("$MACRO/{id}", arguments = idArgument) {
            MacroScreen(onBack = { nav.popBackStack() })
        }
    }
}
