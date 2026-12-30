package com.universalir.remote.ui.remote

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Input
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.universalir.remote.domain.model.AcState
import com.universalir.remote.domain.model.DeviceCategory
import com.universalir.remote.domain.model.RemoteButton
import com.universalir.remote.ui.AppViewModelFactory
import com.universalir.remote.ui.components.BackTopBar
import com.universalir.remote.ui.components.DPad
import com.universalir.remote.ui.components.IconKey
import com.universalir.remote.ui.components.KeyRow
import com.universalir.remote.ui.components.MessageEffect
import com.universalir.remote.ui.components.NumberPad
import com.universalir.remote.ui.components.OnPress
import com.universalir.remote.ui.components.RemoteKey
import com.universalir.remote.ui.components.Rocker
import com.universalir.remote.ui.components.TextKey

@Composable
fun RemoteScreen(
    onBack: () -> Unit,
    onCustomize: (Long) -> Unit,
    viewModel: RemoteViewModel = viewModel(factory = AppViewModelFactory)
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val remote = state.remote

    MessageEffect(message, snackbar, viewModel::messageShown)

    Scaffold(
        topBar = {
            BackTopBar(remote?.name.orEmpty(), onBack) {
                if (remote != null) {
                    IconButton(onClick = { onCustomize(remote.id) }) {
                        Icon(Icons.Filled.Edit, contentDescription = "Customize remote")
                    }
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbar) }
    ) { padding ->
        // A left arrow must stay on the left, even when the phone's language reads right to left.
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(22.dp)
            ) {
                when (remote?.category) {
                    null -> if (!state.isLoading) Text("This remote no longer exists.")
                    DeviceCategory.AC -> AcRemote(remote.acState, state.temperatureRange, viewModel::press)
                    DeviceCategory.FAN -> FanRemote(state.available, viewModel::press)
                    DeviceCategory.TV, DeviceCategory.SET_TOP_BOX, DeviceCategory.PROJECTOR ->
                        MediaRemote(state.available, viewModel::press)
                }
            }
        }
    }
}

@Composable
private fun PowerKey(onPress: OnPress, modifier: Modifier = Modifier, isOn: Boolean = false) {
    IconKey(
        button = RemoteButton.POWER,
        icon = Icons.Filled.PowerSettingsNew,
        onPress = onPress,
        modifier = modifier,
        color = if (isOn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
        tint = if (isOn) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary
    )
}

/** TVs, set-top boxes and projectors. Keys without a code are dimmed so the layout never shifts. */
@Composable
private fun MediaRemote(available: Set<RemoteButton>, onPress: OnPress) {
    var showNumbers by rememberSaveable { mutableStateOf(false) }

    KeyRow {
        PowerKey(onPress)
        IconKey(RemoteButton.INPUT, Icons.AutoMirrored.Filled.Input, onPress, enabled = RemoteButton.INPUT in available)
        IconKey(RemoteButton.MUTE, Icons.AutoMirrored.Filled.VolumeOff, onPress, enabled = RemoteButton.MUTE in available)
    }

    DPad(available, onPress)

    KeyRow {
        IconKey(RemoteButton.BACK, Icons.AutoMirrored.Filled.ArrowBack, onPress, enabled = RemoteButton.BACK in available)
        IconKey(RemoteButton.HOME, Icons.Filled.Home, onPress, enabled = RemoteButton.HOME in available)
        IconKey(RemoteButton.MENU, Icons.Filled.Menu, onPress, enabled = RemoteButton.MENU in available)
    }

    val hasChannels = RemoteButton.CH_UP in available
    KeyRow {
        Rocker(
            "VOL", RemoteButton.VOL_UP, RemoteButton.VOL_DOWN,
            Icons.Filled.Add, Icons.Filled.Remove, available, onPress
        )
        if (hasChannels) {
            Rocker(
                "CH", RemoteButton.CH_UP, RemoteButton.CH_DOWN,
                Icons.Filled.KeyboardArrowUp, Icons.Filled.KeyboardArrowDown, available, onPress
            )
        }
    }

    if (RemoteButton.NUM_1 in available) {
        TextButton(onClick = { showNumbers = !showNumbers }) {
            Text(if (showNumbers) "Hide number pad" else "Show number pad")
        }
        if (showNumbers) NumberPad(available, onPress)
    }

    KeyGrid(available - MEDIA_LAYOUT_KEYS, onPress)
}

private val MEDIA_LAYOUT_KEYS: Set<RemoteButton> = setOf(
    RemoteButton.POWER, RemoteButton.INPUT, RemoteButton.MUTE, RemoteButton.UP, RemoteButton.DOWN,
    RemoteButton.LEFT, RemoteButton.RIGHT, RemoteButton.OK, RemoteButton.BACK, RemoteButton.HOME,
    RemoteButton.MENU, RemoteButton.VOL_UP, RemoteButton.VOL_DOWN, RemoteButton.CH_UP, RemoteButton.CH_DOWN,
    RemoteButton.NUM_0, RemoteButton.NUM_1, RemoteButton.NUM_2, RemoteButton.NUM_3, RemoteButton.NUM_4,
    RemoteButton.NUM_5, RemoteButton.NUM_6, RemoteButton.NUM_7, RemoteButton.NUM_8, RemoteButton.NUM_9
)

/** Whatever else this remote can do, two keys to a row. */
@Composable
private fun KeyGrid(buttons: Set<RemoteButton>, onPress: OnPress) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        for (row in buttons.sorted().chunked(2)) KeyRow {
            for (button in row) TextKey(button, onPress, Modifier.width(150.dp))
        }
    }
}

@Composable
private fun FanRemote(available: Set<RemoteButton>, onPress: OnPress) {
    PowerKey(onPress, Modifier.padding(vertical = 12.dp))

    val speeds = listOf(
        RemoteButton.SPEED_1, RemoteButton.SPEED_2, RemoteButton.SPEED_3,
        RemoteButton.SPEED_4, RemoteButton.SPEED_5
    ).filter { it in available }

    if (speeds.isNotEmpty()) {
        Text("Speed", color = MaterialTheme.colorScheme.onSurfaceVariant)
        for (row in speeds.chunked(3)) KeyRow {
            for (speed in row) {
                TextKey(speed, onPress, Modifier.width(92.dp), label = speed.label.substringAfterLast(' '))
            }
        }
    }
    KeyGrid(available - speeds.toSet() - RemoteButton.POWER, onPress)
}

@Composable
private fun AcRemote(state: AcState, range: IntRange, onPress: OnPress) {
    val isOn = state.power
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(32.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            if (isOn) "${state.mode.label}, fan ${state.fan.label.lowercase()}" else "Off",
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            "${state.temperature}°",
            fontSize = 88.sp,
            lineHeight = 96.sp,
            fontWeight = FontWeight.Light,
            color = if (isOn) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline
        )
        KeyRow(Modifier.padding(top = 16.dp)) {
            IconKey(
                RemoteButton.TEMP_DOWN, Icons.Filled.Remove, onPress, Modifier.size(76.dp),
                enabled = isOn && state.temperature > range.first
            )
            IconKey(
                RemoteButton.TEMP_UP, Icons.Filled.Add, onPress, Modifier.size(76.dp),
                enabled = isOn && state.temperature < range.last
            )
        }
    }

    PowerKey(onPress, isOn = isOn)

    KeyRow(Modifier.fillMaxWidth()) {
        val tile = Modifier.width(100.dp)
        AcTile(RemoteButton.AC_MODE, "Mode", state.mode.label, isOn, onPress, tile)
        AcTile(RemoteButton.AC_FAN, "Fan", state.fan.label, isOn, onPress, tile)
        AcTile(RemoteButton.SWING, "Swing", if (state.swing) "On" else "Off", isOn, onPress, tile)
    }

    Text(
        "ACs do not report back, so this shows the last setting sent from this phone.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun AcTile(
    button: RemoteButton,
    title: String,
    value: String,
    enabled: Boolean,
    onPress: OnPress,
    modifier: Modifier = Modifier
) {
    RemoteKey(button, onPress, modifier.height(88.dp), enabled, RoundedCornerShape(24.dp)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                title,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(value, style = MaterialTheme.typography.titleMedium)
        }
    }
}
