package com.mindwave.pro.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Navy = Color(0xFF0B1020)
val Background = Color(0xFF101426)
val SurfaceColor = Color(0xFF1C2540)
val SurfaceHigh = Color(0xFF263259)
val Blue = Color(0xFF6E8BFF)
val Purple = Color(0xFF9D7BFF)
val Cyan = Color(0xFF5CE1E6)
val TextMain = Color(0xFFE8ECFF)
val TextDim = Color(0xFFA9B3D6)
val Good = Color(0xFF4CD97B)
val Warn = Color(0xFFFFC44D)
val Bad = Color(0xFFFF6B6B)

private val scheme = darkColorScheme(
    primary = Blue,
    onPrimary = Color.White,
    secondary = Purple,
    onSecondary = Color.White,
    tertiary = Cyan,
    background = Background,
    onBackground = TextMain,
    surface = SurfaceColor,
    onSurface = TextMain,
    surfaceVariant = SurfaceHigh,
    onSurfaceVariant = TextDim,
    error = Bad
)

@Composable
fun MindWaveTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = scheme, content = content)
}
