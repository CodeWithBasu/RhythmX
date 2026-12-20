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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.rhythmx.app.ui.KaraokeMode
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

// Couture Obsidian & 24K Champagne Gold Palette
private val StudioObsidian = Color(0xFF050208)
private val StudioWineCard = Color(0xEA120810)
private val StudioGold = Color(0xFFE8C56E)
private val StudioIvoryGold = Color(0xFFFBF0C9)
private val StudioRose = Color(0xFFE11D48)
private val StudioPlum = Color(0xFF4C1D3D)
private val StudioHairline = Color(0x3DE8C56E)

/**
 * RhythmX Couture Sing Studio:
 * - 3-way instant audio mode (`Tune Only` 100% center-vocal cut · `Guide` light vocals · `No Audio` silent lyrics)
 * - Soft top/bottom vignette teleprompter with animated Champagne Gold → Velvet Rose lyric fill wipe
 * - Subtle 4-dot count-in indicator, live GPU harmonic waveform ribbon, and refined studio console deck.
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
  onSetKaraokeMode: (KaraokeMode) -> Unit,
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
  val inf = rememberInfiniteTransition(label = "couture_aura")
  val auraPhase by inf.animateFloat(
    initialValue = 0f,
    targetValue = (2f * PI).toFloat(),
    animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Restart),
    label = "couture_aura_phase",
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
      listState.animateScrollToItem(index = activeIdx, scrollOffset = -200)
    }
  }

  val lineFill = remember(activeIdx, effectiveSec, lyrics, hasSynced) {
    if (!hasSynced || activeIdx < 0 || activeIdx >= lyrics.size) 0f
    else {
      val cur = lyrics[activeIdx].timeSec
      val next = lyrics.getOrNull(activeIdx + 1)?.timeSec ?: (cur + 4.0)
      ((effectiveSec - cur) / (next - cur).coerceIn(0.8, 12.0)).toFloat().coerceIn(0f, 1f)
    }
  }

  val firstLineSec = lyrics.firstOrNull { it.timeSec >= 0.0 }?.timeSec ?: -1.0
  val secondsToStart = if (hasSynced && activeIdx < 0 && firstLineSec > 0.0) firstLineSec - effectiveSec else -1.0
  val displayedCutPercent = when (playback.karaokeMode) {
    KaraokeMode.MUTE -> 100
    else -> if (playback.karaokeEnabled) (playback.karaokeVocalCut * 100).toInt() else 0
  }

  Box(modifier = Modifier.fillMaxSize().background(StudioObsidian)) {
    // Soft Velvet Obsidian + Champagne Gold Ambient Depth
    Canvas(modifier = Modifier.fillMaxSize()) {
      drawRect(
        brush = Brush.verticalGradient(
          listOf(Color(0xFF1A0814), Color(0xFF0A030B), StudioObsidian),
        ),
      )
      val c1 = Offset(size.width * (0.22f + 0.12f * cos(auraPhase)), size.height * 0.18f)
      val c2 = Offset(size.width * (0.82f - 0.10f * sin(auraPhase)), size.height * 0.42f)
      val c3 = Offset(size.width * 0.50f, size.height * (0.82f + 0.04f * cos(auraPhase)))
      drawCircle(Brush.radialGradient(listOf(StudioRose.copy(alpha = 0.24f), Color.Transparent), c1, size.width * 0.9f), size.width * 0.9f, c1)
      drawCircle(Brush.radialGradient(listOf(StudioGold.copy(alpha = 0.16f), Color.Transparent), c2, size.width * 0.8f), size.width * 0.8f, c2)
      drawCircle(Brush.radialGradient(listOf(StudioPlum.copy(alpha = 0.38f), Color.Transparent), c3, size.width * 0.95f), size.width * 0.95f, c3)
    }

    if (song != null) {
      RhythmArtwork(
        imageUrl = resolveUrl(song.imageUrl),
        title = song.cleanTitle,
        artistHint = song.resolvedArtist,
        accentColor = StudioGold,
        modifier = Modifier.fillMaxSize().graphicsLayer { alpha = 0.08f },
      )
    }

    Column(
      modifier = Modifier
        .fillMaxSize()
        .statusBarsPadding()
        .navigationBarsPadding()
        .padding(horizontal = 18.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      // Minimal Luxury Header
      Row(
        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Box(
          modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.06f))
            .border(0.75.dp, Color.White.copy(alpha = 0.16f), CircleShape)
            .clickable(onClick = onDismiss),
          contentAlignment = Alignment.Center,
        ) {
          Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Close Sing Studio", tint = StudioIvoryGold)
        }

        Row(
          modifier = Modifier
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.42f))
            .border(0.8.dp, StudioHairline, CircleShape)
            .padding(horizontal = 14.dp, vertical = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Icon(Icons.Rounded.Mic, contentDescription = null, tint = StudioGold, modifier = Modifier.size(13.dp))
          Text("RHYTHMX · SING", color = StudioIvoryGold, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 2.sp)
        }

        Box(
          modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.06f))
            .border(0.75.dp, Color.White.copy(alpha = 0.16f), CircleShape)
            .clickable { if (song != null) onShareCard(song) },
          contentAlignment = Alignment.Center,
        ) {
          Icon(Icons.Rounded.Share, contentDescription = "Share Card", tint = StudioIvoryGold, modifier = Modifier.size(17.dp))
        }
      }

      // 3-Way Audio Mode Segmented Pill: TUNE ONLY | GUIDE | NO AUDIO
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .clip(CircleShape)
          .background(Color.White.copy(alpha = 0.06f))
          .border(0.75.dp, StudioHairline, CircleShape)
          .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        val options = listOf(
          Triple(KaraokeMode.TUNE, "Tune Only", Icons.Rounded.GraphicEq),
          Triple(KaraokeMode.GUIDE, "Guide", Icons.AutoMirrored.Rounded.VolumeUp),
          Triple(KaraokeMode.MUTE, "No Audio", Icons.AutoMirrored.Rounded.VolumeOff),
        )
        options.forEach { (mode, label, icon) ->
          val active = playback.karaokeMode == mode
          Box(
            modifier = Modifier
              .weight(1f)
              .clip(CircleShape)
              .background(
                if (active) Brush.horizontalGradient(listOf(StudioGold, Color(0xFFD4A24B)))
                else Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent)),
              )
              .clickable { onSetKaraokeMode(mode) }
              .padding(vertical = 8.dp),
            contentAlignment = Alignment.Center,
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
              Icon(icon, contentDescription = null, tint = if (active) Color(0xFF14070B) else StudioIvoryGold.copy(alpha = 0.72f), modifier = Modifier.size(14.dp))
              Text(
                label,
                color = if (active) Color(0xFF14070B) else StudioIvoryGold.copy(alpha = 0.78f),
                fontSize = 11.sp,
                fontWeight = if (active) FontWeight.Black else FontWeight.SemiBold,
              )
            }
          }
        }
      }

      // Elevated Song Plaque + Compact Timing Nudge
      if (song != null) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Color.White.copy(alpha = 0.04f))
            .border(0.75.dp, Color.White.copy(alpha = 0.09f), RoundedCornerShape(20.dp))
            .padding(horizontal = 12.dp, vertical = 9.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Box(
            modifier = Modifier
              .size(44.dp)
              .clip(RoundedCornerShape(12.dp))
              .border(0.8.dp, StudioHairline, RoundedCornerShape(12.dp)),
          ) {
            RhythmArtwork(
              imageUrl = resolveUrl(song.imageUrl),
              title = song.cleanTitle,
              artistHint = song.resolvedArtist,
              accentColor = StudioGold,
              decodeSizePx = 160,
              modifier = Modifier.fillMaxSize(),
            )
          }
          Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(song.cleanTitle, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(song.resolvedArtist, color = StudioGold.copy(alpha = 0.85f), fontSize = 11.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
          }
          Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf("-0.5" to { onAdjustLyricOffset(-500L) }, "Sync" to onResyncLyrics, "+0.5" to { onAdjustLyricOffset(500L) }).forEach { (lbl, fn) ->
              Box(
                modifier = Modifier
                  .clip(CircleShape)
                  .background(Color.White.copy(alpha = 0.07f))
                  .clickable(onClick = fn)
                  .padding(horizontal = 8.dp, vertical = 5.dp),
              ) {
                Text(lbl, color = StudioIvoryGold.copy(alpha = 0.88f), fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
              }
            }
          }
        }
      }

      // 4-Dot Champagne Beat Count-In
      if (secondsToStart in 0.0..6.0) {
        val lit = when {
          secondsToStart <= 0.8 -> 4
          secondsToStart <= 1.8 -> 3
          secondsToStart <= 3.0 -> 2
          else -> 1
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.Center,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text("BEGIN IN  ", color = StudioGold, fontSize = 9.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
          for (d in 1..4) {
            Box(
              modifier = Modifier
                .padding(horizontal = 4.dp)
                .size(if (d <= lit) 9.dp else 6.dp)
                .clip(CircleShape)
                .background(if (d <= lit) StudioIvoryGold else Color.White.copy(alpha = 0.18f)),
            )
          }
        }
      }

      // Cinema Teleprompter Stage with Top/Bottom Fade Masks
      Box(
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth(),
        contentAlignment = Alignment.Center,
      ) {
        when {
          lyricsInsights.isLoadingLyrics -> Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            CircularProgressIndicator(color = StudioGold, strokeWidth = 2.dp)
            Text("Curating synced lyrics…", color = StudioIvoryGold.copy(alpha = 0.72f), fontSize = 13.sp)
          }

          lyrics.isEmpty() -> Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(26.dp))
              .background(Color.White.copy(alpha = 0.04f))
              .border(0.75.dp, StudioHairline, RoundedCornerShape(26.dp))
              .padding(26.dp),
          ) {
            Icon(Icons.Rounded.Mic, contentDescription = null, tint = StudioGold, modifier = Modifier.size(34.dp))
            Text(
              if (playback.karaokeMode == KaraokeMode.MUTE) "Silent Stage Ready" else "Instrumental Tune Active",
              color = StudioIvoryGold,
              fontSize = 19.sp,
              fontWeight = FontWeight.Bold,
            )
            Text(
              "No synced lyrics are available for this track yet. Sing freely or switch tracks.",
              color = Color.White.copy(alpha = 0.62f),
              fontSize = 12.sp,
              textAlign = TextAlign.Center,
            )
          }

          else -> Box(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
              state = listState,
              contentPadding = PaddingValues(top = 60.dp, bottom = 92.dp),
              verticalArrangement = Arrangement.spacedBy(20.dp),
              modifier = Modifier.fillMaxSize(),
            ) {
              itemsIndexed(
                items = lyrics,
                key = { idx, line -> "${idx}_${line.timeSec}_${line.text.hashCode()}" },
              ) { idx, line ->
                val isCurrent = hasSynced && idx == activeIdx
                val isPast = hasSynced && activeIdx >= 0 && idx < activeIdx
                val alpha = when {
                  !hasSynced -> 0.88f
                  isCurrent -> 1f
                  isPast -> 0.20f
                  idx == activeIdx + 1 -> 0.54f
                  else -> 0.30f
                }
                Box(
                  modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(enabled = hasSynced && line.timeSec >= 0.0) {
                      val ms = ((line.timeSec * 1000.0).toLong() - lyricsInsights.lyricOffsetMs).coerceAtLeast(0L)
                      onSeekToMs(ms)
                    }
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                ) {
                  if (isCurrent) {
                    Text(
                      text = line.text,
                      color = Color.White,
                      fontSize = 31.sp,
                      lineHeight = 39.sp,
                      fontWeight = FontWeight.Black,
                      textAlign = TextAlign.Center,
                      modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                        .drawWithContent {
                          drawContent()
                          val wipeW = (size.width * lineFill).coerceIn(0f, size.width)
                          drawRect(
                            brush = Brush.horizontalGradient(listOf(StudioIvoryGold, StudioGold, StudioRose)),
                            size = Size(wipeW, size.height),
                            blendMode = BlendMode.SrcAtop,
                          )
                        },
                    )
                  } else {
                    Text(
                      text = line.text,
                      color = Color.White.copy(alpha = alpha),
                      fontSize = if (hasSynced && idx == activeIdx + 1) 21.sp else 18.sp,
                      lineHeight = 27.sp,
                      fontWeight = if (hasSynced && idx == activeIdx + 1) FontWeight.Bold else FontWeight.Medium,
                      textAlign = TextAlign.Center,
                      modifier = Modifier.fillMaxWidth(),
                    )
                  }
                }
              }
            }

            // Soft vignette fades top & bottom for cinema legibility
            Box(
              modifier = Modifier
                .fillMaxWidth()
                .height(38.dp)
                .align(Alignment.TopCenter)
                .background(Brush.verticalGradient(listOf(StudioObsidian.copy(alpha = 0.72f), Color.Transparent))),
            )
            Box(
              modifier = Modifier
                .fillMaxWidth()
                .height(42.dp)
                .align(Alignment.BottomCenter)
                .background(Brush.verticalGradient(listOf(Color.Transparent, StudioObsidian.copy(alpha = 0.76f)))),
            )
          }
        }
      }

      // Slim Gold Harmonic Ribbon
      CoutureWaveformRibbon(
        isPlaying = playback.isPlaying && playback.karaokeMode != KaraokeMode.MUTE,
        modifier = Modifier.fillMaxWidth().height(26.dp),
      )

      // Luxury Obsidian Studio Console Deck
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(bottom = 10.dp)
          .clip(RoundedCornerShape(30.dp))
          .background(StudioWineCard)
          .border(0.85.dp, Brush.linearGradient(listOf(StudioGold.copy(alpha = 0.6f), StudioRose.copy(alpha = 0.35f))), RoundedCornerShape(30.dp))
          .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
              if (playback.karaokeMode == KaraokeMode.MUTE) "SONG MUTED" else "VOCAL CUT",
              color = StudioGold,
              fontSize = 10.sp,
              fontWeight = FontWeight.Black,
              letterSpacing = 1.6.sp,
            )
            Surface(shape = CircleShape, color = Color.White.copy(alpha = 0.08f)) {
              Text("$displayedCutPercent%", style = nothingMonoStyle(10.sp, StudioIvoryGold), modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
            }
          }
          Surface(
            shape = CircleShape,
            color = if (playback.karaokeBassPreserve) StudioGold.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.05f),
            border = BorderStroke(0.75.dp, if (playback.karaokeBassPreserve) StudioGold.copy(alpha = 0.8f) else Color.White.copy(alpha = 0.18f)),
            modifier = Modifier.clip(CircleShape).clickable(onClick = onToggleBassPreserve),
          ) {
            Text(
              if (playback.karaokeBassPreserve) "Bass Lock ON" else "Bass Lock OFF",
              color = if (playback.karaokeBassPreserve) StudioIvoryGold else Color.White.copy(alpha = 0.6f),
              fontSize = 10.sp,
              fontWeight = FontWeight.Bold,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            )
          }
        }

        Slider(
          value = if (playback.karaokeMode == KaraokeMode.MUTE) 1f else if (playback.karaokeEnabled) playback.karaokeVocalCut else 0f,
          onValueChange = onSetVocalCut,
          valueRange = 0f..1f,
          colors = SliderDefaults.colors(
            thumbColor = StudioIvoryGold,
            activeTrackColor = StudioGold,
            inactiveTrackColor = Color.White.copy(alpha = 0.14f),
          ),
          modifier = Modifier.height(20.dp),
        )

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
                  .background(if (sel) StudioIvoryGold else Color.White.copy(alpha = 0.07f))
                  .clickable { onSetPlaybackSpeed(spd) }
                  .padding(horizontal = 9.dp, vertical = 5.dp),
              ) {
                Text(lbl, color = if (sel) Color(0xFF14070B) else Color.White.copy(alpha = 0.8f), fontSize = 10.sp, fontWeight = FontWeight.Bold)
              }
            }
          }
          Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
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
                  .background(if (sel) StudioRose else Color.White.copy(alpha = 0.07f))
                  .clickable { onSetReverbPreset(preset) }
                  .padding(horizontal = 8.dp, vertical = 5.dp),
              ) {
                Text(lbl, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
              }
            }
          }
        }

        // Ultra-Thin Champagne Progress Track
        val progress = if (sampledDurMs > 0L) (sampledPosMs.toFloat() / sampledDurMs.toFloat()).coerceIn(0f, 1f) else 0f
        var dragRatio by remember { mutableFloatStateOf(-1f) }
        val shown = if (dragRatio >= 0f) dragRatio else progress
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .height(18.dp)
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
                  dragRatio = (change.position.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                },
                onDragEnd = {
                  if (dragRatio >= 0f && sampledDurMs > 0L) onSeekToMs((dragRatio * sampledDurMs).toLong())
                  dragRatio = -1f
                },
                onDragCancel = { dragRatio = -1f },
              )
            },
          contentAlignment = Alignment.Center,
        ) {
          Canvas(modifier = Modifier.fillMaxWidth().height(10.dp)) {
            val cy = size.height / 2f
            val tx = shown * size.width
            drawLine(Color.White.copy(alpha = 0.16f), Offset(0f, cy), Offset(size.width, cy), 2.5.dp.toPx(), StrokeCap.Round)
            drawLine(
              Brush.horizontalGradient(listOf(StudioIvoryGold, StudioGold, StudioRose)),
              Offset(0f, cy),
              Offset(tx, cy),
              2.5.dp.toPx(),
              StrokeCap.Round,
            )
            drawCircle(StudioIvoryGold, radius = 5.dp.toPx(), center = Offset(tx, cy))
          }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
          Text(formatTimeSec(sampledPosMs / 1000L), style = nothingMonoStyle(10.sp, StudioIvoryGold.copy(alpha = 0.7f)))
          Text(
            if (playback.karaokeMode == KaraokeMode.MUTE) "Silent teleprompter" else "Stereo vocal isolation",
            color = Color.White.copy(alpha = 0.42f),
            fontSize = 9.sp,
          )
          Text(formatTimeSec(sampledDurMs / 1000L), style = nothingMonoStyle(10.sp, StudioIvoryGold.copy(alpha = 0.7f)))
        }

        // Sculpted Transport Row
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceEvenly,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          IconButton(onClick = onJumpToBestPart) {
            Icon(Icons.Rounded.AutoAwesome, contentDescription = "Best Part", tint = StudioGold, modifier = Modifier.size(22.dp))
          }
          IconButton(onClick = onSkipPrevious) {
            Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", tint = StudioIvoryGold, modifier = Modifier.size(30.dp))
          }
          Box(
            modifier = Modifier
              .size(64.dp)
              .clip(CircleShape)
              .background(Brush.linearGradient(listOf(StudioIvoryGold, StudioGold)))
              .border(1.5.dp, StudioRose.copy(alpha = 0.55f), CircleShape)
              .clickable(onClick = onTogglePlayPause),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = if (playback.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
              contentDescription = if (playback.isPlaying) "Pause" else "Play",
              tint = Color(0xFF14070B),
              modifier = Modifier.size(34.dp),
            )
          }
          IconButton(onClick = onSkipNext) {
            Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = StudioIvoryGold, modifier = Modifier.size(30.dp))
          }
          IconButton(onClick = { onSetKaraokeMode(if (playback.karaokeMode == KaraokeMode.MUTE) KaraokeMode.TUNE else KaraokeMode.MUTE) }) {
            Icon(
              imageVector = if (playback.karaokeMode == KaraokeMode.MUTE) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
              contentDescription = "Toggle Song Audio",
              tint = if (playback.karaokeMode == KaraokeMode.MUTE) StudioRose else StudioIvoryGold.copy(alpha = 0.85f),
              modifier = Modifier.size(21.dp),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun CoutureWaveformRibbon(
  isPlaying: Boolean,
  modifier: Modifier = Modifier,
) {
  val barsCount = 34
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
            0.05f
          }
          display[i] = display[i] + (target - display[i]) * if (target > display[i]) 0.42f else 0.14f
        }
        frameTick++
      }
    }
  }

  Canvas(modifier = modifier) {
    @Suppress("UNUSED_EXPRESSION") frameTick
    val w = size.width
    val h = size.height
    val barW = (w / barsCount) * 0.46f
    val gap = (w - barsCount * barW) / (barsCount - 1).coerceAtLeast(1)
    val brush = Brush.horizontalGradient(listOf(StudioRose.copy(alpha = 0.65f), StudioGold, StudioIvoryGold, StudioGold, StudioRose.copy(alpha = 0.65f)))
    for (i in 0 until barsCount) {
      val bh = (h * display[i]).coerceAtLeast(2.5.dp.toPx())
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
