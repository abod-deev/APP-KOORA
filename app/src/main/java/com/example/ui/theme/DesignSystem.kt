package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

object MalaebSpacing {
  val xs = 4.dp
  val sm = 8.dp
  val md = 12.dp
  val lg = 16.dp
  val xl = 24.dp
  val xxl = 32.dp
}

object MalaebRadius {
  val xs = 6.dp
  val sm = 10.dp
  val md = 14.dp
  val lg = 18.dp
  val pill = 999.dp
}

@Immutable
data class MalaebColors(
  val canvas: Color,
  val surface: Color,
  val surfaceElevated: Color,
  val divider: Color,
  val textPrimary: Color,
  val textSecondary: Color,
  val textTertiary: Color,
  val brandAccent: Color,
  val brandSubtle: Color,
  val awayAccent: Color,
  val awaySubtle: Color,
  val liveAccent: Color,
  val liveSubtle: Color,
  val upcomingAccent: Color,
  val upcomingSubtle: Color,
  val goldAccent: Color,
  val goldSubtle: Color,
  val winAccent: Color,
  val winSubtle: Color,
  val drawAccent: Color,
  val drawSubtle: Color,
  val tealAccent: Color,
  val tealSubtle: Color,
  val violetAccent: Color,
  val violetSubtle: Color,
  val crestPlate: Color,
  val isDark: Boolean,
)

val LocalMalaebColors = staticCompositionLocalOf {
  MalaebColors(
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
}
