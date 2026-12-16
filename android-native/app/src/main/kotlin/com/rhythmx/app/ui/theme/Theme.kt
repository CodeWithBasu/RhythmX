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
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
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
import com.rhythmx.app.model.AppAppearanceMode
import com.rhythmx.app.model.AppThemePalette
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
 * Zero-allocation cached adaptive full-screen backdrop:
 * - Default Crimson Dark renders the EXACT signature RhythmX crimson radial aesthetic.
 * - White/Light mode & luxury theme palettes (Blue, Emerald, Amethyst, Gold, Cyan, Rose, Nothing)
 *   paint cohesive ambient depth using `drawWithCache` so scrolling never allocates Brushes per frame.
 */
@Composable
fun RhythmBackdrop(
  modifier: Modifier = Modifier,
  palette: RhythmPalette = RhythmTheme,
  content: @Composable BoxScope.() -> Unit,
) {
  Box(
    modifier = modifier
      .fillMaxSize()
      .background(palette.backdropBase)
      .drawWithCache {
        val mainBrush = Brush.radialGradient(
          colors = listOf(palette.backdropRadialTop, palette.backdropRadialMid, palette.backdropRadialBottom),
          center = Offset(size.width * 0.22f, size.height * 0.16f),
          radius = maxOf(size.width, size.height) * 0.95f,
        )
        val topGlowBrush = Brush.radialGradient(
          colors = listOf(palette.backdropTopGlow, Color.Transparent),
          center = Offset(size.width * 0.5f, 0f),
          radius = size.width * 0.9f,
        )
        val bottomGlowBrush = Brush.radialGradient(
          colors = listOf(palette.backdropBottomGlow, Color.Transparent),
          center = Offset(size.width * 0.5f, size.height),
          radius = size.width * 0.85f,
        )
        onDrawBehind {
          drawRect(brush = mainBrush)
          drawRect(brush = topGlowBrush)
          drawRect(brush = bottomGlowBrush)
        }
      },
    content = content,
  )
}

@Composable
fun RhythmCrimsonBackdrop(
  modifier: Modifier = Modifier,
  content: @Composable BoxScope.() -> Unit,
) {
  RhythmBackdrop(modifier = modifier, palette = RhythmTheme, content = content)
}

/**
 * Optical Liquid Glass container powered by Haze `hazeEffect` backdrop blur + adaptive specular
 * rim highlights, gracefully adapting across Dark Crimson, Blue/Emerald/Gold, and Pure White Mode.
 */
@Composable
fun Modifier.rhythmGlassSurface(
  shape: Shape,
  tintColor: Color = Color.Unspecified,
  borderAlpha: Float = 0.36f,
): Modifier {
  val palette = RhythmTheme
  val hazeState = if (LocalGlassEnabled.current && palette.glassEnabled) LocalHazeState.current else null
  val effectiveTint = if (tintColor == Color.Unspecified) palette.glassTint else tintColor
  val rimBrush = remember(palette.glassRimTop, palette.glassRimMid, palette.glassRimBottom, borderAlpha, palette.isDark) {
    val scale = if (palette.isDark) 1f else 0.42f
    Brush.verticalGradient(
      colors = listOf(
        palette.glassRimTop.copy(alpha = (borderAlpha * scale).coerceIn(0.06f, 0.9f)),
        palette.glassRimMid,
        palette.glassRimBottom.copy(alpha = (borderAlpha * 0.65f * scale).coerceIn(0.05f, 0.9f)),
      ),
    )
  }
  val sheenBrush = remember(palette.glassSheenTop, palette.glassSheenBottom) {
    Brush.verticalGradient(
      colors = listOf(palette.glassSheenTop, Color.Transparent, palette.glassSheenBottom),
    )
  }
  val fallbackBrush = remember(palette.glassFallbackTop, palette.glassFallbackBottom) {
    Brush.verticalGradient(
      colors = listOf(palette.glassFallbackTop, palette.glassFallbackBottom),
    )
  }
  val rimBorder = Modifier.border(width = 1.dp, brush = rimBrush, shape = shape)
  if (hazeState == null) {
    return this
      .clip(shape)
      .background(fallbackBrush)
      .then(rimBorder)
  }

  val blurDp = palette.glassBlurDp.coerceIn(6f, 28f).dp
  val style = remember(palette.glassBackground, effectiveTint, blurDp) {
    HazeStyle(
      backgroundColor = palette.glassBackground,
      tints = listOf(HazeTint(color = effectiveTint)),
      blurRadius = blurDp,
    )
  }
  return this
    .clip(shape)
    .hazeEffect(
      state = hazeState,
      style = style,
    )
    .background(sheenBrush)
    .then(rimBorder)
}

@Composable
fun RhythmXTheme(
  dynamicColors: DynamicThemeColors,
  isDark: Boolean = true,
  appearanceMode: AppAppearanceMode = AppAppearanceMode.SYSTEM,
  themePalette: AppThemePalette = AppThemePalette.CRIMSON,
  glassEnabled: Boolean = true,
  glassBlurDp: Float = 20f,
  glassOpacity: Float = 0.86f,
  content: @Composable () -> Unit,
) {
  val rhythmPalette = remember(isDark, appearanceMode, themePalette, glassEnabled, glassBlurDp, glassOpacity) {
    resolveRhythmPalette(
      isDark = isDark,
      appearanceMode = appearanceMode,
      themePalette = themePalette,
      glassEnabled = glassEnabled,
      glassBlurDp = glassBlurDp,
      glassOpacity = glassOpacity,
    )
  }

  val scheme = remember(rhythmPalette) {
    if (rhythmPalette.isDark) {
      darkColorScheme(
        primary = rhythmPalette.accent,
        onPrimary = rhythmPalette.onAccent,
        secondary = rhythmPalette.accentStrong,
        onSecondary = rhythmPalette.onAccent,
        background = rhythmPalette.backdropRadialBottom,
        onBackground = rhythmPalette.textPrimary,
        surface = rhythmPalette.surface,
        onSurface = rhythmPalette.textPrimary,
        surfaceVariant = rhythmPalette.surfaceElevated,
        onSurfaceVariant = rhythmPalette.textSecondary,
        outline = rhythmPalette.rowBorder,
      )
    } else {
      lightColorScheme(
        primary = rhythmPalette.accent,
        onPrimary = rhythmPalette.onAccent,
        secondary = rhythmPalette.accentStrong,
        onSecondary = rhythmPalette.onAccent,
        background = rhythmPalette.backdropBase,
        onBackground = rhythmPalette.textPrimary,
        surface = rhythmPalette.surface,
        onSurface = rhythmPalette.textPrimary,
        surfaceVariant = rhythmPalette.surfaceElevated,
        onSurfaceVariant = rhythmPalette.textSecondary,
        outline = rhythmPalette.rowBorder,
      )
    }
  }

  CompositionLocalProvider(
    LocalRhythmPalette provides rhythmPalette,
    LocalGlassEnabled provides glassEnabled,
    LocalGlassBlurDp provides glassBlurDp,
  ) {
    MaterialTheme(
      colorScheme = scheme,
      shapes = ExpressiveShapes,
      typography = RhythmTypography,
      content = content,
    )
  }
}
