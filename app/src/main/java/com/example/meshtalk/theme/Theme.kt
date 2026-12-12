package com.example.meshtalk.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val MeshDarkColorScheme = darkColorScheme(
    primary = MeshPurple,
    onPrimary = MeshOnBackground,
    primaryContainer = MeshPurpleContainer,
    onPrimaryContainer = MeshPurpleLight,
    secondary = MeshCyan,
    onSecondary = MeshCyanDark,
    secondaryContainer = MeshCyanContainer,
    tertiary = MeshGreen,
    onTertiary = MeshGreenDark,
    background = MeshBackground,
    onBackground = MeshOnBackground,
    surface = MeshSurface,
    onSurface = MeshOnSurface,
    surfaceVariant = MeshSurfaceVariant,
    onSurfaceVariant = MeshOnSurfaceDim,
    outline = MeshSurfaceElevated,
    error = MeshError,
    onError = MeshOnBackground,
)

@Composable
fun MeshTalkTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = MeshDarkColorScheme,
        typography = Typography,
        content = content
    )
}
