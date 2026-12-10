package com.rhythmx.app.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rhythmx.app.R
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect

val LocalHazeState = compositionLocalOf<HazeState?> { null }

val PixerFontFamily = FontFamily(Font(R.font.pixer_regular))

// Exact RhythmX web palette tokens matching components/music-visualizer.tsx & app/globals.css
val RhythmCrimsonBase = Color(0xFF290008)
val RhythmCrimsonRadialTop = Color(0xFF9E0B23)
val RhythmCrimsonRadialMid = Color(0xFF420210)
val RhythmCrimsonDark = Color(0xFF0A0002)
val RhythmBackground = Color(0xFF0A0002)
val RhythmSurface = Color(0xFF180207)
val RhythmSurfaceElevated = Color(0xFF22050B)
val RhythmSurfaceGlass = Color(0xCC160208)
val RhythmBorderSubtle = Color(0x22FFFFFF)

val RhythmRed = Color(0xFFDC2626)
val RhythmRose = Color(0xFFF43F5E)
val RhythmCoralTitle = Color(0xFFFF6B85)
val RhythmHeart = Color(0xFFFF4D6D)
val RhythmDarkInk = Color(0xFF120408)

private val ExpressiveShapes = Shapes(
  extraSmall = RoundedCornerShape(10.dp),
  small = RoundedCornerShape(14.dp),
  medium = RoundedCornerShape(24.dp),
  large = RoundedCornerShape(28.dp),
  extraLarge = RoundedCornerShape(36.dp),
)

private val RhythmTypography = Typography(
  displaySmall = TextStyle(
    fontWeight = FontWeight.Black,
    fontSize = 30.sp,
    lineHeight = 34.sp,
    letterSpacing = (-0.6).sp,
  ),
  headlineMedium = TextStyle(
    fontWeight = FontWeight.Bold,
    fontSize = 24.sp,
    lineHeight = 30.sp,
    letterSpacing = (-0.4).sp,
  ),
  titleLarge = TextStyle(
    fontWeight = FontWeight.Bold,
    fontSize = 19.sp,
    lineHeight = 25.sp,
    letterSpacing = (-0.2).sp,
  ),
  titleMedium = TextStyle(
    fontWeight = FontWeight.SemiBold,
    fontSize = 15.sp,
    lineHeight = 20.sp,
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

/**
 * Shared atmospheric deep-crimson background matching `music-visualizer.tsx` line 3298:
 * `#9e0b23` upper radiance -> `#420210` mid velvet -> `#0a0002` obsidian base + top/bottom glow halos.
 */
@Composable
fun RhythmCrimsonBackdrop(
  modifier: Modifier = Modifier,
  content: @Composable BoxScope.() -> Unit,
) {
  Box(
    modifier = modifier
      .fillMaxSize()
      .background(RhythmCrimsonBase),
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      drawRect(
        brush = Brush.radialGradient(
          colors = listOf(RhythmCrimsonRadialTop, RhythmCrimsonRadialMid, RhythmCrimsonDark),
          center = Offset(size.width * 0.22f, size.height * 0.16f),
          radius = maxOf(size.width, size.height) * 0.95f,
        ),
      )
      drawRect(
        brush = Brush.radialGradient(
          colors = listOf(RhythmRed.copy(alpha = 0.24f), Color.Transparent),
          center = Offset(size.width * 0.5f, 0f),
          radius = size.width * 0.9f,
        ),
      )
      drawRect(
        brush = Brush.radialGradient(
          colors = listOf(RhythmRed.copy(alpha = 0.22f), Color.Transparent),
          center = Offset(size.width * 0.5f, size.height),
          radius = size.width * 0.85f,
        ),
      )
    }
    content()
  }
}

private val DefaultGlassSheenBrush = Brush.verticalGradient(
  colors = listOf(Color.White.copy(alpha = 0.14f), Color.Transparent, Color.White.copy(alpha = 0.05f)),
)

private val FallbackGlassBgBrush = Brush.verticalGradient(
  colors = listOf(Color.White.copy(alpha = 0.16f), Color(0x99160208)),
)

/**
 * Optical Liquid Glass container powered by Haze `hazeEffect` backdrop blur + specular top/bottom
 * rim highlights, gracefully falling back to translucent frosted glass when no HazeState exists.
 */
@Composable
fun Modifier.rhythmGlassSurface(
  shape: Shape,
  tintColor: Color = Color(0x58160208),
  borderAlpha: Float = 0.36f,
): Modifier {
  val hazeState = LocalHazeState.current
  val rimBrush = remember(borderAlpha) {
    Brush.verticalGradient(
      colors = listOf(
        Color.White.copy(alpha = borderAlpha),
        Color.White.copy(alpha = 0.08f),
        Color.White.copy(alpha = borderAlpha * 0.65f),
      ),
    )
  }
  val rimBorder = Modifier.border(width = 1.dp, brush = rimBrush, shape = shape)
  if (hazeState == null) {
    return this
      .clip(shape)
      .background(FallbackGlassBgBrush)
      .then(rimBorder)
  }

  val style = remember(tintColor) {
    HazeStyle(
      backgroundColor = Color(0xFF160208),
      tints = listOf(HazeTint(color = tintColor)),
      blurRadius = 20.dp,
    )
  }
  return this
    .clip(shape)
    .hazeEffect(
      state = hazeState,
      style = style,
    )
    .background(DefaultGlassSheenBrush)
    .then(rimBorder)
}

@Composable
fun RhythmXTheme(
  dynamicColors: DynamicThemeColors,
  content: @Composable () -> Unit,
) {
  // Keep MaterialTheme's static colorScheme stable across track changes so `staticCompositionLocalOf`
  // never triggers a full-app root recomposition storm; components consume `themeColors` directly.
  val scheme = remember {
    darkColorScheme(
      primary = RhythmRose,
      onPrimary = Color.White,
      secondary = RhythmRose,
      onSecondary = RhythmDarkInk,
      background = RhythmCrimsonDark,
      onBackground = Color(0xFFFDF2F4),
      surface = RhythmSurface,
      onSurface = Color(0xFFFDF2F4),
      surfaceVariant = RhythmSurfaceElevated,
      onSurfaceVariant = Color(0xB8FFFFFF),
      outline = RhythmBorderSubtle,
    )
  }

  MaterialTheme(
    colorScheme = scheme,
    shapes = ExpressiveShapes,
    typography = RhythmTypography,
    content = content,
  )
}
