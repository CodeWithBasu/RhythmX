package com.rhythmx.app.ui.components

import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.Shader
import android.os.Build
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rhythmx.app.ui.theme.LocalHazeState
import com.rhythmx.app.ui.theme.RhythmTheme
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect

/**
 * Multiplier applied on top of standard pill blur radii for full-screen player backdrops,
 * matching deep Apple Music / Echo Music frosted glass depth.
 */
const val PLAYER_BLUR_MULTIPLIER: Float = 4f

@Immutable
data class GlassEffectConfig(
  val enabled: Boolean = true,
  val blurDp: Float = 20f,
  val surfaceOpacity: Float = 0.4f,
  val vibrancy: Float = 1.5f,
  val surfaceTintColor: Color = Color.Unspecified,
)

val LocalGlassEffectConfig = staticCompositionLocalOf { GlassEffectConfig() }

/** Returns true when hardware RenderEffect Liquid Glass blur is supported (Android 12 / API 31+). */
fun isGlassSupported(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

/**
 * Dynamically scales offscreen backdrop sampling down toward 33% for larger blur radii so
 * Liquid Glass stays smooth at 120Hz while blur hides upscaling artifacts.
 */
fun glassResolutionScale(blurRadiusDp: Float): Float {
  val safe = blurRadiusDp.coerceAtLeast(0f)
  return (1f - (safe / 48f)).coerceIn(0.33f, 1f)
}

/**
 * Echo Music inspired Liquid Glass modifier.
 * - Uses API 31+ Haze/RenderEffect blur + color saturation vibrancy (default 1.5x).
 * - Adds lens refraction rim highlight and soft drop shadow when [applyEdgeEffects] is true
 *   (only valid for [CornerBasedShape] pills/cards; disabled on full-screen surfaces to avoid edge bands).
 * - Automatically falls back to crisp translucent tints on API < 31 or when disabled (e.g., Nothing OS theme).
 */
fun Modifier.liquidGlass(
  config: GlassEffectConfig? = null,
  shape: Shape = RoundedCornerShape(24.dp),
  applyEdgeEffects: Boolean = true,
  isPlayerBackground: Boolean = false,
): Modifier = composed {
  val palette = RhythmTheme
  val cfg = config ?: LocalGlassEffectConfig.current
  val effectiveTint = if (cfg.surfaceTintColor != Color.Unspecified) {
    cfg.surfaceTintColor
  } else {
    if (palette.isDark) Color(0xFF121212) else Color(0xFFFAFAFA)
  }
  val safeOpacity = cfg.surfaceOpacity.coerceIn(0.08f, 0.92f)
  val glassActive = cfg.enabled && !palette.isNothing && !palette.isAmoled
  val effectiveBlurDp = (cfg.blurDp * if (isPlayerBackground) PLAYER_BLUR_MULTIPLIER else 1f)
    .coerceIn(4f, 96f)
  val hazeState = LocalHazeState.current

  val useEdgeEffects = applyEdgeEffects && shape is CornerBasedShape

  val shadowMod = if (useEdgeEffects && glassActive) {
    Modifier.shadow(
      elevation = if (palette.isDark) 10.dp else 6.dp,
      shape = shape,
      ambientColor = Color.Black.copy(alpha = if (palette.isDark) 0.45f else 0.14f),
      spotColor = Color.Black.copy(alpha = if (palette.isDark) 0.45f else 0.14f),
      clip = false,
    )
  } else {
    Modifier
  }

  val clipMod = Modifier.clip(shape)

  val hazeMod = if (glassActive && isGlassSupported() && hazeState != null && !isPlayerBackground) {
    Modifier.hazeEffect(
      state = hazeState,
      style = HazeStyle(
        backgroundColor = effectiveTint,
        tint = HazeTint(effectiveTint.copy(alpha = safeOpacity)),
        blurRadius = effectiveBlurDp.dp,
        noiseFactor = 0.03f,
      ),
    )
  } else {
    Modifier
  }

  val renderEffectMod = if (glassActive && isGlassSupported() && isPlayerBackground) {
    Modifier.graphicsLayer {
      val blurPx = (effectiveBlurDp.dp.toPx()).coerceAtLeast(1f)
      val blur = AndroidRenderEffect.createBlurEffect(blurPx, blurPx, Shader.TileMode.CLAMP)
      val cm = ColorMatrix().apply { setSaturation(cfg.vibrancy.coerceIn(0.5f, 2.5f)) }
      val sat = AndroidRenderEffect.createColorFilterEffect(ColorMatrixColorFilter(cm))
      renderEffect = AndroidRenderEffect.createChainEffect(sat, blur).asComposeRenderEffect()
    }
  } else {
    Modifier
  }

  val tintAndRimMod = Modifier.drawWithContent {
    val overlayAlpha = when {
      !glassActive -> if (palette.isDark) 0.94f else 0.96f
      isGlassSupported() && (hazeState != null || isPlayerBackground) -> safeOpacity * 0.55f
      else -> (safeOpacity + 0.28f).coerceAtMost(0.92f)
    }
    drawRect(color = effectiveTint.copy(alpha = overlayAlpha))
    if (glassActive && cfg.vibrancy > 1.01f && !isPlayerBackground) {
      val glowAlpha = ((cfg.vibrancy - 1f) * 0.08f).coerceIn(0f, 0.12f)
      drawRect(
        brush = Brush.verticalGradient(
          colors = listOf(
            Color.White.copy(alpha = if (palette.isDark) glowAlpha else glowAlpha * 1.4f),
            Color.Transparent,
            Color.Black.copy(alpha = if (palette.isDark) 0.08f else 0.02f),
          ),
        ),
      )
    }
    drawContent()
    if (useEdgeEffects && glassActive) {
      val cornerPx = if (shape == RoundedCornerShape(50)) {
        size.minDimension / 2f
      } else {
        24.dp.toPx().coerceAtMost(size.minDimension / 2f)
      }
      val rimStroke = 1.dp.toPx()
      drawRoundRect(
        brush = Brush.verticalGradient(
          colors = listOf(
            Color.White.copy(alpha = if (palette.isDark) 0.34f else 0.72f),
            Color.White.copy(alpha = if (palette.isDark) 0.08f else 0.28f),
            Color.White.copy(alpha = if (palette.isDark) 0.16f else 0.42f),
          ),
        ),
        topLeft = Offset(rimStroke / 2f, rimStroke / 2f),
        size = Size(size.width - rimStroke, size.height - rimStroke),
        cornerRadius = CornerRadius(cornerPx, cornerPx),
        style = Stroke(width = rimStroke),
      )
    }
  }

  this
    .then(shadowMod)
    .then(clipMod)
    .then(hazeMod)
    .then(renderEffectMod)
    .then(tintAndRimMod)
}

/** Convenience helper exposing flat elevation for controls placed above Liquid Glass. */
val FlatGlassElevation: Dp = 0.dp
