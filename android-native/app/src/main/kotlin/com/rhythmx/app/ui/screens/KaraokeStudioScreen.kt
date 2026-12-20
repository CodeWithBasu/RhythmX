package com.rhythmx.app.ui.screens

import android.os.SystemClock
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rhythmx.app.audio.PlaybackService
import com.rhythmx.app.audio.ProgenitorReverbPreset
import com.rhythmx.app.audio.SpectrumAnd8DAudioProcessor
import com.rhythmx.app.model.SongDto
import com.rhythmx.app.ui.AudioSettingsSlice
import com.rhythmx.app.ui.LyricsInsightsSlice
import com.rhythmx.app.ui.PlaybackSlice
import com.rhythmx.app.ui.components.RhythmArtwork
import com.rhythmx.app.ui.components.formatTimeSec
import com.rhythmx.app.ui.components.nothingMonoStyle
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// Luxury Sing Studio Signature Palette: Imperial Obsidian + Champagne Gold + Royal Rose-Crimson + Electric Amethyst
private val KaraokeObsidian = Color(0xFF07030A)
private val KaraokeConsoleBg = Color(0xE8130916)
private val KaraokeGold = Color(0xFFF5C451)
private val KaraokeGoldBright = Color(0xFFFFE082)
private val KaraokeRose = Color(0xFFFF2E63)
private val KaraokeAmethyst = Color(0xFF9D4EDD)
private val KaraokeHairlineGold = Color(0x4DF5C451)

/**
 * Premium RhythmX Sing-Along Karaoke Studio:
 * - Real-time bass-preserving center-channel vocal reduction (tune only ↔ vocal guide)
 * - Giant bold teleprompter lyrics with smooth animated gold-to-rose highlight wipe
 * - Beat count-in dots before singing starts
 * - Live GPU gold-rose waveform ribbon locked to backing music FFT
 * - Luxury console with Vocal Cut slider, Bass Lock, Tempo pills, and Stage Reverb presets.
 */
@Composable
fun KaraokeStudioScreen(
  playback: PlaybackSlice,
  audioSettings: AudioSettingsSlice,
  lyricsInsights: LyricsInsightsSlice,
  positionMsFlow: StateFlow<Long>,
  durationMsFlow: StateFlow<Long>,
  resolveUrl: (String?) -> String,
  onTogglePlayPause: () -> Unit,
  onSkipPrevious: () -> Unit,
  onSkipNext: () -> Unit,
  onSeekToMs: (Long) -> Unit,
  onToggleVocalGuide: () -> Unit,
  onSetVocalCut: (Float) -> Unit,
  onToggleBassPreserve: () -> Unit,
  onSetPlaybackSpeed: (Float) -> Unit,
  onSetReverbPreset: (String) -> Unit,
  onAdjustLyricOffset: (Long) -> Unit,
  onResyncLyrics: () -> Unit,
  onJumpToBestPart: () -> Unit,
  onShareCard: (SongDto) -> Unit,
  onDismiss: () -> Unit,
) {
  val song = playback.currentSong
  val listState = rememberLazyListState()
  val inf = rememberInfiniteTransition(label = "karaoke_aura")
  val auraPhase by inf.animateFloat(
    initialValue = 0f,
    targetValue = (2f * PI).toFloat(),
    animationSpec = infiniteRepeatable(tween(7200, easing = LinearEasing), RepeatMode.Restart),
    label = "karaoke_aura_phase",
  )

  var sampledPosMs by remember { mutableLongStateOf(0L) }
  var sampledDurMs by remember { mutableLongStateOf(0L) }
  LaunchedEffect(positionMsFlow, durationMsFlow) {
    while (true) {
      sampledPosMs = positionMsFlow.value
      sampledDurMs = durationMsFlow.value
      delay(48L)
    }
  }

  val lyrics = lyricsInsights.lyrics
  val hasSynced = lyricsInsights.isSynced && lyrics.any { it.timeSec >= 0.0 }
  val effectiveSec = (sampledPosMs + lyricsInsights.lyricOffsetMs) / 1000.0
  val activeIdx = remember(effectiveSec, lyrics, hasSynced, lyricsInsights.activeLyricIndex) {
    if (!hasSynced) lyricsInsights.activeLyricIndex
    else lyrics.indexOfLast { it.timeSec >= 0.0 && it.timeSec <= effectiveSec }
  }

  LaunchedEffect(activeIdx, hasSynced) {
    if (hasSynced && activeIdx >= 0 && activeIdx < lyrics.size) {
      listState.animateScrollToItem(index = activeIdx, scrollOffset = -220)
    }
  }

  // Smooth lyric line fill ratio (0..1) for real karaoke word-sweep feel
  val lineFillProgress = remember(activeIdx, effectiveSec, lyrics, hasSynced) {
    if (!hasSynced || activeIdx < 0 || activeIdx >= lyrics.size) 0f
    else {
      val cur = lyrics[activeIdx].timeSec
      val next = lyrics.getOrNull(activeIdx + 1)?.timeSec ?: (cur + 4.0)
      val span = (next - cur).coerceIn(0.8, 12.0)
      ((effectiveSec - cur) / span).toFloat().coerceIn(0f, 1f)
    }
  }

  // Count-in indicator before first line or during long intro
  val firstLineSec = lyrics.firstOrNull { it.timeSec >= 0.0 }?.timeSec ?: -1.0
  val secondsToStart = if (hasSynced && activeIdx < 0 && firstLineSec > 0.0) {
    firstLineSec - effectiveSec
  } else {
    -1.0
  }

  val vocalCutPercent = if (playback.karaokeEnabled) (playback.karaokeVocalCut * 100).toInt() else 0

  Box(modifier = Modifier.fillMaxSize().background(KaraokeObsidian)) {
    // Dynamic bold luxury aurora backdrop
    Canvas(modifier = Modifier.fillMaxSize()) {
      drawRect(
        brush = Brush.verticalGradient(
          listOf(Color(0xFF19061C), Color(0xFF0B030F), KaraokeObsidian),
        ),
      )
      val r1 = Offset(
        x = size.width * (0.25f + 0.14f * cos(auraPhase)),
        y = size.height * (0.22f + 0.06f * sin(auraPhase)),
      )
      val r2 = Offset(
        x = size.width * (0.78f - 0.12f * sin(auraPhase)),
        y = size.height * (0.36f + 0.07f * cos(auraPhase)),
      )
      val r3 = Offset(
        x = size.width * (0.50f + 0.10f * sin(auraPhase * 1.4f)),
        y = size.height * 0.78f,
      )
      drawCircle(
        brush = Brush.radialGradient(listOf(KaraokeRose.copy(alpha = 0.34f), Color.Transparent), r1, size.width * 0.9f),
        radius = size.width * 0.9f,
        center = r1,
      )
      drawCircle(
        brush = Brush.radialGradient(listOf(KaraokeGold.copy(alpha = 0.24f), Color.Transparent), r2, size.width * 0.85f),
        radius = size.width * 0.85f,
        center = r2,
      )
      drawCircle(
        brush = Brush.radialGradient(listOf(KaraokeAmethyst.copy(alpha = 0.28f), Color.Transparent), r3, size.width * 0.95f),
        radius = size.width * 0.95f,
        center = r3,
      )
    }

    // Subtle tinted artwork bleed behind top stage
    if (song != null) {
      RhythmArtwork(
        imageUrl = resolveUrl(song.imageUrl),
        title = song.cleanTitle,
        artistHint = song.resolvedArtist,
        accentColor = KaraokeGold,
        modifier = Modifier
          .fillMaxSize()
          .graphicsLayer { alpha = 0.10f },
      )
    }

    Column(
      modifier = Modifier
        .fillMaxSize()
        .statusBarsPadding()
        .navigationBarsPadding()
        .padding(horizontal = 16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      // Top Luxury Studio Header
      Row(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Box(
          modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.08f))
            .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape)
            .clickable(onClick = onDismiss),
          contentAlignment = Alignment.Center,
        ) {
          Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Close Sing Studio", tint = Color.White)
        }

        // Bold Gold-Rose Studio Badge
        Row(
          modifier = Modifier
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.45f))
            .border(1.dp, Brush.horizontalGradient(listOf(KaraokeGold, KaraokeRose)), CircleShape)
            .padding(horizontal = 14.dp, vertical = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Icon(Icons.Rounded.Mic, contentDescription = null, tint = KaraokeGold, modifier = Modifier.size(14.dp))
          Text(
            "SING STUDIO",
            color = KaraokeGoldBright,
            fontSize = 11.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 1.6.sp,
          )
        }

        // Instant Vocal Cut <-> Guide Vocal Toggle
        Surface(
          shape = CircleShape,
          color = if (playback.karaokeEnabled) KaraokeRose.copy(alpha = 0.24f) else KaraokeGold.copy(alpha = 0.22f),
          border = BorderStroke(1.dp, if (playback.karaokeEnabled) KaraokeRose else KaraokeGold),
          modifier = Modifier.clip(CircleShape).clickable(onClick = onToggleVocalGuide),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Icon(
              imageVector = if (playback.karaokeEnabled) Icons.Rounded.GraphicEq else Icons.Rounded.VolumeUp,
              contentDescription = null,
              tint = if (playback.karaokeEnabled) KaraokeRose else KaraokeGoldBright,
              modifier = Modifier.size(14.dp),
            )
            Text(
              if (playback.karaokeEnabled) "TUNE" else "GUIDE",
              color = Color.White,
              fontSize = 10.sp,
              fontWeight = FontWeight.ExtraBold,
              letterSpacing = 0.8.sp,
            )
          }
        }
      }

      // Active Song Strip + Artwork + Timing / Best Part Quick Bar
      if (song != null) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Color.White.copy(alpha = 0.06f))
            .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(18.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          RhythmArtwork(
            imageUrl = resolveUrl(song.imageUrl),
            title = song.cleanTitle,
            artistHint = song.resolvedArtist,
            accentColor = KaraokeGold,
            decodeSizePx = 160,
            modifier = Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)),
          )
          Column(modifier = Modifier.weight(1f)) {
            Text(song.cleanTitle, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(song.resolvedArtist, color = KaraokeGoldBright.copy(alpha = 0.82f), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
          }
          Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf("-0.5s" to { onAdjustLyricOffset(-500L) }, "Sync" to onResyncLyrics, "+0.5s" to { onAdjustLyricOffset(500L) }).forEach { (lbl, fn) ->
              Box(
                modifier = Modifier
                  .clip(CircleShape)
                  .background(Color.White.copy(alpha = 0.08f))
                  .clickable(onClick = fn)
                  .padding(horizontal = 8.dp, vertical = 5.dp),
              ) {
                Text(lbl, color = Color.White.copy(alpha = 0.86f), fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
              }
            }
          }
        }
      }

      // Count-In Dots when waiting for first lyric line
      if (secondsToStart in 0.0..6.0) {
        val litCount = when {
          secondsToStart <= 0.8 -> 4
          secondsToStart <= 1.8 -> 3
          secondsToStart <= 2.9 -> 2
          else -> 1
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.Center,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text("GET READY  ", color = KaraokeGoldBright, fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 1.6.sp)
          for (d in 1..4) {
            Box(
              modifier = Modifier
                .padding(horizontal = 4.dp)
                .size(if (d <= litCount) 10.dp else 7.dp)
                .clip(CircleShape)
                .background(if (d <= litCount) KaraokeGold else Color.White.copy(alpha = 0.22f)),
            )
          }
        }
      }

      // Hero Karaoke Teleprompter Lyrics Stage
      Box(
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth(),
        contentAlignment = Alignment.Center,
      ) {
        when {
          lyricsInsights.isLoadingLyrics -> Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            CircularProgressIndicator(color = KaraokeGold, strokeWidth = 2.5.dp)
            Text("Preparing synced sing-along lyrics…", color = Color.White.copy(alpha = 0.72f), fontSize = 13.sp)
          }

          lyrics.isEmpty() -> Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(24.dp))
              .background(Color.White.copy(alpha = 0.05f))
              .border(1.dp, KaraokeHairlineGold, RoundedCornerShape(24.dp))
              .padding(24.dp),
          ) {
            Icon(Icons.Rounded.Mic, contentDescription = null, tint = KaraokeGold, modifier = Modifier.size(40.dp))
            Text("Instrumental Tune Ready!", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
            Text(
              "Vocals are reduced live so you can hum or sing freely. No synced lyrics were found for this track yet.",
              color = Color.White.copy(alpha = 0.68f),
              fontSize = 13.sp,
              textAlign = TextAlign.Center,
            )
          }

          else -> LazyColumn(
            state = listState,
            contentPadding = PaddingValues(top = 64.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
            modifier = Modifier.fillMaxSize(),
          ) {
            itemsIndexed(
              items = lyrics,
              key = { idx, line -> "${idx}_${line.timeSec}_${line.text.hashCode()}" },
            ) { idx, line ->
              val isCurrent = hasSynced && idx == activeIdx
              val isPast = hasSynced && activeIdx >= 0 && idx < activeIdx
              val targetAlpha = when {
                !hasSynced -> 0.88f
                isCurrent -> 1f
                isPast -> 0.24f
                idx == activeIdx + 1 -> 0.56f
                else -> 0.34f
              }
              Box(
                modifier = Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(14.dp))
                  .clickable(enabled = hasSynced && line.timeSec >= 0.0) {
                    val ms = ((line.timeSec * 1000.0).toLong() - lyricsInsights.lyricOffsetMs).coerceAtLeast(0L)
                    onSeekToMs(ms)
                  }
                  .padding(vertical = 4.dp, horizontal = 8.dp),
              ) {
                if (isCurrent) {
                  // Smooth animated gold-to-rose karaoke fill wipe over bold white text
                  Text(
                    text = line.text,
                    color = Color.White,
                    fontSize = 29.sp,
                    lineHeight = 36.sp,
                    fontWeight = FontWeight.Black,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                      .fillMaxWidth()
                      .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                      .drawWithContent {
                        drawContent()
                        val wipeW = (size.width * lineFillProgress).coerceIn(0f, size.width)
                        drawRect(
                          brush = Brush.horizontalGradient(listOf(KaraokeGoldBright, KaraokeGold, KaraokeRose)),
                          size = Size(wipeW, size.height),
                          blendMode = BlendMode.SrcAtop,
                        )
                      },
                  )
                } else {
                  Text(
                    text = line.text,
                    color = Color.White.copy(alpha = targetAlpha),
                    fontSize = if (hasSynced && idx == activeIdx + 1) 21.sp else 18.sp,
                    lineHeight = 27.sp,
                    fontWeight = if (hasSynced && idx == activeIdx + 1) FontWeight.Bold else FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                  )
                }
              }
            }
          }
        }
      }

      // Live Reactive Gold-Rose Backing Visualizer Ribbon
      KaraokeReactiveRibbon(
        isPlaying = playback.isPlaying,
        modifier = Modifier.fillMaxWidth().height(34.dp),
      )

      // Bottom Luxury Studio Console
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(bottom = 10.dp)
          .clip(RoundedCornerShape(28.dp))
          .background(KaraokeConsoleBg)
          .border(1.dp, Brush.linearGradient(listOf(KaraokeGold.copy(alpha = 0.55f), KaraokeRose.copy(alpha = 0.45f))), RoundedCornerShape(28.dp))
          .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        // Vocal Removal % Slider + Bass Anchor toggle
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("VOCAL CUT", color = KaraokeGoldBright, fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 1.2.sp)
            Surface(shape = CircleShape, color = if (vocalCutPercent > 0) KaraokeRose.copy(alpha = 0.25f) else Color.White.copy(alpha = 0.1f)) {
              Text("$vocalCutPercent%", color = Color.White, style = nothingMonoStyle(10.sp, Color.White), modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp))
            }
          }
          Surface(
            shape = CircleShape,
            color = if (playback.karaokeBassPreserve) KaraokeGold.copy(alpha = 0.20f) else Color.White.copy(alpha = 0.08f),
            border = BorderStroke(0.8.dp, if (playback.karaokeBassPreserve) KaraokeGold else Color.White.copy(alpha = 0.2f)),
            modifier = Modifier.clip(CircleShape).clickable(onClick = onToggleBassPreserve),
          ) {
            Text(
              if (playback.karaokeBassPreserve) "Bass Lock ON" else "Bass Lock OFF",
              color = if (playback.karaokeBassPreserve) KaraokeGoldBright else Color.White.copy(alpha = 0.65f),
              fontSize = 10.sp,
              fontWeight = FontWeight.Bold,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            )
          }
        }

        Slider(
          value = if (playback.karaokeEnabled) playback.karaokeVocalCut else 0f,
          onValueChange = onSetVocalCut,
          valueRange = 0f..1f,
          colors = SliderDefaults.colors(
            thumbColor = KaraokeGoldBright,
            activeTrackColor = KaraokeRose,
            inactiveTrackColor = Color.White.copy(alpha = 0.18f),
          ),
          modifier = Modifier.height(22.dp),
        )

        // Tempo + Stage Reverb quick row
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            listOf(0.85f to "0.85×", 1.0f to "1×", 1.1f to "1.1×").forEach { (spd, lbl) ->
              val sel = kotlin.math.abs(playback.playbackSpeed - spd) < 0.04f
              Box(
                modifier = Modifier
                  .clip(CircleShape)
                  .background(if (sel) KaraokeGold else Color.White.copy(alpha = 0.09f))
                  .clickable { onSetPlaybackSpeed(spd) }
                  .padding(horizontal = 9.dp, vertical = 5.dp),
              ) {
                Text(lbl, color = if (sel) Color(0xFF14070B) else Color.White.copy(alpha = 0.85f), fontSize = 10.sp, fontWeight = FontWeight.Bold)
              }
            }
          }

          Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            listOf(
              ProgenitorReverbPreset.OFF.name to "Dry",
              ProgenitorReverbPreset.STUDIO.name to "Studio",
              ProgenitorReverbPreset.HALL.name to "Hall",
              ProgenitorReverbPreset.ARENA.name to "Arena",
            ).forEach { (preset, lbl) ->
              val sel = audioSettings.reverbPreset == preset
              Box(
                modifier = Modifier
                  .clip(CircleShape)
                  .background(if (sel) KaraokeRose else Color.White.copy(alpha = 0.09f))
                  .clickable { onSetReverbPreset(preset) }
                  .padding(horizontal = 8.dp, vertical = 5.dp),
              ) {
                Text(lbl, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
              }
            }
          }
        }

        // Thin Gold-to-Rose Progress Seekbar
        val progress = if (sampledDurMs > 0L) (sampledPosMs.toFloat() / sampledDurMs.toFloat()).coerceIn(0f, 1f) else 0f
        var dragRatio by remember { mutableFloatStateOf(-1f) }
        val shownRatio = if (dragRatio >= 0f) dragRatio else progress
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .height(20.dp)
            .pointerInput(sampledDurMs) {
              detectTapGestures { offset ->
                if (sampledDurMs > 0L) {
                  val r = (offset.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                  onSeekToMs((r * sampledDurMs).toLong())
                }
              }
            }
            .pointerInput(sampledDurMs) {
              detectHorizontalDragGestures(
                onHorizontalDrag = { change, _ ->
                  change.consume()
                  val r = (change.position.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                  dragRatio = r
                },
                onDragEnd = {
                  if (dragRatio >= 0f && sampledDurMs > 0L) {
                    onSeekToMs((dragRatio * sampledDurMs).toLong())
                  }
                  dragRatio = -1f
                },
                onDragCancel = { dragRatio = -1f },
              )
            },
          contentAlignment = Alignment.Center,
        ) {
          Canvas(modifier = Modifier.fillMaxWidth().height(12.dp)) {
            val cy = size.height / 2f
            val tx = shownRatio * size.width
            drawLine(Color.White.copy(alpha = 0.22f), Offset(0f, cy), Offset(size.width, cy), 3.dp.toPx(), StrokeCap.Round)
            drawLine(
              brush = Brush.horizontalGradient(listOf(KaraokeGold, KaraokeRose)),
              start = Offset(0f, cy),
              end = Offset(tx, cy),
              strokeWidth = 3.dp.toPx(),
              cap = StrokeCap.Round,
            )
            drawCircle(KaraokeGoldBright, radius = 6.dp.toPx(), center = Offset(tx, cy))
          }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
          Text(formatTimeSec(sampledPosMs / 1000L), style = nothingMonoStyle(10.sp, Color.White.copy(alpha = 0.7f)))
          Text("Best on stereo tracks", color = Color.White.copy(alpha = 0.42f), fontSize = 9.sp)
          Text(formatTimeSec(sampledDurMs / 1000L), style = nothingMonoStyle(10.sp, Color.White.copy(alpha = 0.7f)))
        }

        // Transport Controls: Best Part | Prev | Giant Gold-Rose Play/Pause | Next | Share Card
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceEvenly,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          IconButton(onClick = onJumpToBestPart) {
            Icon(Icons.Rounded.AutoAwesome, contentDescription = "Jump to Best Part", tint = KaraokeGoldBright, modifier = Modifier.size(22.dp))
          }
          IconButton(onClick = onSkipPrevious) {
            Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", tint = Color.White, modifier = Modifier.size(30.dp))
          }
          Box(
            modifier = Modifier
              .size(62.dp)
              .clip(CircleShape)
              .background(Brush.linearGradient(listOf(KaraokeGold, KaraokeRose)))
              .clickable(onClick = onTogglePlayPause),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = if (playback.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
              contentDescription = if (playback.isPlaying) "Pause" else "Play",
              tint = Color(0xFF14060A),
              modifier = Modifier.size(34.dp),
            )
          }
          IconButton(onClick = onSkipNext) {
            Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = Color.White, modifier = Modifier.size(30.dp))
          }
          IconButton(onClick = { if (song != null) onShareCard(song) }) {
            Icon(Icons.Rounded.Share, contentDescription = "Share Card", tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(21.dp))
          }
        }
      }
    }
  }
}

@Composable
private fun KaraokeReactiveRibbon(
  isPlaying: Boolean,
  modifier: Modifier = Modifier,
) {
  val barsCount = 32
  val display = remember { FloatArray(barsCount) { 0.08f } }
  val fftScratch = remember { FloatArray(SpectrumAnd8DAudioProcessor.BAND_COUNT) }
  var frameTick by remember { mutableLongStateOf(0L) }

  LaunchedEffect(isPlaying) {
    while (true) {
      withFrameNanos {
        val hasAudio = if (isPlaying) {
          PlaybackService.audioProcessor.readTargetBandsAt(SystemClock.elapsedRealtimeNanos(), fftScratch)
        } else {
          false
        }
        for (i in 0 until barsCount) {
          val target = if (hasAudio) {
            val src = (i * 2).coerceIn(0, SpectrumAnd8DAudioProcessor.BAND_COUNT - 1)
            fftScratch[src].coerceIn(0.06f, 1f)
          } else {
            0.06f
          }
          display[i] = display[i] + (target - display[i]) * if (target > display[i]) 0.45f else 0.16f
        }
        frameTick++
      }
    }
  }

  Canvas(modifier = modifier) {
    @Suppress("UNUSED_EXPRESSION") frameTick
    val w = size.width
    val h = size.height
    val barW = (w / barsCount) * 0.56f
    val gap = (w - barsCount * barW) / (barsCount - 1).coerceAtLeast(1)
    val brush = Brush.horizontalGradient(listOf(KaraokeAmethyst, KaraokeRose, KaraokeGold, KaraokeRose, KaraokeAmethyst))
    for (i in 0 until barsCount) {
      val bh = (h * display[i]).coerceAtLeast(3.dp.toPx())
      val x = i * (barW + gap)
      drawRoundRect(
        brush = brush,
        topLeft = Offset(x, (h - bh) / 2f),
        size = Size(barW, bh),
        cornerRadius = CornerRadius(barW / 2f, barW / 2f),
      )
    }
  }
}
