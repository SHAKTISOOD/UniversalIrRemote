package com.universalir.remote.ui.custom

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.universalir.remote.ui.AppViewModelFactory
import com.universalir.remote.ui.components.BackTopBar
import com.universalir.remote.ui.components.ConfirmDialog
import com.universalir.remote.ui.components.RoomChips
import com.universalir.remote.ui.components.WrapRow

@Composable
fun CustomizeScreen(
    onBack: () -> Unit,
    onDeleted: () -> Unit,
    viewModel: CustomizeViewModel = viewModel(factory = AppViewModelFactory)
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val rooms by viewModel.rooms.collectAsStateWithLifecycle()
    var confirmDelete by remember { mutableStateOf(false) }

    LaunchedEffect(state.isDone, state.isDeleted) {
        if (state.isDeleted) onDeleted() else if (state.isDone) onBack()
    }

    Scaffold(topBar = { BackTopBar("Customize remote", onBack) }) { padding ->
        if (state.remote == null) return@Scaffold
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            OutlinedTextField(
                value = state.name,
                onValueChange = viewModel::setName,
                label = { Text("Remote name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Text("Room", style = MaterialTheme.typography.titleMedium)
            RoomChips(rooms, state.roomId, viewModel::setRoom)

            Text("Pinned buttons", style = MaterialTheme.typography.titleMedium)
            Text(
                "Pick up to ${CustomizeViewModel.MAX_PINS}. They appear on the home screen in the order you pick them.",
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            WrapRow {
                for (button in state.buttons) {
                    val position = state.pinned.indexOf(button)
                    FilterChip(
                        selected = position >= 0,
                        enabled = position >= 0 || state.pinned.size < CustomizeViewModel.MAX_PINS,
                        onClick = { viewModel.togglePin(button) },
                        label = { Text(if (position >= 0) "${position + 1}. ${button.label}" else button.label) }
                    )
                }
            }
            Button(onClick = viewModel::save, modifier = Modifier.fillMaxWidth()) { Text("Save") }
            TextButton(onClick = { confirmDelete = true }, modifier = Modifier.fillMaxWidth()) {
                Text("Delete remote", color = MaterialTheme.colorScheme.error)
            }
        }
    }

    if (confirmDelete) {
        ConfirmDialog(
            title = "Delete ${state.remote?.name.orEmpty()}?",
            text = "This also removes it from any macros.",
            confirm = "Delete",
            onDismiss = { confirmDelete = false }
        ) {
            confirmDelete = false
            viewModel.delete()
        }
    }
}
