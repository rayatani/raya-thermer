package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColorScheme = darkColorScheme(
  primary = OrangePrimary,
  onPrimary = Color.Black,
  primaryContainer = OrangePrimary.copy(alpha = 0.2f),
  onPrimaryContainer = OrangePrimary,
  secondary = OrangeSecondary,
  onSecondary = Color.Black,
  background = DarkBackground,
  onBackground = TextPrimary,
  surface = DarkSurface,
  onSurface = TextPrimary,
  surfaceVariant = DarkSurfaceVariant,
  onSurfaceVariant = TextSecondary,
  outline = CardOutline,
  error = StatusDisconnected
)

@Composable
fun RayaThermerTheme(
  content: @Composable () -> Unit
) {
  MaterialTheme(
    colorScheme = DarkColorScheme,
    typography = Typography,
    content = content
  )
}

