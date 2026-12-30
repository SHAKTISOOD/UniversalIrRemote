package com.universalir.remote.ui.pairing

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.universalir.remote.domain.model.DeviceCategory
import com.universalir.remote.domain.model.HomeRoom
import com.universalir.remote.domain.model.RemoteButton
import com.universalir.remote.ui.AppViewModelFactory
import com.universalir.remote.ui.components.BackTopBar
import com.universalir.remote.ui.components.RemoteKey
import com.universalir.remote.ui.components.RoomChips
import com.universalir.remote.ui.components.icon

@Composable
fun PairingScreen(
    onClose: () -> Unit,
    onSaved: (Long) -> Unit,
    viewModel: PairingViewModel = viewModel(factory = AppViewModelFactory)
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val rooms by viewModel.rooms.collectAsStateWithLifecycle()

    LaunchedEffect(state.savedRemoteId) { state.savedRemoteId?.let(onSaved) }

    BackHandler(enabled = state.step != PairingStep.CATEGORY) { viewModel.back() }

    val title = when (state.step) {
        PairingStep.CATEGORY -> "What are you adding?"
        PairingStep.BRAND -> "Choose the brand"
        PairingStep.TEST -> "Test the remote"
        PairingStep.NO_MATCH -> "No match found"
        PairingStep.SAVE -> "Save the remote"
    }

    Scaffold(topBar = { BackTopBar(title, onBack = { if (!viewModel.back()) onClose() }) }) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (state.step) {
                PairingStep.CATEGORY -> for (category in DeviceCategory.entries) {
                    ChoiceRow(category.label, category.icon) { viewModel.chooseCategory(category) }
                }
                PairingStep.BRAND -> for (brand in state.brands) {
                    ChoiceRow(brand.name, null) { viewModel.chooseBrand(brand) }
                }
                PairingStep.TEST -> TestStep(state, viewModel::sendTest, viewModel::itWorked, viewModel::tryNextCode)
                PairingStep.NO_MATCH -> NoMatchStep(state) { state.brand?.let(viewModel::chooseBrand) }
                PairingStep.SAVE -> SaveStep(state, rooms, viewModel::save)
            }
        }
    }
}

@Composable
private fun ChoiceRow(label: String, icon: ImageVector?, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .clickable(onClick = onClick)
            .padding(20.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) Icon(icon, contentDescription = null, modifier = Modifier.padding(end = 16.dp))
        Text(label, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun TestStep(state: PairingState, onTest: () -> Unit, onYes: () -> Unit, onNext: () -> Unit) {
    val codeSet = state.codeSet ?: return
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Text(
            "Point the top edge of your phone at the ${state.category?.label.orEmpty().lowercaseFirst()} " +
                "and tap the power button.",
            textAlign = TextAlign.Center
        )
        RemoteKey(
            button = RemoteButton.POWER,
            onPress = { _, _ -> onTest() },
            modifier = Modifier.padding(vertical = 16.dp).size(132.dp),
            color = MaterialTheme.colorScheme.primary,
            pressedColor = MaterialTheme.colorScheme.primaryContainer
        ) {
            Icon(
                Icons.Filled.PowerSettingsNew,
                contentDescription = null,
                modifier = Modifier.size(52.dp),
                tint = MaterialTheme.colorScheme.onPrimary
            )
        }
        Text(
            "Code ${state.codeIndex + 1} of ${state.codeCount}: ${codeSet.name}",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        state.error?.let { Text(it, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center) }
        Text("Did it respond?", style = MaterialTheme.typography.titleMedium)
        Button(onClick = onYes, enabled = state.hasTested, modifier = Modifier.fillMaxWidth()) {
            Text("Yes, save")
        }
        OutlinedButton(onClick = onNext, enabled = state.hasTested, modifier = Modifier.fillMaxWidth()) {
            Text("Try next code")
        }
    }
}

/** "TV" stays as it is; "Air conditioner" becomes "air conditioner" mid-sentence. */
private fun String.lowercaseFirst(): String =
    if (length > 1 && this[1].isLowerCase()) replaceFirstChar { it.lowercaseChar() } else this

@Composable
private fun NoMatchStep(state: PairingState, onRetry: () -> Unit) {
    Text("None of the ${state.brand?.name.orEmpty()} codes worked. Before you give up, check that:")
    Text("• the phone is within 3 metres and its top edge faces the device")
    Text("• the device has power and nothing blocks its sensor")
    Text("• its own remote uses infrared. Bluetooth and radio remotes cannot be copied.")
    Button(onClick = onRetry, modifier = Modifier.fillMaxWidth()) { Text("Start again") }
}

@Composable
private fun SaveStep(state: PairingState, rooms: List<HomeRoom>, onSave: (String, Long?, String) -> Unit) {
    var name by remember { mutableStateOf(state.suggestedName) }
    var roomId by remember { mutableStateOf<Long?>(null) }
    var newRoom by remember { mutableStateOf("") }

    OutlinedTextField(
        value = name,
        onValueChange = { name = it },
        label = { Text("Remote name") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
    Text("Room", style = MaterialTheme.typography.titleMedium)
    RoomChips(rooms, roomId) { roomId = it }
    OutlinedTextField(
        value = newRoom,
        onValueChange = { newRoom = it },
        label = { Text("Or add a new room") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
    Button(
        onClick = { onSave(name, roomId, newRoom) },
        enabled = !state.isSaving,
        modifier = Modifier.fillMaxWidth()
    ) { Text("Save remote") }
}
