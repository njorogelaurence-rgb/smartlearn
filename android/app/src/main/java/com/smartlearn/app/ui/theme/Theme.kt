package com.smartlearn.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Navy = Color(0xFF123B70)
val Accent = Color(0xFF00BCD4)

private val Light = lightColorScheme(
    primary = Navy, onPrimary = Color.White,
    secondary = Color(0xFF1976D2), tertiary = Accent,
    background = Color(0xFFF5F7FA), onBackground = Color(0xFF172B4D),
    surface = Color.White, onSurface = Color(0xFF172B4D)
)
private val Dark = darkColorScheme(
    primary = Color(0xFF9CC3FF), onPrimary = Color(0xFF00305F),
    tertiary = Accent,
    background = Color(0xFF0E1726), onBackground = Color(0xFFE6ECF5),
    surface = Color(0xFF162236), onSurface = Color(0xFFE6ECF5)
)

@Composable
fun SmartLearnTheme(content: @Composable () -> Unit) =
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) Dark else Light, content = content)
