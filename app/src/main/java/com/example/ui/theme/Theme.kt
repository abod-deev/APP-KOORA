package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection

private val DarkColorScheme = darkColorScheme(
  primary = DarkBlue,
  onPrimary = DarkOnBlue,
  primaryContainer = DarkBlueSubtle,
  onPrimaryContainer = DarkBlue,
  secondary = DarkOrange,
  onSecondary = Color.White,
  secondaryContainer = DarkOrangeSubtle,
  onSecondaryContainer = DarkOrange,
  tertiary = DarkCrimson,
  onTertiary = Color.White,
  tertiaryContainer = DarkCrimsonSubtle,
  onTertiaryContainer = DarkCrimson,
  background = DarkCanvas,
  onBackground = DarkTextPrimary,
  surface = DarkSurface,
  onSurface = DarkTextPrimary,
  surfaceVariant = DarkSurfaceElevated,
  onSurfaceVariant = DarkTextSecondary,
  surfaceContainerLow = DarkSurface,
  surfaceContainer = DarkSurfaceElevated,
  surfaceContainerHigh = DarkSurfaceElevated,
  outline = DarkHairline,
  outlineVariant = DarkHairline,
)

private val LightColorScheme = lightColorScheme(
  primary = LightBlue,
  onPrimary = Color.White,
  primaryContainer = LightBlueSubtle,
  onPrimaryContainer = LightBlue,
  secondary = LightOrange,
  onSecondary = Color.White,
  secondaryContainer = LightOrangeSubtle,
  onSecondaryContainer = LightOrange,
  tertiary = LightCrimson,
  onTertiary = Color.White,
  tertiaryContainer = LightCrimsonSubtle,
  onTertiaryContainer = LightCrimson,
  background = LightCanvas,
  onBackground = LightTextPrimary,
  surface = LightSurface,
  onSurface = LightTextPrimary,
  surfaceVariant = LightSurfaceElevated,
  onSurfaceVariant = LightTextSecondary,
  surfaceContainerLow = LightSurface,
  surfaceContainer = LightSurfaceElevated,
  surfaceContainerHigh = LightSurfaceElevated,
  outline = LightHairline,
  outlineVariant = LightHairline,
)

private val DarkTokens = MalaebColors(
  canvas = DarkCanvas,
  surface = DarkSurface,
  surfaceElevated = DarkSurfaceElevated,
  divider = DarkHairline,
  textPrimary = DarkTextPrimary,
  textSecondary = DarkTextSecondary,
  textTertiary = DarkTextTertiary,
  brandAccent = DarkBlue,
  brandSubtle = DarkBlueSubtle,
  awayAccent = DarkOrange,
  awaySubtle = DarkOrangeSubtle,
  liveAccent = DarkCrimson,
  liveSubtle = DarkCrimsonSubtle,
  upcomingAccent = DarkAmber,
  upcomingSubtle = DarkAmberSubtle,
  goldAccent = DarkGold,
  goldSubtle = DarkGoldSubtle,
  winAccent = DarkGreen,
  winSubtle = DarkGreenSubtle,
  drawAccent = DarkYellow,
  drawSubtle = DarkYellowSubtle,
  tealAccent = DarkTeal,
  tealSubtle = DarkTealSubtle,
  violetAccent = DarkViolet,
  violetSubtle = DarkVioletSubtle,
  crestPlate = Color.White,
  isDark = true,
)

private val LightTokens = MalaebColors(
  canvas = LightCanvas,
  surface = LightSurface,
  surfaceElevated = LightSurfaceElevated,
  divider = LightHairline,
  textPrimary = LightTextPrimary,
  textSecondary = LightTextSecondary,
  textTertiary = LightTextTertiary,
  brandAccent = LightBlue,
  brandSubtle = LightBlueSubtle,
  awayAccent = LightOrange,
  awaySubtle = LightOrangeSubtle,
  liveAccent = LightCrimson,
  liveSubtle = LightCrimsonSubtle,
  upcomingAccent = LightAmber,
  upcomingSubtle = LightAmberSubtle,
  goldAccent = LightGold,
  goldSubtle = LightGoldSubtle,
  winAccent = LightGreen,
  winSubtle = LightGreenSubtle,
  drawAccent = LightYellow,
  drawSubtle = LightYellowSubtle,
  tealAccent = LightTeal,
  tealSubtle = LightTealSubtle,
  violetAccent = LightViolet,
  violetSubtle = LightVioletSubtle,
  crestPlate = Color.White,
  isDark = false,
)

val MalaebShapes = Shapes(
  small = RoundedCornerShape(MalaebRadius.sm),
  medium = RoundedCornerShape(MalaebRadius.md),
  large = RoundedCornerShape(MalaebRadius.lg),
)

@Composable
fun MalaebTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  content: @Composable () -> Unit,
) {
  val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
  val tokens = if (darkTheme) DarkTokens else LightTokens

  CompositionLocalProvider(
    LocalMalaebColors provides tokens,
    LocalLayoutDirection provides LayoutDirection.Rtl,
  ) {
    MaterialTheme(
      colorScheme = colorScheme,
      typography = MalaebTypography,
      shapes = MalaebShapes,
      content = content,
    )
  }
}
