package com.universalir.remote.ui.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.universalir.remote.domain.model.DeviceCategory
import com.universalir.remote.domain.model.HomeRoom
import com.universalir.remote.domain.model.Macro
import com.universalir.remote.domain.model.RemoteButton
import com.universalir.remote.domain.model.SavedRemote
import com.universalir.remote.ui.AppViewModelFactory
import com.universalir.remote.ui.components.ConfirmDialog
import com.universalir.remote.ui.components.MessageEffect
import com.universalir.remote.ui.components.NameDialog
import com.universalir.remote.ui.components.RemoteKey
import com.universalir.remote.ui.components.TextKey
import com.universalir.remote.ui.components.WrapRow
import com.universalir.remote.ui.components.icon

private sealed interface RoomDialog {
    data object Add : RoomDialog
    data class Rename(val room: HomeRoom) : RoomDialog
    data class Remove(val room: HomeRoom) : RoomDialog
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    onAddRemote: () -> Unit,
    onOpenRemote: (Long) -> Unit,
    onEditMacro: (Long) -> Unit,
    onOpenLog: () -> Unit,
    viewModel: DashboardViewModel = viewModel(factory = AppViewModelFactory)
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var dialog by remember { mutableStateOf<RoomDialog?>(null) }

    MessageEffect(message, snackbar, viewModel::messageShown)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("My remotes") },
                actions = {
                    IconButton(onClick = onOpenLog) {
                        Icon(Icons.Filled.BugReport, contentDescription = "Signal log")
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = {
            if (state.hasRemotes) {
                ExtendedFloatingActionButton(
                    onClick = onAddRemote,
                    icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                    text = { Text("Add remote") }
                )
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (viewModel.isDemoMode) item(key = "demo") { DemoBanner(onOpenLog) }

            if (!state.isLoading && !state.hasRemotes) item(key = "empty") { EmptyState(onAddRemote) }

            for (section in state.sections) {
                item(key = "room-${section.room?.id}") {
                    RoomHeader(
                        room = section.room,
                        onRename = { dialog = RoomDialog.Rename(it) },
                        onDelete = { dialog = RoomDialog.Remove(it) }
                    )
                }
                if (section.remotes.isEmpty()) {
                    item(key = "room-empty-${section.room?.id}") {
                        Text("No remotes here yet", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                items(section.remotes, key = { "remote-${it.id}" }) { remote ->
                    RemoteCard(remote, { onOpenRemote(remote.id) }) { viewModel.press(remote, it) }
                }
            }

            item(key = "add-room") {
                TextButton(onClick = { dialog = RoomDialog.Add }) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text("Add room", modifier = Modifier.padding(start = 8.dp))
                }
            }

            if (state.hasRemotes) {
                item(key = "macros") {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Macros", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                        TextButton(onClick = { onEditMacro(0L) }) { Text("New macro") }
                    }
                }
                items(state.macros, key = { "macro-${it.id}" }) { macro ->
                    MacroCard(macro, onRun = { viewModel.run(macro) }, onEdit = { onEditMacro(macro.id) })
                }
            }
        }
    }

    when (val open = dialog) {
        null -> Unit
        RoomDialog.Add -> NameDialog("Add room", "", { dialog = null }) {
            viewModel.addRoom(it)
            dialog = null
        }
        is RoomDialog.Rename -> NameDialog("Rename room", open.room.name, { dialog = null }) {
            viewModel.renameRoom(open.room, it)
            dialog = null
        }
        is RoomDialog.Remove -> ConfirmDialog(
            title = "Delete ${open.room.name}?",
            text = "Its remotes are kept and move to Other remotes.",
            confirm = "Delete",
            onDismiss = { dialog = null }
        ) {
            viewModel.deleteRoom(open.room)
            dialog = null
        }
    }
}

@Composable
private fun DemoBanner(onOpenLog: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.primaryContainer)
            .clickable(onClick = onOpenLog)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Text("Demo Mode", style = MaterialTheme.typography.titleSmall)
            Text(
                "This device has no IR blaster. Signals go to the log instead. Tap to view it.",
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

@Composable
private fun EmptyState(onAddRemote: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 56.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Add your first remote", style = MaterialTheme.typography.titleLarge)
        Text(
            "Pick a device, point your phone at it and test the power button.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Button(onClick = onAddRemote) { Text("Add remote") }
    }
}

@Composable
private fun RoomHeader(room: HomeRoom?, onRename: (HomeRoom) -> Unit, onDelete: (HomeRoom) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            room?.name ?: "Other remotes",
            modifier = Modifier.weight(1f).padding(vertical = 12.dp),
            style = MaterialTheme.typography.titleMedium
        )
        if (room != null) {
            IconButton(onClick = { onRename(room) }) {
                Icon(Icons.Filled.Edit, contentDescription = "Rename ${room.name}", modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = { onDelete(room) }) {
                Icon(Icons.Filled.Delete, contentDescription = "Delete ${room.name}", modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun RemoteCard(remote: SavedRemote, onOpen: () -> Unit, onPress: (RemoteButton) -> Unit) {
    val isAcOn = remote.category == DeviceCategory.AC && remote.acState.power
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .clickable(onClick = onOpen)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center
            ) {
                Icon(remote.category.icon, contentDescription = null)
            }
            Column(modifier = Modifier.weight(1f).padding(horizontal = 14.dp)) {
                Text(
                    remote.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    if (isAcOn) "${remote.acState.temperature}°C, ${remote.acState.mode.label}" else remote.brandName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            RemoteKey(
                button = RemoteButton.POWER,
                onPress = { button, _ -> onPress(button) },
                modifier = Modifier.size(52.dp),
                color = if (isAcOn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh
            ) {
                Icon(
                    Icons.Filled.PowerSettingsNew,
                    contentDescription = null,
                    tint = if (isAcOn) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary
                )
            }
        }
        if (remote.pinned.isNotEmpty()) {
            WrapRow {
                for (button in remote.pinned) {
                    TextKey(button, { pressed, _ -> onPress(pressed) }, Modifier.padding(bottom = 4.dp).pinWidth())
                }
            }
        }
    }
}

private fun Modifier.pinWidth(): Modifier = this.size(width = 148.dp, height = 56.dp)

@Composable
private fun MacroCard(macro: Macro, onRun: () -> Unit, onEdit: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .clickable(onClick = onEdit)
            .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(macro.name, style = MaterialTheme.typography.titleMedium)
            Text(
                if (macro.steps.size == 1) "1 step" else "${macro.steps.size} steps",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        IconButton(onClick = onRun) {
            Icon(
                Icons.Filled.PlayArrow,
                contentDescription = "Run ${macro.name}",
                tint = MaterialTheme.colorScheme.primary
            )
        }
    }
}
