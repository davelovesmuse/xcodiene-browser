package com.xcodiene.browser.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import com.xcodiene.browser.settings.AppThemeMode

private val XcodieneDarkColorScheme = darkColorScheme(
  primary = ElectricBlue,
  onPrimary = VoidBlack,
  primaryContainer = ElectricBlueContainer,
  onPrimaryContainer = ElectricBlue,
  secondary = VioletAccent,
  onSecondary = TextPrimary,
  secondaryContainer = VioletContainer,
  onSecondaryContainer = VioletAccent,
  tertiary = ElectricBlueMuted,
  onTertiary = VoidBlack,
  background = VoidBlack,
  onBackground = TextPrimary,
  surface = DeepNavy,
  onSurface = TextPrimary,
  surfaceVariant = SurfaceNavy,
  onSurfaceVariant = TextSecondary,
  surfaceContainerLowest = VoidBlack,
  surfaceContainerLow = DeepNavy,
  surfaceContainer = SurfaceNavy,
  surfaceContainerHigh = SurfaceElevated,
  surfaceContainerHighest = SurfaceHighlight,
  outline = BorderMuted,
  outlineVariant = BorderSubtle,
  error = StatusError,
  onError = TextPrimary,
  errorContainer = StatusErrorContainer,
  onErrorContainer = StatusError,
)

private val XcodieneLightColorScheme = lightColorScheme(
  primary = LightPrimary,
  onPrimary = LightSurface,
  primaryContainer = LightPrimaryContainer,
  onPrimaryContainer = LightPrimary,
  secondary = LightSecondary,
  onSecondary = LightSurface,
  secondaryContainer = LightSecondaryContainer,
  onSecondaryContainer = LightSecondary,
  tertiary = LightPrimary,
  onTertiary = LightSurface,
  background = LightBackground,
  onBackground = LightTextPrimary,
  surface = LightSurface,
  onSurface = LightTextPrimary,
  surfaceVariant = LightSurfaceLow,
  onSurfaceVariant = LightTextSecondary,
  surfaceContainerLowest = LightSurface,
  surfaceContainerLow = LightSurfaceLow,
  surfaceContainer = LightSurface,
  surfaceContainerHigh = LightSurfaceElevated,
  surfaceContainerHighest = LightBorderSubtle,
  outline = LightBorderMuted,
  outlineVariant = LightBorderSubtle,
  error = LightStatusError,
  onError = LightSurface,
  errorContainer = LightStatusErrorContainer,
  onErrorContainer = LightStatusError,
)

/**
 * XCODIENE Browser theme supporting Dark (default), Light, and Follow System modes.
 */
@Composable
fun XcodieneTheme(
  themeMode: AppThemeMode = AppThemeMode.DARK,
  content: @Composable () -> Unit,
) {
  val useDark = when (themeMode) {
    AppThemeMode.DARK -> true
    AppThemeMode.LIGHT -> false
    AppThemeMode.SYSTEM -> isSystemInDarkTheme()
  }

  MaterialTheme(
    colorScheme = if (useDark) XcodieneDarkColorScheme else XcodieneLightColorScheme,
    typography = XcodieneTypography,
    shapes = XcodieneShapes,
    content = content,
  )
}
