package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val NetReconColorScheme = darkColorScheme(
    primary = MatrixGreen,
    onPrimary = CyberVoid,
    primaryContainer = MatrixGreenContainer,
    onPrimaryContainer = MatrixGreenLight,
    secondary = CyberCyan,
    onSecondary = CyberVoid,
    secondaryContainer = CyberCyanContainer,
    onSecondaryContainer = CyberCyanLight,
    tertiary = AmberAlert,
    onTertiary = CyberVoid,
    tertiaryContainer = AmberAlertContainer,
    onTertiaryContainer = AmberAlert,
    error = CrimsonThreat,
    onError = CyberVoid,
    errorContainer = CrimsonContainer,
    onErrorContainer = CrimsonThreat,
    background = CyberVoid,
    onBackground = TerminalTextPrimary,
    surface = CyberSurface,
    onSurface = TerminalTextPrimary,
    surfaceVariant = CyberSurfaceElevated,
    onSurfaceVariant = TerminalTextSecondary,
    surfaceContainerLowest = CyberVoid,
    surfaceContainerLow = CyberSurface,
    surfaceContainer = CyberSurfaceElevated,
    surfaceContainerHigh = CyberSurfaceBright,
    outline = TerminalBorder,
    outlineVariant = TerminalBorderBright,
)

private val NetReconShapes = Shapes(
    extraSmall = RoundedCornerShape(3.dp),
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(8.dp),
    large = RoundedCornerShape(12.dp),
    extraLarge = RoundedCornerShape(16.dp),
)

@Composable
fun NetReconTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = NetReconColorScheme,
        typography = NetReconTypography,
        shapes = NetReconShapes,
        content = content,
    )
}
