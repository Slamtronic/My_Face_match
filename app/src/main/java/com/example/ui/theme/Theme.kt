package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

private val DarkColorScheme =
  darkColorScheme(
    primary = PrimaryIceBlue,
    onPrimary = OnPrimaryNavy,
    primaryContainer = HighlightBlue,
    onPrimaryContainer = PrimaryIceBlue,
    secondary = CardMedium,
    onSecondary = TextLight,
    background = BgDark,
    surface = CardDark,
    onBackground = TextLight,
    onSurface = TextLight,
    surfaceVariant = CardMedium,
    onSurfaceVariant = TextMuted
  )

private val LightColorScheme =
  lightColorScheme(
    primary = PrimaryIceBlue,
    onPrimary = OnPrimaryNavy,
    primaryContainer = HighlightBlue,
    onPrimaryContainer = PrimaryIceBlue,
    background = BgDark,
    surface = CardDark,
    onBackground = TextLight,
    onSurface = TextLight,
  )

@Composable
fun MyApplicationTheme(
  darkTheme: Boolean = true,
  // Force false to preserve the precise handcrafted Elegant Dark design palette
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
