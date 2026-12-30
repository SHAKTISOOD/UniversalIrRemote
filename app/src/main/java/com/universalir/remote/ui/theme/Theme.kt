package com.universalir.remote.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Colors = darkColorScheme(
    primary = Color(0xFFFF7A3D),
    onPrimary = Color(0xFF2B0E00),
    primaryContainer = Color(0xFF4A2412),
    onPrimaryContainer = Color(0xFFFFDBCB),
    secondary = Color(0xFF7FB7FF),
    onSecondary = Color(0xFF00213F),
    secondaryContainer = Color(0xFF2A3440),
    onSecondaryContainer = Color(0xFFD6E6FA),
    background = Color(0xFF0E1013),
    onBackground = Color(0xFFF2F4F7),
    surface = Color(0xFF0E1013),
    onSurface = Color(0xFFF2F4F7),
    surfaceVariant = Color(0xFF23272E),
    onSurfaceVariant = Color(0xFFA9B0BB),
    surfaceContainer = Color(0xFF181B20),
    surfaceContainerHigh = Color(0xFF23272E),
    surfaceContainerHighest = Color(0xFF2F343D),
    outline = Color(0xFF4B525D),
    outlineVariant = Color(0xFF2F343D),
    error = Color(0xFFFF6B6B),
    onError = Color(0xFF3B0000)
)

/** The app is dark-first: a remote is mostly used in front of a TV, often with the lights off. */
@Composable
fun IrRemoteTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Colors, content = content)
}
