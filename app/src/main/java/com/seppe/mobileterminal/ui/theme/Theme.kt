package com.seppe.mobileterminal.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object TerminalColors {
    val Background = Color(0xFF0D1117)
    val Surface = Color(0xFF161B22)
    val SurfaceElevated = Color(0xFF21262D)
    val Border = Color(0xFF30363D)
    val TextPrimary = Color(0xFFE6EDF3)
    val TextSecondary = Color(0xFF8B949E)
    val Accent = Color(0xFF58A6FF)
    val AccentContainer = Color(0xFF1F3A5F)
    val Success = Color(0xFF3FB950)
    val Warning = Color(0xFFD29922)
    val Error = Color(0xFFF85149)
}

private val DarkColorScheme = darkColorScheme(
    primary = TerminalColors.Accent,
    onPrimary = Color(0xFF0D1117),
    primaryContainer = TerminalColors.AccentContainer,
    onPrimaryContainer = TerminalColors.TextPrimary,
    background = TerminalColors.Background,
    onBackground = TerminalColors.TextPrimary,
    surface = TerminalColors.Surface,
    onSurface = TerminalColors.TextPrimary,
    surfaceVariant = TerminalColors.SurfaceElevated,
    onSurfaceVariant = TerminalColors.TextSecondary,
    outline = TerminalColors.Border,
    error = TerminalColors.Error,
    onError = Color(0xFF0D1117)
)

@Composable
fun MobileTerminalTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkColorScheme,
        content = content
    )
}
