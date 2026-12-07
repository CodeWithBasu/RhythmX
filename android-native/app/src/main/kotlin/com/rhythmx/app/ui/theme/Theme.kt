package com.rhythmx.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val RhythmBackground = Color(0xFF0A0A0D)
val RhythmSurface = Color(0xFF141419)
val RhythmSurfaceElevated = Color(0xFF1D1D24)
val RhythmSurfaceGlass = Color(0xE618181E)
val RhythmBorderSubtle = Color(0x1EFFFFFF)

private val ExpressiveShapes = Shapes(
  extraSmall = RoundedCornerShape(10.dp),
  small = RoundedCornerShape(14.dp),
  medium = RoundedCornerShape(22.dp),
  large = RoundedCornerShape(28.dp),
  extraLarge = RoundedCornerShape(34.dp),
)

private val RhythmTypography = Typography(
  displaySmall = TextStyle(
    fontWeight = FontWeight.Black,
    fontSize = 32.sp,
    lineHeight = 36.sp,
    letterSpacing = (-0.8).sp,
  ),
  headlineMedium = TextStyle(
    fontWeight = FontWeight.Bold,
    fontSize = 24.sp,
    lineHeight = 30.sp,
    letterSpacing = (-0.4).sp,
  ),
  titleLarge = TextStyle(
    fontWeight = FontWeight.Bold,
    fontSize = 20.sp,
    lineHeight = 26.sp,
    letterSpacing = (-0.2).sp,
  ),
  titleMedium = TextStyle(
    fontWeight = FontWeight.SemiBold,
    fontSize = 16.sp,
    lineHeight = 22.sp,
  ),
  bodyMedium = TextStyle(
    fontWeight = FontWeight.Normal,
    fontSize = 14.sp,
    lineHeight = 20.sp,
  ),
  labelSmall = TextStyle(
    fontWeight = FontWeight.Bold,
    fontSize = 11.sp,
    letterSpacing = 0.6.sp,
  ),
)

@Composable
fun RhythmXTheme(
  dynamicColors: DynamicThemeColors,
  content: @Composable () -> Unit,
) {
  val scheme = darkColorScheme(
    primary = dynamicColors.accent,
    onPrimary = dynamicColors.onAccent,
    secondary = dynamicColors.accentMuted,
    onSecondary = Color(0xFF0A0A0D),
    background = RhythmBackground,
    onBackground = Color(0xFFF5F5F7),
    surface = RhythmSurface,
    onSurface = Color(0xFFF5F5F7),
    surfaceVariant = RhythmSurfaceElevated,
    onSurfaceVariant = Color(0xFFA1A1AA),
    outline = RhythmBorderSubtle,
  )

  MaterialTheme(
    colorScheme = scheme,
    shapes = ExpressiveShapes,
    typography = RhythmTypography,
    content = content,
  )
}
