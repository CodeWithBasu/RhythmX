package com.rhythmx.app.ui.screens

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.Typeface
import android.provider.Settings
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.rhythmx.app.model.SongDto
import com.rhythmx.app.ui.CatalogSlice
import com.rhythmx.app.ui.components.RhythmArtwork
import com.rhythmx.app.ui.components.nothingMonoStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private const val SLIDE_COUNT = 7
private const val SLIDE_DURATION_MS = 6200L

/**
 * Full-screen Echo Music inspired Wrapped Story with indigo-cyan brand anchor,
 * adaptive aurora gradients, segmented progress bar (tap left/right, hold-to-pause,
 * swipe-down dismiss), interactive trading card, Listening Age reveal, Listening Receipt,
 * and 9:16 PNG poster export.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WrappedScreen(
  catalog: CatalogSlice,
  dailyListeningSeconds: Map<String, Long>,
  resolveUrl: (String?) -> String,
  onPlaySample: (SongDto) -> Unit,
  onToast: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  val ctx = LocalContext.current
  val scope = rememberCoroutineScope()
  val reducedMotion = remember(ctx) {
    runCatching {
      Settings.Global.getFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }.getOrDefault(false)
  }

  val historyPool = remember(catalog.recentSongs, catalog.songs) {
    (catalog.recentSongs + catalog.songs).distinctBy { it.songKey }
  }
  val totalMinutes = remember(dailyListeningSeconds) {
    (dailyListeningSeconds.values.sum() / 60L).coerceAtLeast(0L)
  }
  val topArtists = remember(historyPool) {
    historyPool
      .groupingBy { it.resolvedArtist.ifBlank { "RhythmX Artist" } }
      .eachCount()
      .entries
      .sortedByDescending { it.value }
      .take(5)
  }
  val topTrack = historyPool.firstOrNull()
  val topGenres = remember(historyPool) {
    historyPool
      .groupingBy { song: SongDto ->
        song.mood?.takeIf { it.isNotBlank() } ?: song.language.ifBlank { "Trending" }
      }
      .eachCount()
      .entries
      .sortedByDescending { it.value }
      .take(5)
  }
  val estimatedAge = remember(totalMinutes, catalog.likedIds.size) {
    (18 + ((totalMinutes + catalog.likedIds.size * 7L) % 24L)).toInt()
  }

  var currentSlide by remember { mutableIntStateOf(0) }
  var isPaused by remember { mutableStateOf(false) }
  var dragOffsetY by remember { mutableFloatStateOf(0f) }
  var cardFlipped by remember { mutableStateOf(false) }
  var ageRevealed by remember { mutableStateOf(false) }
  var selectedGuess by remember { mutableStateOf<String?>(null) }

  val progress = remember { Animatable(0f) }
  LaunchedEffect(currentSlide, isPaused, reducedMotion) {
    if (reducedMotion || isPaused) return@LaunchedEffect
    progress.snapTo(0f)
    progress.animateTo(
      targetValue = 1f,
      animationSpec = tween(SLIDE_DURATION_MS.toInt(), easing = LinearEasing),
    )
    if (currentSlide < SLIDE_COUNT - 1) {
      currentSlide++
    }
  }

  val slideGradients = remember {
    listOf(
      listOf(Color(0xFF1E1B4B), Color(0xFF0E7490), Color(0xFF05070D)),
      listOf(Color(0xFF312E81), Color(0xFF0891B2), Color(0xFF090512)),
      listOf(Color(0xFF4C1D95), Color(0xFFBE185D), Color(0xFF07040C)),
      listOf(Color(0xFF0F172A), Color(0xFF0D9488), Color(0xFF04080C)),
      listOf(Color(0xFF1E3A8A), Color(0xFF6D28D9), Color(0xFF06040D)),
      listOf(Color(0xFF701A75), Color(0xFF0E7490), Color(0xFF05060B)),
      listOf(Color(0xFF0B1120), Color(0xFF155E75), Color(0xFF030508)),
    )
  }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .graphicsLayer { translationY = dragOffsetY.coerceAtLeast(0f) }
      .background(Brush.verticalGradient(slideGradients[currentSlide.coerceIn(0, slideGradients.lastIndex)]))
      .pointerInput(Unit) {
        detectVerticalDragGestures(
          onVerticalDrag = { _, dragAmount ->
            if (dragAmount > 0 || dragOffsetY > 0) {
              dragOffsetY = (dragOffsetY + dragAmount).coerceAtLeast(0f)
            }
          },
          onDragEnd = {
            if (dragOffsetY > 180f) onDismiss() else dragOffsetY = 0f
          },
          onDragCancel = { dragOffsetY = 0f },
        )
      },
  ) {
    // Left / right tap navigation zones behind interactive controls
    Row(modifier = Modifier.fillMaxSize()) {
      Box(
        modifier = Modifier
          .weight(0.36f)
          .fillMaxHeight()
          .clickable(interactionSource = null, indication = null) {
            if (currentSlide > 0) {
              currentSlide--
              scope.launch { progress.snapTo(0f) }
            }
          },
      )
      Box(
        modifier = Modifier
          .weight(0.28f)
          .fillMaxHeight()
          .clickable(interactionSource = null, indication = null) { isPaused = !isPaused },
      )
      Box(
        modifier = Modifier
          .weight(0.36f)
          .fillMaxHeight()
          .clickable(interactionSource = null, indication = null) {
            if (currentSlide < SLIDE_COUNT - 1) {
              currentSlide++
              scope.launch { progress.snapTo(0f) }
            } else {
              onDismiss()
            }
          },
      )
    }

    Column(
      modifier = Modifier
        .fillMaxSize()
        .statusBarsPadding()
        .navigationBarsPadding()
        .padding(horizontal = 20.dp, vertical = 14.dp),
      verticalArrangement = Arrangement.SpaceBetween,
    ) {
      // Segmented top progress bar + header
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          for (i in 0 until SLIDE_COUNT) {
            val fill = when {
              i < currentSlide -> 1f
              i == currentSlide -> if (reducedMotion) 1f else progress.value
              else -> 0f
            }
            Box(
              modifier = Modifier
                .weight(1f)
                .height(3.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.25f)),
            ) {
              Box(
                modifier = Modifier
                  .fillMaxHeight()
                  .fillMaxWidth(fill.coerceIn(0f, 1f))
                  .background(Color.White),
              )
            }
          }
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = Color(0xFF67E8F9), modifier = Modifier.size(18.dp))
            Text("RHYTHMX WRAPPED 2026", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
            if (isPaused) {
              Surface(shape = CircleShape, color = Color.White.copy(alpha = 0.16f)) {
                Text("PAUSED", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
              }
            }
          }
          IconButton(onClick = onDismiss) {
            Icon(Icons.Rounded.Close, contentDescription = "Close Wrapped", tint = Color.White)
          }
        }
      }

      // Main animated story slide
      AnimatedContent(
        targetState = currentSlide,
        transitionSpec = {
          if (reducedMotion) {
            fadeIn(tween(0)) togetherWith fadeOut(tween(0))
          } else {
            fadeIn(tween(300)) togetherWith fadeOut(tween(220))
          }
        },
        modifier = Modifier.weight(1f).fillMaxWidth(),
        label = "wrapped_slide",
      ) { slide ->
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          when (slide) {
            0 -> Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
              Text("YOUR YEAR\nIN SOUND", color = Color.White, fontSize = 40.sp, lineHeight = 44.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
              Text(
                "Tap sides to jump • Tap center to pause • Swipe down to close",
                color = Color.White.copy(alpha = 0.72f),
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
              )
            }

            1 -> Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
              Text("MINUTES LISTENED", color = Color(0xFF67E8F9), fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.8.sp)
              Text(
                if (totalMinutes > 0L) "$totalMinutes" else "${historyPool.size * 3}",
                color = Color.White,
                fontSize = 72.sp,
                fontWeight = FontWeight.Black,
              )
              Text(
                "Across ${historyPool.size} tracks · ${catalog.likedIds.size} liked · ${catalog.downloadedSongs.size} offline",
                color = Color.White.copy(alpha = 0.8f),
                fontSize = 14.sp,
                textAlign = TextAlign.Center,
              )
            }

            2 -> Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
              Text("TOP TRACK SPOTLIGHT", color = Color(0xFFF9A8D4), fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.8.sp)
              if (topTrack != null) {
                RhythmArtwork(
                  imageUrl = resolveUrl(topTrack.imageUrl),
                  title = topTrack.cleanTitle,
                  artistHint = topTrack.resolvedArtist,
                  accentColor = Color(0xFF67E8F9),
                  modifier = Modifier.size(210.dp).clip(RoundedCornerShape(24.dp)),
                )
                Text(topTrack.cleanTitle, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(topTrack.resolvedArtist, color = Color.White.copy(alpha = 0.78f), fontSize = 15.sp, fontWeight = FontWeight.Medium)
              } else {
                Text("Play songs to reveal your #1 anthem", color = Color.White.copy(alpha = 0.8f), fontSize = 16.sp, textAlign = TextAlign.Center)
              }
            }

            3 -> {
              val lead = topArtists.firstOrNull()
              Surface(
                shape = RoundedCornerShape(28.dp),
                color = Color.White.copy(alpha = 0.12f),
                border = BorderStroke(1.2.dp, Color.White.copy(alpha = 0.35f)),
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(horizontal = 8.dp)
                  .clip(RoundedCornerShape(28.dp))
                  .clickable { cardFlipped = !cardFlipped },
              ) {
                Column(
                  modifier = Modifier.padding(24.dp),
                  horizontalAlignment = Alignment.CenterHorizontally,
                  verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                  Text(if (cardFlipped) "TOP 5 ARTISTS" else "ARTIST TRADING CARD", color = Color(0xFF5EEAD4), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.8.sp)
                  if (!cardFlipped) {
                    Text(lead?.key ?: "RhythmX Artist", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
                    Text("${lead?.value ?: 1} plays logged in rotation", color = Color.White.copy(alpha = 0.78f), fontSize = 14.sp)
                    Surface(shape = CircleShape, color = Color.White.copy(alpha = 0.18f)) {
                      Text("Tap card to flip", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
                    }
                  } else {
                    topArtists.forEachIndexed { idx, entry ->
                      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${(idx + 1).toString().padStart(2, '0')}  ${entry.key}", style = nothingMonoStyle(13.sp, Color.White), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        Text("${entry.value}×", style = nothingMonoStyle(13.sp, Color(0xFF5EEAD4)))
                      }
                    }
                  }
                }
              }
            }

            4 -> Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
              Text("GENRE & VIBE MIX", color = Color(0xFFC4B5FD), fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.8.sp)
              Text("Tap a mood to sample", color = Color.White.copy(alpha = 0.74f), fontSize = 13.sp)
              FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                topGenres.forEach { (label, count) ->
                  Surface(
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.15f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.30f)),
                    modifier = Modifier.clip(CircleShape).clickable {
                      historyPool.firstOrNull { song ->
                        (song.mood?.equals(label, ignoreCase = true) == true) ||
                          song.language.equals(label, ignoreCase = true)
                      }?.let(onPlaySample)
                    },
                  ) {
                    Row(
                      modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                      Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                      Text("$label ($count)", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                  }
                }
              }
            }

            5 -> Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
              Text("LISTENING AGE", color = Color(0xFF67E8F9), fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.8.sp)
              if (!ageRevealed) {
                Text("Guess your musical age", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                  listOf("16–21", "22–28", "29–35", "36+").forEach { bucket ->
                    Surface(
                      shape = CircleShape,
                      color = if (selectedGuess == bucket) Color(0xFF06B6D4) else Color.White.copy(alpha = 0.14f),
                      border = BorderStroke(1.dp, Color.White.copy(alpha = 0.32f)),
                      modifier = Modifier.clip(CircleShape).clickable {
                        selectedGuess = bucket
                        ageRevealed = true
                      },
                    ) {
                      Text(bucket, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp))
                    }
                  }
                }
              } else {
                Text("$estimatedAge", color = Color.White, fontSize = 76.sp, fontWeight = FontWeight.Black)
                Text("You guessed $selectedGuess · Pure eclectic taste!", color = Color.White.copy(alpha = 0.82f), fontSize = 14.sp, textAlign = TextAlign.Center)
              }
            }

            else -> {
              // Listening Receipt Card + 9:16 Export Poster
              Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Box(
                  modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color(0xFFF6F5F0))
                    .border(1.dp, Color(0xFFD6D3CD), RoundedCornerShape(18.dp))
                    .padding(20.dp),
                ) {
                  Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                      "RHYTHMX RECEIPT · 2026",
                      color = Color.Black,
                      fontFamily = FontFamily.Monospace,
                      fontWeight = FontWeight.Black,
                      fontSize = 13.sp,
                      modifier = Modifier.fillMaxWidth(),
                      textAlign = TextAlign.Center,
                    )
                    Text("-------------------------------", color = Color(0xFF52525B), fontFamily = FontFamily.Monospace, fontSize = 11.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                    topArtists.take(4).forEachIndexed { idx, entry ->
                      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${(idx + 1).toString().padStart(2, '0')} ${entry.key.uppercase()}", style = nothingMonoStyle(11.sp, Color.Black), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        Text("${entry.value}:00", style = nothingMonoStyle(11.sp, Color.Black))
                      }
                    }
                    Text("-------------------------------", color = Color(0xFF52525B), fontFamily = FontFamily.Monospace, fontSize = 11.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                      Text("TOTAL MINUTES", style = nothingMonoStyle(12.sp, Color.Black).copy(fontWeight = FontWeight.Black))
                      Text("${if (totalMinutes > 0) totalMinutes else historyPool.size * 3}", style = nothingMonoStyle(12.sp, Color.Black).copy(fontWeight = FontWeight.Black))
                    }
                  }
                }
                Button(
                  onClick = {
                    scope.launch {
                      val res = withContext(Dispatchers.IO) {
                        exportWrappedSummaryPoster(
                          ctx = ctx,
                          minutes = if (totalMinutes > 0) totalMinutes else historyPool.size * 3L,
                          topTrack = topTrack?.cleanTitle ?: "Your Top Track",
                          topArtist = topArtists.firstOrNull()?.key ?: "Your Top Artist",
                          likedCount = catalog.likedIds.size,
                          age = estimatedAge,
                        )
                      }
                      res.onSuccess { file ->
                        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", file)
                        val intent = Intent(Intent.ACTION_SEND).apply {
                          type = "image/png"
                          putExtra(Intent.EXTRA_STREAM, uri)
                          putExtra(Intent.EXTRA_TEXT, "My RhythmX Wrapped 2026")
                          addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        ctx.startActivity(Intent.createChooser(intent, "Share Wrapped Poster"))
                      }.onFailure { onToast("Unable to export Wrapped poster") }
                    }
                  },
                  shape = CircleShape,
                  colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF0A090D)),
                  modifier = Modifier.fillMaxWidth().height(48.dp),
                ) {
                  Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                  Text("  Share 9:16 Summary Poster", fontWeight = FontWeight.Bold)
                }
              }
            }
          }
        }
      }

      Spacer(Modifier.height(8.dp))
    }
  }
}

private fun exportWrappedSummaryPoster(
  ctx: Context,
  minutes: Long,
  topTrack: String,
  topArtist: String,
  likedCount: Int,
  age: Int,
): Result<File> = runCatching {
  val w = 1080
  val h = 1920
  val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
  val canvas = AndroidCanvas(bmp)
  val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), 0xFF1E1B4B.toInt(), 0xFF0E7490.toInt(), Shader.TileMode.CLAMP)
  }
  canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bg)

  val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = AndroidColor.WHITE
    textAlign = Paint.Align.CENTER
    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
  }
  p.textSize = 46f
  canvas.drawText("RHYTHMX WRAPPED 2026", w / 2f, 240f, p)
  p.textSize = 180f
  canvas.drawText("$minutes", w / 2f, 580f, p)
  p.textSize = 42f
  p.color = AndroidColor.argb(210, 255, 255, 255)
  canvas.drawText("minutes listened", w / 2f, 650f, p)
  p.textSize = 54f
  p.color = AndroidColor.WHITE
  canvas.drawText("Top Track: ${topTrack.take(28)}", w / 2f, 980f, p)
  canvas.drawText("Top Artist: ${topArtist.take(28)}", w / 2f, 1080f, p)
  p.textSize = 44f
  p.color = 0xFF67E8F9.toInt()
  canvas.drawText("Liked: $likedCount · Listening Age: $age", w / 2f, 1240f, p)
  p.textSize = 36f
  p.color = AndroidColor.argb(160, 255, 255, 255)
  canvas.drawText("rhythm-x.vercel.app", w / 2f, 1740f, p)

  val dir = File(ctx.cacheDir, "shared_lyrics").apply { mkdirs() }
  val file = File(dir, "rhythmx_wrapped_${System.currentTimeMillis()}.png")
  file.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 95, it) }
  bmp.recycle()
  file
}
