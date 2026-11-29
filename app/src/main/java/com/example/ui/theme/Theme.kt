package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val MidnightDarkColorScheme =
  darkColorScheme(
    primary = PromoPurpleGlow,
    onPrimary = Color.White,
    secondary = WarmOrange,
    onSecondary = Color.White,
    tertiary = CyanFrameStart,
    onTertiary = Color.Black,
    background = MidnightTop,
    onBackground = Color.White,
    surface = MidnightBottom,
    onSurface = Color.White,
    surfaceVariant = Color(0xFF1A2038),
    onSurfaceVariant = Color(0xFFCBD5E1),
    outline = GlassBorder,
  )

@Composable
fun TaarufTheme(content: @Composable () -> Unit) {
  MaterialTheme(
    colorScheme = MidnightDarkColorScheme,
    typography = Typography,
    content = content,
  )
}
