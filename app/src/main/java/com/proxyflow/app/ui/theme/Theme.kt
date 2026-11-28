package com.proxyflow.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Primary = Color(0xFF7C6CF6)
val PrimaryLight = Color(0xFFA99BFF)
val Secondary = Color(0xFF00D2FF)
val Background = Color(0xFF0A0D17)
val Surface = Color(0xFF141827)
val SurfaceVariant = Color(0xFF1D2334)
val TextPrimary = Color(0xFFE8EAF2)
val TextSecondary = Color(0xFF9AA1B8)
val Success = Color(0xFF00E0A4)
val Danger = Color(0xFFFF5A6E)
val Warning = Color(0xFFFFB74D)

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
    primaryContainer = Color(0xFFE5E0FF),
    secondary = Color(0xFF007A99),
    background = Color(0xFFF6F7FB),
    onBackground = Color(0xFF161A2B),
    surface = Color.White,
    onSurface = Color(0xFF161A2B),
    surfaceVariant = Color(0xFFEDEFF6),
    onSurfaceVariant = Color(0xFF5C637A),
    error = Danger,
)

@Composable
fun ProxyFlowTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = Typography(),
        content = content,
    )
}
