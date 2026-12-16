package com.rhythmx.app.ui.theme

import android.content.Context
import android.graphics.drawable.BitmapDrawable
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.translate
import androidx.palette.graphics.Palette
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.rhythmx.app.model.AppThemePalette
import com.rhythmx.app.model.DynamicPaletteMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

data class Rgb(val r: Int, val g: Int, val b: Int) {
  fun toColor(alpha: Float = 1f): Color = Color(r / 255f, g / 255f, b / 255f, alpha)
}

data class Hsl(val h: Float, val s: Float, val l: Float)

data class DynamicThemeColors(
  val accent: Color,
  val accentMuted: Color,
  val surfaceTint: Color,
  val heroTop: Color,
  val heroMid: Color,
  val heroBottom: Color,
  val shadowColor: Color,
  val onAccent: Color,
  val orbColors: List<Color> = listOf(heroTop, heroMid, heroBottom),
)

private val extractedPaletteCache: MutableMap<String, List<Rgb>> =
  java.util.Collections.synchronizedMap(
    object : java.util.LinkedHashMap<String, List<Rgb>>(128, 0.75f, true) {
      override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, List<Rgb>>?): Boolean = size > 150
    },
  )

/**
 * Deterministically derives a rich crimson-rose palette seed matching `lib/artwork-cache.ts`.
 */
fun deriveSeededRgb(seed: String): Rgb {
  if (seed.isBlank()) return Rgb(225, 29, 72)
  var hash = 0L
  for (ch in seed) {
    hash = ((hash shl 5) - hash) + ch.code
    hash = hash and 0xFFFFFFFFL
  }
  val absHash = hash.toInt() and 0x7FFFFFFF
  val hueRanges = arrayOf(338 to 20, 355 to 18)
  val range = hueRanges[absHash % hueRanges.size]
  val hue = ((range.first + (absHash % range.second)) % 360).toFloat()
  val sat = (74 + (absHash % 20)).toFloat()
  val light = (52 + ((absHash ushr 4) % 14)).toFloat()
  return hslToRgb(hue, sat, light)
}

fun rgbToHsl(rgb: Rgb): Hsl {
  val rf = rgb.r / 255f
  val gf = rgb.g / 255f
  val bf = rgb.b / 255f
  val max = maxOf(rf, gf, bf)
  val min = minOf(rf, gf, bf)
  val l = (max + min) / 2f
  var h = 0f
  var s = 0f
  if (max != min) {
    val d = max - min
    s = if (l > 0.5f) d / (2f - max - min) else d / (max + min)
    h = when (max) {
      rf -> ((gf - bf) / d + (if (gf < bf) 6f else 0f)) / 6f
      gf -> ((bf - rf) / d + 2f) / 6f
      else -> ((rf - gf) / d + 4f) / 6f
    }
  }
  return Hsl((h * 360f) % 360f, s * 100f, l * 100f)
}

fun hslToRgb(h: Float, s: Float, l: Float): Rgb {
  val hue = ((h % 360f) + 360f) % 360f
  val sf = (s / 100f).coerceIn(0f, 1f)
  val lf = (l / 100f).coerceIn(0f, 1f)
  if (sf == 0f) {
    val v = (lf * 255f).roundToInt().coerceIn(0, 255)
    return Rgb(v, v, v)
  }
  val q = if (lf < 0.5f) lf * (1f + sf) else lf + sf - lf * sf
  val p = 2f * lf - q
  val hk = hue / 360f
  fun channel(tRaw: Float): Int {
    var t = tRaw
    if (t < 0f) t += 1f
    if (t > 1f) t -= 1f
    val c = when {
      t < 1f / 6f -> p + (q - p) * 6f * t
      t < 0.5f -> q
      t < 2f / 3f -> p + (q - p) * (2f / 3f - t) * 6f
      else -> p
    }
    return (c * 255f).roundToInt().coerceIn(0, 255)
  }
  return Rgb(channel(hk + 1f / 3f), channel(hk), channel(hk - 1f / 3f))
}

/**
 * Returns the signature RGB seed for any selected [AppThemePalette] so fallback themes,
 * Expanded Player, and Music Flow inherit chosen palettes (Sapphire Blue, Emerald, Gold, etc.).
 */
fun themePaletteSeedRgb(palette: AppThemePalette): Rgb = when (palette) {
  AppThemePalette.CRIMSON -> Rgb(225, 29, 72)
  AppThemePalette.SAPPHIRE -> Rgb(37, 99, 235)
  AppThemePalette.EMERALD -> Rgb(16, 185, 129)
  AppThemePalette.AMETHYST -> Rgb(139, 92, 246)
  AppThemePalette.AMBER_GOLD -> Rgb(245, 158, 11)
  AppThemePalette.OBSIDIAN_CYAN -> Rgb(6, 182, 212)
  AppThemePalette.ROSE_QUARTZ -> Rgb(236, 72, 153)
  AppThemePalette.NOTHING_MONO -> Rgb(215, 25, 33)
}

/**
 * Generates exact 1:1 album-reactive background & 6-orb glow palettes matching `lib/artwork-cache.ts`
 * and Echo-Music's PlayerColorExtractor + GLOW_ANIMATED engine, adapting gracefully for light mode.
 */
fun generateDynamicThemeColors(
  baseRgb: Rgb,
  mode: DynamicPaletteMode,
  palette: List<Rgb> = listOf(baseRgb),
  isDark: Boolean = true,
): DynamicThemeColors {
  val hsl = rgbToHsl(baseRgb)
  val h = hsl.h
  val s = hsl.s
  val swatches = buildExpandedSwatches(baseRgb, palette)

  val pRgb: Rgb
  val secRgb: Rgb
  val triRgb: Rgb

  when (mode) {
    DynamicPaletteMode.MONOCHROME -> {
      val lum = (hsl.l * 1.45f).coerceIn(76f, 115f).roundToInt()
      pRgb = Rgb(lum, (lum + 2).coerceAtMost(255), (lum + 6).coerceAtMost(255))
      secRgb = Rgb((lum * 0.56f).roundToInt(), (lum * 0.58f).roundToInt(), (lum * 0.62f).roundToInt())
      triRgb = Rgb((lum * 0.24f).roundToInt(), (lum * 0.26f).roundToInt(), (lum * 0.30f).roundToInt())
      val monoOrbs = listOf(
        pRgb.toColor(0.50f),
        secRgb.toColor(0.45f),
        Rgb(165, 165, 175).toColor(0.32f),
        triRgb.toColor(0.65f),
        Rgb(110, 110, 120).toColor(0.35f),
        Color(0xFF141418).copy(alpha = 0.75f),
      )
      return DynamicThemeColors(
        accent = Color(0xFFF4F4F5),
        accentMuted = secRgb.toColor(),
        surfaceTint = pRgb.toColor(0.35f),
        heroTop = pRgb.toColor(),
        heroMid = secRgb.toColor(),
        heroBottom = triRgb.toColor(),
        shadowColor = Color(0xFFB4B4BC),
        onAccent = Color(0xFF120408),
        orbColors = monoOrbs,
      )
    }

    DynamicPaletteMode.VIBRANT -> {
      val boldS = (s * 1.35f).coerceIn(74f, 96f)
      pRgb = hslToRgb(h, boldS, 38f)
      secRgb = hslToRgb(h, boldS.coerceAtMost(92f), 22f)
      triRgb = hslToRgb(h, (boldS * 0.9f).coerceAtMost(84f), 10f)
    }

    DynamicPaletteMode.EXPRESSIVE -> {
      val boldS = (s * 1.28f).coerceIn(70f, 94f)
      pRgb = hslToRgb(h, boldS, 36f)
      secRgb = hslToRgb((h + 18f) % 360f, (boldS * 0.96f).coerceAtMost(88f), 21f)
      triRgb = hslToRgb((h - 14f + 360f) % 360f, (boldS * 0.88f).coerceAtMost(82f), 9.5f)
    }

    DynamicPaletteMode.AURORA -> {
      val boldS = (s * 1.28f).coerceIn(70f, 94f)
      pRgb = hslToRgb(h, boldS, 38f)
      secRgb = hslToRgb((h + 70f) % 360f, 82f, 26f)
      triRgb = hslToRgb((h - 60f + 360f) % 360f, 80f, 12f)
    }

    DynamicPaletteMode.TONAL -> {
      val boldS = (s * 1.15f).coerceIn(60f, 82f)
      pRgb = hslToRgb(h, boldS, 32f)
      secRgb = hslToRgb(h, (boldS * 0.95f).coerceAtMost(76f), 19f)
      triRgb = hslToRgb(h, (boldS * 0.85f).coerceAtMost(68f), 9f)
    }

    DynamicPaletteMode.GLOW -> {
      val secondaryHsl = rgbToHsl(swatches[1])
      val tertiaryHsl = rgbToHsl(swatches[2])
      val boldS = (s * 1.32f).coerceIn(72f, 96f)
      pRgb = hslToRgb(h, boldS, 34f)
      secRgb = hslToRgb(secondaryHsl.h, (secondaryHsl.s * 1.2f).coerceIn(62f, 92f), 20f)
      triRgb = hslToRgb(tertiaryHsl.h, (tertiaryHsl.s * 1.1f).coerceIn(54f, 86f), 9.5f)
    }
  }

  val glowRgb = hslToRgb(h, (s * 1.25f).coerceIn(68f, 94f), if (isDark) 54f else 44f)
  val computedOrbs = when (mode) {
    DynamicPaletteMode.GLOW -> swatches.mapIndexed { idx, sw ->
      val swHsl = rgbToHsl(sw)
      val orbS = (swHsl.s * 1.25f).coerceIn(60f, 96f)
      val orbL = when (idx % 3) {
        0 -> if (isDark) 44f else 74f
        1 -> if (isDark) 34f else 82f
        else -> if (isDark) 26f else 88f
      }
      hslToRgb(swHsl.h, orbS, orbL).toColor(if (isDark) 0.58f else 0.36f)
    }

    DynamicPaletteMode.AURORA -> listOf(
      pRgb.toColor(if (isDark) 0.55f else 0.32f),
      secRgb.toColor(if (isDark) 0.52f else 0.28f),
      hslToRgb((h + 125f) % 360f, 82f, if (isDark) 34f else 72f).toColor(if (isDark) 0.45f else 0.28f),
      triRgb.toColor(if (isDark) 0.55f else 0.30f),
      hslToRgb((h - 45f + 360f) % 360f, 78f, if (isDark) 38f else 76f).toColor(if (isDark) 0.42f else 0.26f),
      swatches[1].toColor(if (isDark) 0.36f else 0.22f),
    )

    else -> listOf(
      pRgb.toColor(if (isDark) 0.55f else 0.32f),
      secRgb.toColor(if (isDark) 0.50f else 0.28f),
      swatches[1].toColor(if (isDark) 0.42f else 0.24f),
      swatches[2].toColor(if (isDark) 0.38f else 0.22f),
      swatches[3].toColor(if (isDark) 0.34f else 0.20f),
      triRgb.toColor(if (isDark) 0.55f else 0.28f),
    )
  }

  val accentColor = glowRgb.toColor()
  val topColor = if (isDark) pRgb.toColor() else hslToRgb(h, (s * 0.72f).coerceIn(24f, 68f), 88f).toColor()
  val midColor = if (isDark) secRgb.toColor() else hslToRgb(h, (s * 0.56f).coerceIn(18f, 52f), 94f).toColor()
  val botColor = if (isDark) triRgb.toColor() else Color(0xFFFFFFFF)
  val lum = 0.2126f * accentColor.red + 0.7152f * accentColor.green + 0.0722f * accentColor.blue
  val smartOnAccent = if (isDark) Color(0xFF120408) else if (lum > 0.56f) Color(0xFF0F172A) else Color.White

  return DynamicThemeColors(
    accent = accentColor,
    accentMuted = secRgb.toColor(),
    surfaceTint = topColor,
    heroTop = topColor,
    heroMid = midColor,
    heroBottom = botColor,
    shadowColor = accentColor,
    onAccent = smartOnAccent,
    orbColors = computedOrbs,
  )
}

private fun colorDistance(a: Rgb, b: Rgb): Int =
  abs(a.r - b.r) + abs(a.g - b.g) + abs(a.b - b.b)

private fun boostVibrancy(rgb: Rgb): Rgb {
  val hsl = rgbToHsl(rgb)
  if (hsl.s < 8f) return rgb
  val sat = (hsl.s * 1.28f).coerceIn(36f, 94f)
  val light = hsl.l.coerceIn(22f, 66f)
  return hslToRgb(hsl.h, sat, light)
}

private fun buildExpandedSwatches(primary: Rgb, palette: List<Rgb>): List<Rgb> {
  val out = mutableListOf<Rgb>()
  for (item in (listOf(primary) + palette)) {
    if (out.none { colorDistance(it, item) < 28 }) {
      out += item
    }
    if (out.size == 6) return out
  }
  val baseHsl = rgbToHsl(primary)
  val offsets = floatArrayOf(28f, -34f, 68f, -72f, 125f, 180f)
  var idx = 0
  while (out.size < 6 && idx < offsets.size) {
    val hue = (baseHsl.h + offsets[idx] + 360f) % 360f
    val sat = (baseHsl.s * 1.1f).coerceIn(48f, 90f)
    val light = (30f + (idx % 3) * 10f).coerceIn(24f, 56f)
    out += hslToRgb(hue, sat, light)
    idx++
  }
  while (out.size < 6) out += primary
  return out
}

/**
 * Extracts up to 6 distinct vibrancy-weighted swatches from artwork via Coil + AndroidX Palette,
 * mirroring Echo-Music's `PlayerColorExtractor` multi-swatch ranking.
 */
suspend fun extractArtworkPalette(
  context: Context,
  imageUrl: String?,
  seed: String,
): List<Rgb> = withContext(Dispatchers.IO) {
  val cacheKey = "${imageUrl.orEmpty()}|$seed"
  extractedPaletteCache[cacheKey]?.let { return@withContext it }

  if (!imageUrl.isNullOrBlank()) {
    val req = ImageRequest.Builder(context)
      .data(imageUrl)
      .allowHardware(false)
      .size(112)
      .build()
    val result = runCatching { context.imageLoader.execute(req) }.getOrNull()
    val bitmap = (result as? SuccessResult)?.drawable?.let { (it as? BitmapDrawable)?.bitmap }
    if (bitmap != null) {
      val palette = Palette.from(bitmap).maximumColorCount(16).generate()
      val orderedSwatches = listOfNotNull(
        palette.vibrantSwatch,
        palette.lightVibrantSwatch,
        palette.darkVibrantSwatch,
        palette.mutedSwatch,
        palette.lightMutedSwatch,
        palette.darkMutedSwatch,
        palette.dominantSwatch,
      ) + palette.swatches.sortedByDescending { it.population }

      val selected = mutableListOf<Rgb>()
      for (sw in orderedSwatches) {
        val c = sw.rgb
        val raw = Rgb((c shr 16) and 0xFF, (c shr 8) and 0xFF, c and 0xFF)
        val boosted = boostVibrancy(raw)
        if (selected.none { colorDistance(it, boosted) < 42 }) {
          selected += boosted
          if (selected.size >= 6) break
        }
      }
      if (selected.isNotEmpty()) {
        val padded = buildExpandedSwatches(selected.first(), selected)
        extractedPaletteCache[cacheKey] = padded
        return@withContext padded
      }
    }
  }

  val seededPrimary = deriveSeededRgb(seed)
  buildExpandedSwatches(seededPrimary, listOf(seededPrimary)).also {
    extractedPaletteCache[cacheKey] = it
  }
}

/**
 * Convenience single-swatch extractor backed by the 6-swatch `extractArtworkPalette`.
 */
suspend fun extractDominantRgb(
  context: Context,
  imageUrl: String?,
  seed: String,
): Rgb = extractArtworkPalette(context, imageUrl, seed).first()

/**
 * Echo-Music GLOW_ANIMATED 6-orb drifting radial gradient background:
 * renders 6 slowly orbiting sinusoidal radial gradients with zero full-screen blur passes
 * so Jetpack Compose maintains locked high frame-rate rendering on Android 12+.
 */
private data class OrbSpec(
  val cx: Float,
  val cy: Float,
  val dx: Float,
  val dy: Float,
  val freq: Float,
  val offset: Float,
  val scale: Float,
  val alpha: Float,
)

private val GLOW_ORB_SPECS = listOf(
  OrbSpec(0.22f, 0.18f, 0.14f, 0.10f, 1f, 0.0f, 0.78f, 0.72f),
  OrbSpec(0.80f, 0.24f, -0.15f, 0.12f, 1f, 1.1f, 0.72f, 0.64f),
  OrbSpec(0.30f, 0.56f, 0.12f, -0.13f, 2f, 2.2f, 0.68f, 0.52f),
  OrbSpec(0.76f, 0.64f, -0.13f, -0.11f, 1f, 3.4f, 0.70f, 0.54f),
  OrbSpec(0.18f, 0.86f, 0.16f, -0.09f, 1f, 4.3f, 0.66f, 0.46f),
  OrbSpec(0.56f, 0.36f, -0.10f, 0.14f, 2f, 5.1f, 0.62f, 0.42f),
)

private class OrbShaderSlot {
  var lastColor: Color = Color.Unspecified
  var lastRadius: Float = -1f
  var brush: Brush? = null
}

@Composable
fun GlowMeshBackground(
  orbColors: List<Color>,
  modifier: Modifier = Modifier,
  isDark: Boolean = true,
  baseColor: Color = if (isDark) Color(0xFF090508) else Color(0xFFF8FAFC),
  veilMidColor: Color = if (isDark) Color(0x33080406) else Color(0x22FFFFFF),
  veilBottomColor: Color = if (isDark) Color(0xBB080406) else Color(0x88F8FAFC),
) {
  val safeColors = remember(orbColors) {
    List(6) { i -> orbColors.getOrElse(i) { orbColors.firstOrNull() ?: Color(0xFF9E1F46) } }
  }

  val anim0 = animateColorAsState(safeColors[0], tween(1100, easing = FastOutSlowInEasing), label = "orb0")
  val anim1 = animateColorAsState(safeColors[1], tween(1100, easing = FastOutSlowInEasing), label = "orb1")
  val anim2 = animateColorAsState(safeColors[2], tween(1100, easing = FastOutSlowInEasing), label = "orb2")
  val anim3 = animateColorAsState(safeColors[3], tween(1100, easing = FastOutSlowInEasing), label = "orb3")
  val anim4 = animateColorAsState(safeColors[4], tween(1100, easing = FastOutSlowInEasing), label = "orb4")
  val anim5 = animateColorAsState(safeColors[5], tween(1100, easing = FastOutSlowInEasing), label = "orb5")
  val paletteStates = remember { arrayOf(anim0, anim1, anim2, anim3, anim4, anim5) }
  val orbSlots = remember { Array(6) { OrbShaderSlot() } }
  val veilBrush = remember(veilMidColor, veilBottomColor) {
    Brush.verticalGradient(
      colors = listOf(
        Color.Transparent,
        veilMidColor,
        veilBottomColor,
      ),
    )
  }

  val infinite = rememberInfiniteTransition(label = "glow_mesh_transition")
  val phaseState = infinite.animateFloat(
    initialValue = 0f,
    targetValue = (2.0 * PI).toFloat(),
    animationSpec = infiniteRepeatable(
      animation = tween(durationMillis = 20_000, easing = LinearEasing),
      repeatMode = RepeatMode.Restart,
    ),
    label = "glow_mesh_phase",
  )

  Canvas(modifier = modifier.fillMaxSize()) {
    drawRect(baseColor)
    val phase = phaseState.value
    val w = size.width
    val h = size.height
    val baseRadius = maxOf(w, h)

    for (idx in GLOW_ORB_SPECS.indices) {
      val spec = GLOW_ORB_SPECS[idx]
      val angle = phase * spec.freq + spec.offset
      val cx = w * (spec.cx + spec.dx * sin(angle))
      val cy = h * (spec.cy + spec.dy * cos(angle * 0.85f))
      val radius = (baseRadius * spec.scale).coerceAtLeast(120f)
      val color = paletteStates[idx].value
      val slot = orbSlots[idx]
      val brush = if (slot.brush != null && slot.lastColor == color && abs(slot.lastRadius - radius) < 0.5f) {
        slot.brush!!
      } else {
        Brush.radialGradient(
          colors = listOf(
            color.copy(alpha = (color.alpha * spec.alpha).coerceIn(0.22f, 0.80f)),
            color.copy(alpha = (color.alpha * 0.25f).coerceIn(0.06f, 0.28f)),
            Color.Transparent,
          ),
          center = Offset.Zero,
          radius = radius,
        ).also {
          slot.lastColor = color
          slot.lastRadius = radius
          slot.brush = it
        }
      }
      translate(left = cx, top = cy) {
        drawCircle(
          brush = brush,
          radius = radius,
          center = Offset.Zero,
        )
      }
    }

    // Gentle bottom contrast veil so player controls and lyrics always read crisply
    drawRect(brush = veilBrush)
  }
}
