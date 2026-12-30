package com.universalir.remote.ui.components

import android.view.HapticFeedbackConstants
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.universalir.remote.domain.model.RemoteButton
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Called with the button and whether this is an automatic repeat from holding it down. */
typealias OnPress = (button: RemoteButton, isRepeat: Boolean) -> Unit

private const val SCROLL_GUARD_MS = 50L
private const val REPEAT_START_MS = 400L
private const val REPEAT_EVERY_MS = 120L

/**
 * The base for every remote key: shrinks and lights up while pressed, gives a light haptic tap,
 * and repeats while held if the button allows it.
 */
@Composable
fun RemoteKey(
    button: RemoteButton,
    onPress: OnPress,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = CircleShape,
    color: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    pressedColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
    content: @Composable () -> Unit
) {
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val currentOnPress by rememberUpdatedState(onPress)
    var isPressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (isPressed) 0.93f else 1f, label = "keyScale")
    val background by animateColorAsState(if (isPressed) pressedColor else color, label = "keyColor")

    fun fire(isRepeat: Boolean) {
        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        currentOnPress(button, isRepeat)
    }

    val gestures = if (!enabled) Modifier else Modifier.pointerInput(button) {
        detectTapGestures(
            onPress = {
                isPressed = true
                var hasFired = false
                val hold = scope.launch {
                    // Wait briefly so that starting a scroll on top of a key does not press it.
                    delay(SCROLL_GUARD_MS)
                    hasFired = true
                    fire(isRepeat = false)
                    if (button.repeats) {
                        delay(REPEAT_START_MS)
                        while (true) {
                            fire(isRepeat = true)
                            delay(REPEAT_EVERY_MS)
                        }
                    }
                }
                // The key can be disabled mid-press (an AC reaching its limit), which cancels this
                // block, so the repeat must be stopped in "finally".
                try {
                    val wasReleased = tryAwaitRelease()
                    if (wasReleased && !hasFired) fire(isRepeat = false)
                } finally {
                    hold.cancel()
                    isPressed = false
                }
            }
        )
    }

    Box(
        modifier = modifier
            .semantics(mergeDescendants = true) {
                role = Role.Button
                contentDescription = button.label
                if (enabled) {
                    onClick {
                        fire(isRepeat = false)
                        true
                    }
                } else {
                    disabled()
                }
            }
            .alpha(if (enabled) 1f else 0.3f)
            .scale(scale)
            .clip(shape)
            .background(background)
            .then(gestures),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

/** A round key with an icon. */
@Composable
fun IconKey(
    button: RemoteButton,
    icon: ImageVector,
    onPress: OnPress,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    color: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    tint: Color = MaterialTheme.colorScheme.onSurface
) {
    RemoteKey(button, onPress, modifier.size(64.dp), enabled, color = color) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(26.dp))
    }
}

/** A pill-shaped key with a text label. */
@Composable
fun TextKey(
    button: RemoteButton,
    onPress: OnPress,
    modifier: Modifier = Modifier,
    label: String = button.label,
    enabled: Boolean = true
) {
    RemoteKey(button, onPress, modifier.height(56.dp), enabled, shape = RoundedCornerShape(20.dp)) {
        Text(label, style = MaterialTheme.typography.titleMedium, maxLines = 1)
    }
}

/** Two keys stacked in one pill, such as volume up and down. */
@Composable
fun Rocker(
    label: String,
    up: RemoteButton,
    down: RemoteButton,
    upIcon: ImageVector,
    downIcon: ImageVector,
    available: Set<RemoteButton>,
    onPress: OnPress,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(36.dp)
    Column(
        modifier = modifier
            .width(76.dp)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        RemoteKey(up, onPress, Modifier.fillMaxWidth().height(68.dp), up in available, shape) {
            Icon(upIcon, contentDescription = null)
        }
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        RemoteKey(down, onPress, Modifier.fillMaxWidth().height(68.dp), down in available, shape) {
            Icon(downIcon, contentDescription = null)
        }
    }
}

/** Four arrows around an OK key. */
@Composable
fun DPad(available: Set<RemoteButton>, onPress: OnPress, modifier: Modifier = Modifier) {
    val ring = MaterialTheme.colorScheme.surfaceContainer
    Box(
        modifier = modifier
            .size(248.dp)
            .clip(CircleShape)
            .background(ring)
    ) {
        @Composable
        fun arrow(button: RemoteButton, icon: ImageVector, alignment: Alignment) {
            RemoteKey(
                button, onPress, Modifier.align(alignment).size(80.dp), button in available, color = ring
            ) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(32.dp))
            }
        }
        arrow(RemoteButton.UP, Icons.Filled.KeyboardArrowUp, Alignment.TopCenter)
        arrow(RemoteButton.DOWN, Icons.Filled.KeyboardArrowDown, Alignment.BottomCenter)
        arrow(RemoteButton.LEFT, Icons.AutoMirrored.Filled.KeyboardArrowLeft, Alignment.CenterStart)
        arrow(RemoteButton.RIGHT, Icons.AutoMirrored.Filled.KeyboardArrowRight, Alignment.CenterEnd)
        RemoteKey(
            RemoteButton.OK, onPress, Modifier.align(Alignment.Center).size(88.dp), RemoteButton.OK in available
        ) {
            Text("OK", style = MaterialTheme.typography.titleLarge)
        }
    }
}

/** Digits laid out like a phone keypad. */
@Composable
fun NumberPad(available: Set<RemoteButton>, onPress: OnPress, modifier: Modifier = Modifier) {
    val rows = listOf(
        listOf(RemoteButton.NUM_1, RemoteButton.NUM_2, RemoteButton.NUM_3),
        listOf(RemoteButton.NUM_4, RemoteButton.NUM_5, RemoteButton.NUM_6),
        listOf(RemoteButton.NUM_7, RemoteButton.NUM_8, RemoteButton.NUM_9),
        listOf(RemoteButton.NUM_0)
    )
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        for (row in rows) KeyRow {
            for (digit in row) TextKey(digit, onPress, Modifier.width(92.dp), enabled = digit in available)
        }
    }
}
