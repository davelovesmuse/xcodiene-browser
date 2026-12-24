package com.xcodiene.browser.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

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

/**
 * XCODIENE Browser enforces its signature obsidian/deep-navy dark palette.
 */
@Composable
fun XcodieneTheme(
  content: @Composable () -> Unit,
) {
  MaterialTheme(
    colorScheme = XcodieneDarkColorScheme,
    typography = XcodieneTypography,
    shapes = XcodieneShapes,
    content = content,
  )
}
