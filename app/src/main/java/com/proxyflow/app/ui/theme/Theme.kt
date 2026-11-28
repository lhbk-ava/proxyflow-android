package com.proxyflow.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Primary = Color(0xFF2563EB)
val PrimaryLight = Color(0xFF60A5FA)
val Secondary = Color(0xFF0891B2)
val Background = Color(0xFFF4F6FA)
val Surface = Color(0xFFFFFFFF)
val SurfaceVariant = Color(0xFFE8ECF4)
val TextPrimary = Color(0xFF1A1D26)
val TextSecondary = Color(0xFF767E91)
val Success = Color(0xFF16A34A)
val Danger = Color(0xFFEF4444)
val Warning = Color(0xFFF59E0B)

private val DarkColors = darkColorScheme(
    primary = Primary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF2B2550),
    onPrimaryContainer = PrimaryLight,
    secondary = Secondary,
    onSecondary = Color(0xFF00141A),
    secondaryContainer = Color(0xFF12333D),
    onSecondaryContainer = Color(0xFF8AE9FF),
    background = Background,
    onBackground = TextPrimary,
    surface = Surface,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceVariant,
    onSurfaceVariant = TextSecondary,
    error = Danger,
    onError = Color.White,
    outline = Color(0xFF3A4058),
)

private val LightColors = lightColorScheme(
    primary = Primary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCE7FF),
    onPrimaryContainer = Color(0xFF1E3FA8),
    secondary = Secondary,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD3EEF2),
    onSecondaryContainer = Color(0xFF075C6B),
    background = Background,
    onBackground = TextPrimary,
    surface = Surface,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceVariant,
    onSurfaceVariant = TextSecondary,
    outline = Color(0xFFD7DCE7),
    error = Danger,
    onError = Color.White,
)

@Composable
fun ProxyFlowTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = Typography(),
        content = content,
    )
}
