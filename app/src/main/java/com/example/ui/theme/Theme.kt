package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val MatrixDarkColorScheme = darkColorScheme(
    primary = NeonGreen,
    onPrimary = MatrixBlack,
    primaryContainer = DeepGreen,
    onPrimaryContainer = NeonGreen,
    secondary = DarkGreen,
    onSecondary = MatrixWhite,
    secondaryContainer = MatrixSurfaceElevated,
    onSecondaryContainer = MatrixTextSecondary,
    tertiary = MatrixCyan,
    onTertiary = MatrixBlack,
    background = MatrixBlack,
    onBackground = MatrixWhite,
    surface = MatrixSurface,
    onSurface = MatrixWhite,
    surfaceVariant = MatrixSurfaceElevated,
    onSurfaceVariant = MatrixTextSecondary,
    outline = DarkGreen,
    outlineVariant = DeepGreen,
    error = MatrixErrorRed,
    onError = MatrixBlack
)

private val MatrixLightColorScheme = lightColorScheme(
    primary = DarkGreen,
    onPrimary = MatrixWhite,
    primaryContainer = TerminalLightSurfaceVariant,
    onPrimaryContainer = TerminalLightText,
    secondary = NeonGreenDim,
    onSecondary = MatrixBlack,
    secondaryContainer = TerminalLightSurfaceVariant,
    onSecondaryContainer = TerminalLightSecondary,
    tertiary = MatrixCyan,
    onTertiary = MatrixBlack,
    background = TerminalLightBg,
    onBackground = TerminalLightText,
    surface = TerminalLightSurface,
    onSurface = TerminalLightText,
    surfaceVariant = TerminalLightSurfaceVariant,
    onSurfaceVariant = TerminalLightSecondary,
    outline = DarkGreen,
    outlineVariant = TerminalLightSurfaceVariant,
    error = MatrixErrorRed,
    onError = MatrixWhite
)

val MatrixShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun MatrixFileManagerTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) MatrixDarkColorScheme else MatrixLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = MatrixTypography,
        shapes = MatrixShapes,
        content = content
    )
}
