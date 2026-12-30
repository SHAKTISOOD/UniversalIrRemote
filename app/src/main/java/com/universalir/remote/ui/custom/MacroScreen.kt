package com.universalir.remote.ui.custom

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.universalir.remote.domain.model.Macro
import com.universalir.remote.domain.model.RemoteButton
import com.universalir.remote.domain.model.SavedRemote
import com.universalir.remote.ui.AppViewModelFactory
import com.universalir.remote.ui.components.BackTopBar
import com.universalir.remote.ui.components.WrapRow

@Composable
fun MacroScreen(onBack: () -> Unit, viewModel: MacroViewModel = viewModel(factory = AppViewModelFactory)) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val remotes by viewModel.remotes.collectAsStateWithLifecycle()
    var isAdding by remember { mutableStateOf(false) }

    LaunchedEffect(state.isDone) { if (state.isDone) onBack() }

    Scaffold(topBar = { BackTopBar(if (viewModel.isNew) "New macro" else "Edit macro", onBack) }) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedTextField(
                value = state.name,
                onValueChange = viewModel::setName,
                label = { Text("Macro name, such as Watch TV") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Text(
                "Steps run in order. Keep the phone pointed at your devices until the last one is sent.",
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            state.steps.forEachIndexed { index, step ->
                val remoteName = remotes.firstOrNull { it.id == step.remoteId }?.name.orEmpty()
                StepRow("${index + 1}. $remoteName: ${step.button.label}") { viewModel.removeStep(index) }
            }
            if (state.canAddStep) {
                OutlinedButton(onClick = { isAdding = true }, modifier = Modifier.fillMaxWidth()) { Text("Add step") }
            } else {
                Text("A macro can have up to ${Macro.MAX_STEPS} steps.")
            }
            Button(onClick = viewModel::save, enabled = state.canSave, modifier = Modifier.fillMaxWidth()) {
                Text("Save macro")
            }
            if (!viewModel.isNew) {
                TextButton(onClick = viewModel::delete, modifier = Modifier.fillMaxWidth()) {
                    Text("Delete macro", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }

    if (isAdding) {
        AddStepDialog(remotes, viewModel::buttons, { isAdding = false }) { remote, button ->
            viewModel.addStep(remote.id, button)
            isAdding = false
        }
    }
}

@Composable
private fun StepRow(label: String, onRemove: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, modifier = Modifier.weight(1f))
        IconButton(onClick = onRemove) { Icon(Icons.Filled.Close, contentDescription = "Remove step") }
    }
}

@Composable
private fun AddStepDialog(
    remotes: List<SavedRemote>,
    buttonsFor: (SavedRemote) -> List<RemoteButton>,
    onDismiss: () -> Unit,
    onAdd: (SavedRemote, RemoteButton) -> Unit
) {
    var chosen by remember { mutableStateOf<SavedRemote?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(chosen?.name ?: "Which remote?") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                WrapRow {
                    val remote = chosen
                    if (remote == null) {
                        for (option in remotes) {
                            FilterChip(selected = false, onClick = { chosen = option }, label = { Text(option.name) })
                        }
                    } else {
                        for (button in buttonsFor(remote)) {
                            FilterChip(selected = false, onClick = { onAdd(remote, button) }, label = { Text(button.label) })
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (chosen != null) TextButton(onClick = { chosen = null }) { Text("Back") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
