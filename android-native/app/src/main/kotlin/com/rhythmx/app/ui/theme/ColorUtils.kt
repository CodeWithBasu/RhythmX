package com.rhythmx.app.ui.theme

import android.content.Context
import android.graphics.drawable.BitmapDrawable
import androidx.compose.ui.graphics.Color
import androidx.palette.graphics.Palette
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.rhythmx.app.model.DynamicPaletteMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.roundToInt

data class Rgb(val r: Int, val g: Int, val b: Int) {
  fun toColor(alpha: Float = 1f): Color = Color(r / 255f, g / 255f, b / 255f, alpha)
}

data class Hsl(val h: Float, val s: Float, val l: Float)

data class DynamicThemeColors(
  val accent: Color,
  val accentMuted: Color,
  val surfaceTint: Color,
  val heroTop: Color,
  val heroBottom: Color,
  val onAccent: Color,
)

private val extractedRgbCache = ConcurrentHashMap<String, Rgb>()

/**
 * Generates deterministically seeded rose-crimson fallback RGB when artwork is missing or unreadable,
 * matching the signature RhythmX palette algorithm.
 */
fun deriveSeededRgb(seed: String): Rgb {
  if (seed.isBlank()) return Rgb(251, 113, 133)
  var hash = 0L
  for (ch in seed) {
    hash = ((hash shl 5) - hash) + ch.code
    hash = hash and 0xFFFFFFFFL
  }
  val absHash = abs(hash.toInt())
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
 * Generates the 5 Material 3 Expressive artwork-reactive themes matching the RhythmX web palette:
 * Monochrome, Tonal, Vibrant, Expressive, and Aurora.
 */
fun generateDynamicThemeColors(
  baseRgb: Rgb,
  mode: DynamicPaletteMode,
): DynamicThemeColors {
  val hsl = rgbToHsl(baseRgb)
  val h = hsl.h
  val s = hsl.s

  return when (mode) {
    DynamicPaletteMode.MONOCHROME -> DynamicThemeColors(
      accent = Color(0xFFF4F4F5),
      accentMuted = Color(0xFFA1A1AA),
      surfaceTint = Color(0xFF18181B),
      heroTop = Color(0xFF1C1C22),
      heroBottom = Color(0xFF0A0A0D),
      onAccent = Color(0xFF09090B),
    )

    DynamicPaletteMode.TONAL -> {
      val sat = s.coerceIn(28f, 52f)
      DynamicThemeColors(
        accent = hslToRgb(h, sat, 66f).toColor(),
        accentMuted = hslToRgb(h, sat * 0.65f, 48f).toColor(),
        surfaceTint = hslToRgb(h, sat * 0.4f, 13f).toColor(),
        heroTop = hslToRgb(h, sat * 0.55f, 18f).toColor(),
        heroBottom = hslToRgb(h, 24f, 6f).toColor(),
        onAccent = Color(0xFF09090B),
      )
    }

    DynamicPaletteMode.VIBRANT -> {
      val sat = s.coerceAtLeast(80f).coerceAtMost(96f)
      DynamicThemeColors(
        accent = hslToRgb(h, sat, 62f).toColor(),
        accentMuted = hslToRgb((h + 24f) % 360f, sat * 0.85f, 54f).toColor(),
        surfaceTint = hslToRgb(h, 48f, 14f).toColor(),
        heroTop = hslToRgb(h, sat * 0.65f, 20f).toColor(),
        heroBottom = hslToRgb((h + 18f) % 360f, 34f, 6f).toColor(),
        onAccent = Color(0xFF09090B),
      )
    }

    DynamicPaletteMode.AURORA -> {
      val shifted = (h + 38f) % 360f
      val sat = s.coerceAtLeast(72f).coerceAtMost(92f)
      DynamicThemeColors(
        accent = hslToRgb(shifted, sat, 65f).toColor(),
        accentMuted = hslToRgb((shifted + 60f) % 360f, sat * 0.85f, 58f).toColor(),
        surfaceTint = hslToRgb(shifted, 42f, 13f).toColor(),
        heroTop = hslToRgb(h, sat * 0.55f, 20f).toColor(),
        heroBottom = hslToRgb(shifted, 38f, 7f).toColor(),
        onAccent = Color(0xFF09090B),
      )
    }

    DynamicPaletteMode.EXPRESSIVE -> {
      val comp = (h + 150f) % 360f
      val sat = s.coerceAtLeast(76f).coerceAtMost(95f)
      DynamicThemeColors(
        accent = hslToRgb(h, sat, 63f).toColor(),
        accentMuted = hslToRgb(comp, 78f, 60f).toColor(),
        surfaceTint = hslToRgb(h, 44f, 13f).toColor(),
        heroTop = hslToRgb(h, 58f, 19f).toColor(),
        heroBottom = hslToRgb(comp, 26f, 6f).toColor(),
        onAccent = Color(0xFF09090B),
      )
    }
  }
}

/**
 * Extracts a vivid software bitmap swatch from Coil + AndroidX Palette and caches by track seed
 * so rapid queue skipping transitions colors without blocking UI frames.
 */
suspend fun extractDominantRgb(
  context: Context,
  imageUrl: String?,
  seed: String,
): Rgb = withContext(Dispatchers.IO) {
  val cacheKey = "${imageUrl.orEmpty()}|$seed"
  extractedRgbCache[cacheKey]?.let { return@withContext it }

  if (!imageUrl.isNullOrBlank()) {
    val req = ImageRequest.Builder(context)
      .data(imageUrl)
      .allowHardware(false)
      .size(112)
      .build()
    val result = runCatching { context.imageLoader.execute(req) }.getOrNull()
    val bitmap = (result as? SuccessResult)?.drawable?.let { (it as? BitmapDrawable)?.bitmap }
    if (bitmap != null) {
      val palette = Palette.from(bitmap).maximumColorCount(12).generate()
      val swatch = palette.vibrantSwatch ?: palette.dominantSwatch ?: palette.lightVibrantSwatch
      if (swatch != null) {
        val c = swatch.rgb
        val rgb = Rgb((c shr 16) and 0xFF, (c shr 8) and 0xFF, c and 0xFF)
        extractedRgbCache[cacheKey] = rgb
        return@withContext rgb
      }
    }
  }

  deriveSeededRgb(seed).also { extractedRgbCache[cacheKey] = it }
}
