package com.rhythmx.app.ui.components

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.palette.graphics.Palette
import coil.ImageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.rhythmx.app.model.SongDto
import com.rhythmx.app.ui.theme.RhythmTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.OutputStream
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private enum class ShareCardFormat(val label: String, val mime: String, val ext: String) {
  PNG("Still Image (PNG)", "image/png", "png"),
  GIF("Animated Loop (GIF)", "image/gif", "gif"),
}

/**
 * Echo Music "Share as card": 9:16 live preview extracted from cover art colors,
 * offering both Still PNG (1080x1920) and Animated GIF loop (glow + equalizer bars move;
 * cover remains static & sharp for compact size).
 */
@Composable
fun SongShareCardSheetContent(
  song: SongDto,
  artworkUrl: String?,
  accentColor: Color,
  onToast: (String) -> Unit,
  onClose: () -> Unit,
) {
  val ctx = LocalContext.current
  val palette = RhythmTheme
  val scope = rememberCoroutineScope()
  var format by remember { mutableStateOf(ShareCardFormat.PNG) }
  var coverBitmap by remember(song.songKey, artworkUrl) { mutableStateOf<Bitmap?>(null) }
  var bgTopColor by remember(song.songKey) { mutableStateOf(0xFF420210.toInt()) }
  var bgBottomColor by remember(song.songKey) { mutableStateOf(0xFF0A0004.toInt()) }
  var glowColor by remember(song.songKey) { mutableStateOf(0xFFF43F5E.toInt()) }
  var isExporting by remember { mutableStateOf(false) }

  LaunchedEffect(song.songKey, artworkUrl) {
    if (artworkUrl.isNullOrBlank()) return@LaunchedEffect
    val bmp = withContext(Dispatchers.IO) { loadShareCoverBitmap(ctx, artworkUrl) } ?: return@LaunchedEffect
    coverBitmap = bmp
    val swatch = withContext(Dispatchers.Default) {
      runCatching { Palette.from(bmp).generate() }.getOrNull()
    }
    if (swatch != null) {
      val vibrant = swatch.vibrantSwatch?.rgb ?: swatch.dominantSwatch?.rgb ?: 0xFFF43F5E.toInt()
      val dark = swatch.darkVibrantSwatch?.rgb ?: swatch.darkMutedSwatch?.rgb ?: 0xFF1A040A.toInt()
      glowColor = vibrant
      bgTopColor = blendAndroidColor(dark, vibrant, 0.28f)
      bgBottomColor = blendAndroidColor(dark, AndroidColor.BLACK, 0.65f)
    }
  }

  val inf = rememberInfiniteTransition(label = "share_card_loop")
  val phase by inf.animateFloat(
    initialValue = 0f,
    targetValue = (2f * PI).toFloat(),
    animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Restart),
    label = "share_card_phase",
  )

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 20.dp)
      .padding(bottom = 28.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Column {
        Text("Share as card", color = palette.textPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Text("9:16 cover gradient with glow & live bars", color = palette.textMuted, fontSize = 12.sp)
      }
      IconButton(onClick = onClose) {
        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = palette.textPrimary)
      }
    }

    // Live 9:16 Preview matching exported PNG / GIF exactly
    Box(
      modifier = Modifier
        .width(210.dp)
        .aspectRatio(9f / 16f)
        .clip(RoundedCornerShape(24.dp))
        .background(
          Brush.verticalGradient(listOf(Color(bgTopColor), Color(bgBottomColor))),
        )
        .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(24.dp)),
    ) {
      // Soft moving radial glow (animated in GIF mode, centered in PNG mode)
      val animPhase = if (format == ShareCardFormat.GIF) phase else 0.7f
      Canvas(modifier = Modifier.fillMaxSize()) {
        val cx = size.width * (0.5f + 0.18f * cos(animPhase))
        val cy = size.height * (0.38f + 0.08f * sin(animPhase))
        drawCircle(
          brush = Brush.radialGradient(
            colors = listOf(Color(glowColor).copy(alpha = 0.45f), Color.Transparent),
            center = Offset(cx, cy),
            radius = size.width * 0.78f,
          ),
          radius = size.width * 0.78f,
          center = Offset(cx, cy),
        )
      }

      Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          "RHYTHMX",
          color = Color.White.copy(alpha = 0.72f),
          fontSize = 10.sp,
          fontWeight = FontWeight.Bold,
          letterSpacing = 2.sp,
        )

        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
          Box(
            modifier = Modifier
              .size(144.dp)
              .clip(RoundedCornerShape(18.dp))
              .background(Color.White.copy(alpha = 0.10f))
              .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(18.dp)),
            contentAlignment = Alignment.Center,
          ) {
            val bmp = coverBitmap
            if (bmp != null) {
              Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = song.cleanTitle,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
              )
            } else {
              Text("♪", color = Color.White.copy(alpha = 0.6f), fontSize = 42.sp)
            }
          }

          Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
              song.cleanTitle,
              color = Color.White,
              fontSize = 14.sp,
              fontWeight = FontWeight.ExtraBold,
              textAlign = TextAlign.Center,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              song.resolvedArtist,
              color = Color.White.copy(alpha = 0.74f),
              fontSize = 11.sp,
              fontWeight = FontWeight.Medium,
              textAlign = TextAlign.Center,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }

          // Equalizer bars (animated in GIF, static snapshot in PNG)
          Canvas(modifier = Modifier.width(86.dp).height(24.dp)) {
            val bars = 9
            val barW = 4.dp.toPx()
            val gap = (size.width - bars * barW) / (bars - 1).coerceAtLeast(1)
            for (i in 0 until bars) {
              val hFrac = (0.28f + 0.68f * (0.5f + 0.5f * sin(animPhase * 2f + i * 0.78f))).coerceIn(0.2f, 1f)
              val barH = size.height * hFrac
              drawRoundRect(
                color = Color.White.copy(alpha = 0.88f),
                topLeft = Offset(i * (barW + gap), (size.height - barH) / 2f),
                size = Size(barW, barH),
                cornerRadius = CornerRadius(barW / 2f, barW / 2f),
              )
            }
          }
        }

        Text(
          if (format == ShareCardFormat.GIF) "Animated Loop • 9:16" else "Listen on RhythmX",
          color = Color.White.copy(alpha = 0.48f),
          fontSize = 9.sp,
          fontWeight = FontWeight.Medium,
        )
      }
    }

    // Format segmented buttons (Echo style: rounded pills, no M3 tab bar)
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(24.dp))
        .background(palette.wellSurface)
        .border(0.75.dp, palette.rowBorder, RoundedCornerShape(24.dp))
        .padding(4.dp),
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      ShareCardFormat.entries.forEach { option ->
        val selected = format == option
        Box(
          modifier = Modifier
            .weight(1f)
            .clip(CircleShape)
            .background(if (selected) accentColor else Color.Transparent)
            .clickable { format = option }
            .padding(vertical = 10.dp),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            option.label,
            color = if (selected) palette.onAccent else palette.textSecondary,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
          )
        }
      }
    }

    Button(
      onClick = {
        if (isExporting) return@Button
        isExporting = true
        scope.launch {
          val result = withContext(Dispatchers.IO) {
            runCatching {
              val dir = File(ctx.cacheDir, "shared_lyrics").apply { mkdirs() }
              val outFile = File(dir, "rhythmx_card_${System.currentTimeMillis()}.${format.ext}")
              if (format == ShareCardFormat.PNG) {
                val bmp = renderSongShareCardFrame(
                  width = 1080,
                  height = 1920,
                  cover = coverBitmap,
                  title = song.cleanTitle,
                  artist = song.resolvedArtist,
                  topColor = bgTopColor,
                  bottomColor = bgBottomColor,
                  glowColor = glowColor,
                  phase = 0.7f,
                )
                outFile.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 96, it) }
                bmp.recycle()
              } else {
                val frames = (0 until 10).map { idx ->
                  val p = (idx.toFloat() / 10f) * (2f * PI.toFloat())
                  renderSongShareCardFrame(
                    width = 360,
                    height = 640,
                    cover = coverBitmap,
                    title = song.cleanTitle,
                    artist = song.resolvedArtist,
                    topColor = bgTopColor,
                    bottomColor = bgBottomColor,
                    glowColor = glowColor,
                    phase = p,
                  )
                }
                outFile.outputStream().use { os ->
                  encodeAnimatedGif(frames, delayCs = 12, out = os)
                }
                frames.forEach { it.recycle() }
              }
              outFile
            }
          }
          isExporting = false
          result.onSuccess { file ->
            shareMediaFile(ctx, file, format.mime, "${song.cleanTitle} — ${song.resolvedArtist}")
          }.onFailure { err ->
            onToast("Could not export card: ${err.message ?: "error"}")
          }
        }
      },
      shape = CircleShape,
      colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = palette.onAccent),
      modifier = Modifier.fillMaxWidth().height(50.dp),
    ) {
      if (isExporting) {
        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = palette.onAccent)
        Text("  Rendering ${format.ext.uppercase()}…", fontWeight = FontWeight.Bold)
      } else {
        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
        Text("  Share ${format.ext.uppercase()} Card", fontWeight = FontWeight.Bold)
      }
    }
  }
}

private suspend fun loadShareCoverBitmap(ctx: Context, url: String): Bitmap? = runCatching {
  val loader = ImageLoader(ctx)
  val req = ImageRequest.Builder(ctx)
    .data(url)
    .allowHardware(false)
    .size(640)
    .build()
  val res = loader.execute(req) as? SuccessResult ?: return@runCatching null
  (res.drawable as? BitmapDrawable)?.bitmap
}.getOrNull()

private fun blendAndroidColor(c1: Int, c2: Int, ratio: Float): Int {
  val inv = 1f - ratio
  val r = (AndroidColor.red(c1) * inv + AndroidColor.red(c2) * ratio).toInt().coerceIn(0, 255)
  val g = (AndroidColor.green(c1) * inv + AndroidColor.green(c2) * ratio).toInt().coerceIn(0, 255)
  val b = (AndroidColor.blue(c1) * inv + AndroidColor.blue(c2) * ratio).toInt().coerceIn(0, 255)
  return AndroidColor.rgb(r, g, b)
}

private fun renderSongShareCardFrame(
  width: Int,
  height: Int,
  cover: Bitmap?,
  title: String,
  artist: String,
  topColor: Int,
  bottomColor: Int,
  glowColor: Int,
  phase: Float,
): Bitmap {
  val out = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
  val canvas = AndroidCanvas(out)
  val scale = width / 360f

  // Gradient base
  val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    shader = LinearGradient(0f, 0f, 0f, height.toFloat(), topColor, bottomColor, Shader.TileMode.CLAMP)
  }
  canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

  // Moving soft radial glow
  val gx = width * (0.5f + 0.18f * cos(phase))
  val gy = height * (0.38f + 0.08f * sin(phase))
  val gr = width * 0.78f
  val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    val gCol = AndroidColor.argb(120, AndroidColor.red(glowColor), AndroidColor.green(glowColor), AndroidColor.blue(glowColor))
    shader = RadialGradient(gx, gy, gr, gCol, AndroidColor.TRANSPARENT, Shader.TileMode.CLAMP)
  }
  canvas.drawCircle(gx, gy, gr, glowPaint)

  // Header brand mark
  val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = AndroidColor.argb(190, 255, 255, 255)
    textSize = 16f * scale
    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    textAlign = Paint.Align.CENTER
    letterSpacing = 0.22f
  }
  canvas.drawText("RHYTHMX", width / 2f, 84f * scale, headerPaint)

  // Centered sharp cover square
  val coverSize = 236f * scale
  val left = (width - coverSize) / 2f
  val top = height * 0.25f
  val rect = RectF(left, top, left + coverSize, top + coverSize)
  val corner = 28f * scale
  val clipPath = Path().apply { addRoundRect(rect, corner, corner, Path.Direction.CW) }
  canvas.save()
  canvas.clipPath(clipPath)
  if (cover != null) {
    val srcSize = minOf(cover.width, cover.height)
    val sx = (cover.width - srcSize) / 2
    val sy = (cover.height - srcSize) / 2
    canvas.drawBitmap(cover, Rect(sx, sy, sx + srcSize, sy + srcSize), rect, Paint(Paint.FILTER_BITMAP_FLAG))
  } else {
    canvas.drawColor(AndroidColor.argb(40, 255, 255, 255))
  }
  canvas.restore()

  val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = AndroidColor.argb(60, 255, 255, 255)
    style = Paint.Style.STROKE
    strokeWidth = 2f * scale
  }
  canvas.drawRoundRect(rect, corner, corner, borderPaint)

  // Title & artist text
  val titleWidth = (width * 0.80f).toInt().coerceAtLeast(100)
  val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
    color = AndroidColor.WHITE
    textSize = 24f * scale
    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
  }
  val titleLayout = StaticLayout.Builder.obtain(title, 0, title.length, titlePaint, titleWidth)
    .setAlignment(Layout.Alignment.ALIGN_CENTER)
    .setMaxLines(2)
    .build()
  val titleTop = top + coverSize + 36f * scale
  canvas.save()
  canvas.translate((width - titleWidth) / 2f, titleTop)
  titleLayout.draw(canvas)
  canvas.restore()

  val artistPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = AndroidColor.argb(195, 255, 255, 255)
    textSize = 16f * scale
    textAlign = Paint.Align.CENTER
  }
  canvas.drawText(artist, width / 2f, titleTop + titleLayout.height + 28f * scale, artistPaint)

  // Equalizer bars
  val bars = 9
  val eqWidth = 148f * scale
  val barW = 7f * scale
  val barMaxH = 44f * scale
  val eqStartX = (width - eqWidth) / 2f
  val eqCenterY = titleTop + titleLayout.height + 86f * scale
  val gap = (eqWidth - bars * barW) / (bars - 1)
  val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = AndroidColor.argb(230, 255, 255, 255) }
  for (i in 0 until bars) {
    val hFrac = (0.28f + 0.68f * (0.5f + 0.5f * sin(phase * 2f + i * 0.78f))).coerceIn(0.2f, 1f)
    val bh = barMaxH * hFrac
    val bx = eqStartX + i * (barW + gap)
    canvas.drawRoundRect(bx, eqCenterY - bh / 2f, bx + barW, eqCenterY + bh / 2f, barW / 2f, barW / 2f, barPaint)
  }

  // Footer caption
  val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = AndroidColor.argb(135, 255, 255, 255)
    textSize = 13f * scale
    textAlign = Paint.Align.CENTER
  }
  canvas.drawText("Listen on RhythmX", width / 2f, height - 56f * scale, footerPaint)
  return out
}

private fun shareMediaFile(ctx: Context, file: File, mime: String, text: String) {
  val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", file)
  val intent = Intent(Intent.ACTION_SEND).apply {
    type = mime
    putExtra(Intent.EXTRA_STREAM, uri)
    putExtra(Intent.EXTRA_TEXT, text)
    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
  }
  ctx.startActivity(Intent.createChooser(intent, "Share Song Card"))
}

/**
 * Compact pure-Kotlin GIF89a encoder using a uniform 6x6x6 color cube (+ grayscale ramp)
 * and LZW compression so animated 9:16 share loops require zero native/external deps.
 */
private fun encodeAnimatedGif(frames: List<Bitmap>, delayCs: Int, out: OutputStream) {
  if (frames.isEmpty()) return
  val w = frames.first().width
  val h = frames.first().height

  // Build 256-color global palette: 216 (6x6x6 RGB cube) + 40 neutral grayscale steps
  val palette = ByteArray(256 * 3)
  var pIdx = 0
  for (r in 0 until 6) {
    for (g in 0 until 6) {
      for (b in 0 until 6) {
        palette[pIdx++] = (r * 51).toByte()
        palette[pIdx++] = (g * 51).toByte()
        palette[pIdx++] = (b * 51).toByte()
      }
    }
  }
  for (gray in 0 until 40) {
    val v = ((gray * 255) / 39).toByte()
    palette[pIdx++] = v
    palette[pIdx++] = v
    palette[pIdx++] = v
  }

  fun writeShortLE(v: Int) {
    out.write(v and 0xFF)
    out.write((v shr 8) and 0xFF)
  }

  // Header + Logical Screen Descriptor
  out.write("GIF89a".toByteArray(Charsets.US_ASCII))
  writeShortLE(w)
  writeShortLE(h)
  out.write(0xF7) // Global Color Table flag=1, color res=7, sort=0, size=7 (256 colors)
  out.write(0)
  out.write(0)
  out.write(palette)

  // NETSCAPE 2.0 infinite loop application extension
  out.write(byteArrayOf(0x21, 0xFF.toByte(), 0x0B))
  out.write("NETSCAPE2.0".toByteArray(Charsets.US_ASCII))
  out.write(byteArrayOf(0x03, 0x01, 0x00, 0x00, 0x00))

  val pixels = IntArray(w * h)
  val indexed = ByteArray(w * h)

  for (bmp in frames) {
    bmp.getPixels(pixels, 0, w, 0, 0, w, h)
    for (i in pixels.indices) {
      val px = pixels[i]
      val r = (px shr 16) and 0xFF
      val g = (px shr 8) and 0xFF
      val b = px and 0xFF
      val maxC = maxOf(r, g, b)
      val minC = minOf(r, g, b)
      indexed[i] = if (maxC - minC <= 10) {
        (216 + ((r + g + b) * 39) / 765).toByte()
      } else {
        val ri = (r * 5 + 127) / 255
        val gi = (g * 5 + 127) / 255
        val bi = (b * 5 + 127) / 255
        (ri * 36 + gi * 6 + bi).toByte()
      }
    }

    // Graphic Control Extension
    out.write(byteArrayOf(0x21, 0xF9.toByte(), 0x04, 0x04))
    writeShortLE(delayCs)
    out.write(0)
    out.write(0)

    // Image Descriptor
    out.write(0x2C)
    writeShortLE(0)
    writeShortLE(0)
    writeShortLE(w)
    writeShortLE(h)
    out.write(0)

    // LZW Minimum Code Size = 8
    out.write(8)
    val lzwData = lzwEncodeGif(indexed, minCodeSize = 8)
    var pos = 0
    while (pos < lzwData.size) {
      val chunk = minOf(255, lzwData.size - pos)
      out.write(chunk)
      out.write(lzwData, pos, chunk)
      pos += chunk
    }
    out.write(0) // Block terminator
  }

  out.write(0x3B) // Trailer
  out.flush()
}

private fun lzwEncodeGif(indices: ByteArray, minCodeSize: Int): ByteArray {
  val clearCode = 1 shl minCodeSize
  val eoiCode = clearCode + 1
  val maxTable = 4096
  val out = ByteArrayOutputStream(indices.size / 2 + 64)

  var bitBuf = 0
  var bitCount = 0
  var codeSize = minCodeSize + 1
  var nextCode = eoiCode + 1
  val dict = HashMap<Int, Int>(4096)

  fun emit(code: Int) {
    bitBuf = bitBuf or (code shl bitCount)
    bitCount += codeSize
    while (bitCount >= 8) {
      out.write(bitBuf and 0xFF)
      bitBuf = bitBuf ushr 8
      bitCount -= 8
    }
  }

  emit(clearCode)
  if (indices.isNotEmpty()) {
    var prefix = indices[0].toInt() and 0xFF
    for (i in 1 until indices.size) {
      val k = indices[i].toInt() and 0xFF
      val key = (prefix shl 8) or k
      val found = dict[key]
      if (found != null) {
        prefix = found
      } else {
        emit(prefix)
        if (nextCode < maxTable) {
          dict[key] = nextCode++
          if (nextCode == (1 shl codeSize) + 1 && codeSize < 12) {
            codeSize++
          }
        } else {
          emit(clearCode)
          dict.clear()
          codeSize = minCodeSize + 1
          nextCode = eoiCode + 1
        }
        prefix = k
      }
    }
    emit(prefix)
  }
  emit(eoiCode)
  if (bitCount > 0) out.write(bitBuf and 0xFF)
  return out.toByteArray()
}
