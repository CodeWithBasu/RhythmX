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
  val heroMid: Color,
  val heroBottom: Color,
  val shadowColor: Color,
  val onAccent: Color,
)

private val extractedRgbCache = ConcurrentHashMap<String, Rgb>()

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
 * Generates exact 1:1 album-reactive background & glow palettes matching `lib/artwork-cache.ts`:
 * saturated rich cover top (32-38% lightness) -> deeper mid (19-26%) -> velvet shadow base (9-12%).
 */
fun generateDynamicThemeColors(
  baseRgb: Rgb,
  mode: DynamicPaletteMode,
): DynamicThemeColors {
  val hsl = rgbToHsl(baseRgb)
  val h = hsl.h
  val s = hsl.s

  val pRgb: Rgb
  val secRgb: Rgb
  val triRgb: Rgb

  when (mode) {
    DynamicPaletteMode.MONOCHROME -> {
      val lum = (hsl.l * 1.45f).coerceIn(76f, 115f).roundToInt()
      pRgb = Rgb(lum, (lum + 2).coerceAtMost(255), (lum + 6).coerceAtMost(255))
      secRgb = Rgb((lum * 0.56f).roundToInt(), (lum * 0.58f).roundToInt(), (lum * 0.62f).roundToInt())
      triRgb = Rgb((lum * 0.24f).roundToInt(), (lum * 0.26f).roundToInt(), (lum * 0.30f).roundToInt())
      return DynamicThemeColors(
        accent = Color(0xFFF4F4F5),
        accentMuted = secRgb.toColor(),
        surfaceTint = pRgb.toColor(0.35f),
        heroTop = pRgb.toColor(),
        heroMid = secRgb.toColor(),
        heroBottom = triRgb.toColor(),
        shadowColor = Color(0xFFB4B4BC),
        onAccent = Color(0xFF120408),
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
  }

  val glowRgb = hslToRgb(h, (s * 1.25f).coerceIn(68f, 94f), 54f)
  return DynamicThemeColors(
    accent = glowRgb.toColor(),
    accentMuted = secRgb.toColor(),
    surfaceTint = pRgb.toColor(),
    heroTop = pRgb.toColor(),
    heroMid = secRgb.toColor(),
    heroBottom = triRgb.toColor(),
    shadowColor = glowRgb.toColor(),
    onAccent = Color(0xFF120408),
  )
}

/**
 * Extracts vivid palette swatch from artwork URL via Coil + AndroidX Palette.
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
