package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val DarkColorScheme =
  darkColorScheme(
    primary = VibrantPrimaryContainer,
    secondary = VibrantSecondaryContainer,
    tertiary = VibrantPrimary,
    background = Color(0xFF131318),
    surface = Color(0xFF131318),
    onPrimary = VibrantPrimary,
    onSecondary = VibrantPrimary,
    onTertiary = VibrantOnPrimary,
    onBackground = Color(0xFFE4E1E9),
    onSurface = Color(0xFFE4E1E9),
    onSurfaceVariant = Color(0xFFC7C5D0),
    surfaceContainerLow = Color(0xFF1C1B22),
    surfaceContainerHigh = Color(0xFF28272F),
    surfaceContainerLowest = Color(0xFF0C0B0F)
  )

private val LightColorScheme =
  lightColorScheme(
    primary = VibrantPrimary,
    primaryContainer = VibrantPrimaryContainer,
    secondary = VibrantSecondary,
    secondaryContainer = VibrantSecondaryContainer,
    tertiary = VibrantPrimary,
    background = VibrantBackground,
    surface = VibrantSurface,
    onPrimary = VibrantOnPrimary,
    onPrimaryContainer = VibrantOnPrimaryContainer,
    onSecondary = VibrantOnPrimary,
    onSecondaryContainer = VibrantOnPrimaryContainer,
    onTertiary = VibrantOnPrimary,
    onBackground = VibrantOnBackground,
    onSurface = VibrantOnSurface,
    onSurfaceVariant = VibrantOnSurfaceVariant,
    surfaceContainerLow = VibrantSurfaceContainerLow,
    surfaceContainerHigh = VibrantSurfaceContainerHigh,
    surfaceContainerLowest = VibrantSurfaceContainerLowest
  )

@Composable
fun MyApplicationTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  // Dynamic color is available on Android 12+ (set to false by default for custom theme branding)
  dynamicColor: Boolean = false,
  content: @Composable () -> Unit,
) {
  val colorScheme =
    when {
      dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
        val context = LocalContext.current
        if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
      }

      darkTheme -> DarkColorScheme
      else -> LightColorScheme
    }

  MaterialTheme(colorScheme = colorScheme, typography = Typography, content = content)
}
