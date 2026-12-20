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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rhythmx.app.audio.PlaybackService
import com.rhythmx.app.audio.ProgenitorReverbPreset
import com.rhythmx.app.audio.SpectrumAnd8DAudioProcessor
import com.rhythmx.app.model.KaraokeMatcher
import com.rhythmx.app.model.SongDto
import com.rhythmx.app.ui.AudioSettingsSlice
import com.rhythmx.app.ui.KaraokeSourceType
import com.rhythmx.app.ui.LyricsInsightsSlice
import com.rhythmx.app.ui.PlaybackSlice
import com.rhythmx.app.ui.components.RhythmArtwork
import com.rhythmx.app.ui.components.formatTimeSec
import com.rhythmx.app.ui.components.nothingMonoStyle
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

// Bold Jewel Shadow-Depth Palette
private val ObsidianAbyss = Color(0xFF050307)
private val SmokedGlassDock = Color(0xDC0C0710)
private val SheetVelvet = Color(0xFF100A14)
private val JewelCrimson = Color(0xFFC81442)
private val DeepRuby = Color(0xFF7D0A2E)
private val ImperialViolet = Color(0xFF3F1254)
private val BurnishedGold = Color(0xFFF2C96B)
private val IvorySilk = Color(0xFFFAF6EE)
private val HairlineLight = Color(0x22FFFFFF)
private val HairlineGold = Color(0x66F2C96B)

/**
 * RhythmX Pure TUNE Sing Studio:
 * - Strictly `TUNE` only (no Original / Silent pills) — swaps real studio instrumentals or runs
 *   zero-allocation 1024-pt Stereo STFT coherence vocal isolation.
 * - Bold Jewel Crimson, Imperial Violet & Burnished Gold atmosphere with layered shadow-depth
 *   banner, colossal watermark title, `DstIn` floating lyrics, reactive harmonic ribbon, and
 *   a custom Tune Search & Studio Controls sheet.
 */
@OptIn(ExperimentalMaterial3Api::class)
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
  onSelectKaraokeTrack: (SongDto) -> Unit,
  onSelectDspFallback: () -> Unit,
  onSearchKaraokeTracks: (String) -> Unit,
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
  var showControlsSheet by remember { mutableStateOf(false) }
  var customTuneQuery by remember(song?.songKey) {
    mutableStateOf(song?.let { "${KaraokeMatcher.cleanBaseTitle(it)} instrumental" }.orEmpty())
  }

  val inf = rememberInfiniteTransition(label = "jewel_shadow_aura")
  val auraPhase by inf.animateFloat(
    initialValue = 0f,
    targetValue = (2f * PI).toFloat(),
    animationSpec = infiniteRepeatable(tween(11000, easing = LinearEasing), RepeatMode.Restart),
    label = "jewel_aura_phase",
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
      listState.animateScrollToItem(index = activeIdx, scrollOffset = -210)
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

  val tuneStatusLabel = when (playback.karaokeSourceType) {
    KaraokeSourceType.SEARCHING -> "FINDING TUNE…"
    KaraokeSourceType.INSTRUMENTAL -> playback.karaokeLabel.ifBlank { "PURE INSTRUMENTAL" }.uppercase()
    else -> "TUNE · STFT ISOLATION"
  }

  Box(modifier = Modifier.fillMaxSize().background(ObsidianAbyss)) {
    // Layered Bold Jewel Shadow Atmosphere
    Canvas(modifier = Modifier.fillMaxSize()) {
      drawRect(
        Brush.verticalGradient(
          colorStops = arrayOf(
            0.00f to DeepRuby.copy(alpha = 0.55f),
            0.34f to Color(0xFF140718),
            0.70f to Color(0xFF0A040E),
            1.00f to ObsidianAbyss,
          ),
        ),
      )
      val c1 = Offset(size.width * (0.18f + 0.14f * cos(auraPhase)), size.height * 0.24f)
      val c2 = Offset(size.width * (0.86f - 0.10f * sin(auraPhase)), size.height * 0.44f)
      val c3 = Offset(size.width * 0.48f, size.height * (0.86f + 0.04f * cos(auraPhase)))
      drawCircle(Brush.radialGradient(listOf(JewelCrimson.copy(alpha = 0.42f), Color.Transparent), c1, size.width * 0.92f), size.width * 0.92f, c1)
      drawCircle(Brush.radialGradient(listOf(ImperialViolet.copy(alpha = 0.52f), Color.Transparent), c2, size.width * 0.90f), size.width * 0.90f, c2)
      drawCircle(Brush.radialGradient(listOf(BurnishedGold.copy(alpha = 0.15f), Color.Transparent), c3, size.width * 0.85f), size.width * 0.85f, c3)
    }

    Column(modifier = Modifier.fillMaxSize()) {
      // 1. Full-Bleed Shadow-Blended Hero Banner + Colossal Watermark Typography
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(272.dp),
      ) {
        if (song != null) {
          RhythmArtwork(
            imageUrl = resolveUrl(song.imageUrl),
            title = song.cleanTitle,
            artistHint = song.resolvedArtist,
            accentColor = JewelCrimson,
            decodeSizePx = 960,
            modifier = Modifier.fillMaxSize(),
          )
        }
        // Rich shadow melt into Obsidian & Ruby depth (zero horizontal seam)
        Box(
          modifier = Modifier
            .fillMaxSize()
            .background(
              Brush.verticalGradient(
                colorStops = arrayOf(
                  0.00f to ObsidianAbyss.copy(alpha = 0.56f),
                  0.28f to Color.Transparent,
                  0.58f to Color(0x9E140614),
                  0.85f to Color(0xEE0B040E),
                  1.00f to Color.Transparent,
                ),
              ),
            ),
        )

        // Colossal White Watermark behind the title (magazine shadow-depth look)
        if (song != null) {
          Text(
            text = song.cleanTitle.uppercase(),
            color = Color.White.copy(alpha = 0.065f),
            fontSize = 64.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 2.sp,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Clip,
            modifier = Modifier
              .align(Alignment.BottomCenter)
              .padding(bottom = 26.dp),
          )
        }

        // Top Floating Chrome + Tappable Live TUNE Badge
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 18.dp, vertical = 10.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Box(
            modifier = Modifier
              .size(38.dp)
              .shadow(14.dp, CircleShape, ambientColor = Color.Black, spotColor = Color.Black)
              .clip(CircleShape)
              .background(Color.Black.copy(alpha = 0.45f))
              .border(0.75.dp, Color.White.copy(alpha = 0.22f), CircleShape)
              .clickable(onClick = onDismiss),
            contentAlignment = Alignment.Center,
          ) {
            Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Close Sing Studio", tint = IvorySilk, modifier = Modifier.size(22.dp))
          }

          Row(
            modifier = Modifier
              .shadow(16.dp, CircleShape, ambientColor = JewelCrimson, spotColor = BurnishedGold)
              .clip(CircleShape)
              .background(Color(0xB80A040E))
              .border(0.85.dp, Brush.horizontalGradient(listOf(JewelCrimson.copy(alpha = 0.9f), BurnishedGold.copy(alpha = 0.9f))), CircleShape)
              .clickable { showControlsSheet = true }
              .padding(horizontal = 13.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
          ) {
            if (playback.karaokeIsSearching) {
              CircularProgressIndicator(color = BurnishedGold, strokeWidth = 1.6.dp, modifier = Modifier.size(10.dp))
            } else {
              Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = BurnishedGold, modifier = Modifier.size(13.dp))
            }
            Text(
              text = tuneStatusLabel,
              color = IvorySilk,
              fontSize = 9.5.sp,
              fontWeight = FontWeight.ExtraBold,
              letterSpacing = 1.3.sp,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }

          Box(
            modifier = Modifier
              .size(38.dp)
              .shadow(14.dp, CircleShape, ambientColor = Color.Black, spotColor = Color.Black)
              .clip(CircleShape)
              .background(Color.Black.copy(alpha = 0.45f))
              .border(0.75.dp, Color.White.copy(alpha = 0.22f), CircleShape)
              .clickable { if (song != null) onShareCard(song) },
            contentAlignment = Alignment.Center,
          ) {
            Icon(Icons.Rounded.Share, contentDescription = "Share Card", tint = IvorySilk, modifier = Modifier.size(16.dp))
          }
        }

        // Bold Shadow-Depth Hero Title & Artist
        if (song != null) {
          Column(
            modifier = Modifier
              .align(Alignment.BottomStart)
              .fillMaxWidth()
              .padding(horizontal = 24.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
          ) {
            Text(
              text = song.cleanTitle,
              style = TextStyle(
                color = Color.White,
                fontSize = 28.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = (-0.5).sp,
                shadow = Shadow(
                  color = Color.Black.copy(alpha = 0.90f),
                  offset = Offset(0f, 6f),
                  blurRadius = 18f,
                ),
              ),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = song.resolvedArtist,
              style = TextStyle(
                color = BurnishedGold,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.4.sp,
                shadow = Shadow(
                  color = Color.Black.copy(alpha = 0.85f),
                  offset = Offset(0f, 3f),
                  blurRadius = 10f,
                ),
              ),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }

      // Subtle 4-dot Imperial Gold count-in indicator during intro silence
      if (secondsToStart in 0.0..6.0) {
        val lit = when {
          secondsToStart <= 0.8 -> 4
          secondsToStart <= 1.8 -> 3
          secondsToStart <= 3.0 -> 2
          else -> 1
        }
        Row(
          modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
          horizontalArrangement = Arrangement.Center,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text("SING IN  ", color = BurnishedGold, fontSize = 9.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
          for (d in 1..4) {
            Box(
              modifier = Modifier
                .padding(horizontal = 4.dp)
                .size(if (d <= lit) 8.dp else 5.dp)
                .clip(CircleShape)
                .background(if (d <= lit) BurnishedGold else Color.White.copy(alpha = 0.22f)),
            )
          }
        }
      }

      // 2. Seamless Alpha-Masked Floating 3D Shadow Lyrics
      Box(
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth()
          .padding(horizontal = 22.dp),
        contentAlignment = Alignment.Center,
      ) {
        when {
          lyricsInsights.isLoadingLyrics -> Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            CircularProgressIndicator(color = BurnishedGold, strokeWidth = 2.dp, modifier = Modifier.size(30.dp))
            Text("Preparing synced lyrics…", color = IvorySilk.copy(alpha = 0.65f), fontSize = 13.sp)
          }

          lyrics.isEmpty() -> Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
              .clip(RoundedCornerShape(24.dp))
              .background(Color.White.copy(alpha = 0.05f))
              .border(0.75.dp, HairlineGold.copy(alpha = 0.45f), RoundedCornerShape(24.dp))
              .padding(24.dp),
          ) {
            Icon(Icons.Rounded.Mic, contentDescription = null, tint = BurnishedGold, modifier = Modifier.size(30.dp))
            Text(
              if (playback.karaokeIsSearching) "Preparing Pure Tuning…" else "Tuning Stage Ready",
              color = Color.White,
              fontSize = 19.sp,
              fontWeight = FontWeight.ExtraBold,
            )
            Text(
              "No synced lyrics are available for this track yet. Sing along freely with the tune.",
              color = IvorySilk.copy(alpha = 0.58f),
              fontSize = 12.5.sp,
              textAlign = TextAlign.Center,
            )
          }

          else -> LazyColumn(
            state = listState,
            contentPadding = PaddingValues(top = 64.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
            modifier = Modifier
              .fillMaxSize()
              .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
              .drawWithContent {
                drawContent()
                drawRect(
                  brush = Brush.verticalGradient(
                    colorStops = arrayOf(
                      0.00f to Color.Transparent,
                      0.14f to Color.Black,
                      0.84f to Color.Black,
                      1.00f to Color.Transparent,
                    ),
                  ),
                  blendMode = BlendMode.DstIn,
                )
              },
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
                isPast -> 0.18f
                idx == activeIdx + 1 -> 0.58f
                else -> 0.26f
              }
              Box(
                modifier = Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(14.dp))
                  .clickable(enabled = hasSynced && line.timeSec >= 0.0) {
                    val ms = ((line.timeSec * 1000.0).toLong() - lyricsInsights.lyricOffsetMs).coerceAtLeast(0L)
                    onSeekToMs(ms)
                  }
                  .padding(horizontal = 4.dp, vertical = 2.dp),
              ) {
                if (isCurrent) {
                  Text(
                    text = line.text,
                    style = TextStyle(
                      color = Color.White,
                      fontSize = 30.sp,
                      lineHeight = 38.sp,
                      fontWeight = FontWeight.Black,
                      textAlign = TextAlign.Center,
                      shadow = Shadow(
                        color = Color.Black.copy(alpha = 0.82f),
                        offset = Offset(0f, 5f),
                        blurRadius = 16f,
                      ),
                    ),
                    modifier = Modifier
                      .fillMaxWidth()
                      .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                      .drawWithContent {
                        drawContent()
                        val wipeW = (size.width * lineFill).coerceIn(0f, size.width)
                        drawRect(
                          brush = Brush.horizontalGradient(listOf(BurnishedGold, Color(0xFFFFE599), JewelCrimson)),
                          size = Size(wipeW, size.height),
                          blendMode = BlendMode.SrcAtop,
                        )
                      },
                  )
                } else {
                  Text(
                    text = line.text,
                    color = IvorySilk.copy(alpha = alpha),
                    fontSize = if (hasSynced && idx == activeIdx + 1) 20.sp else 17.sp,
                    lineHeight = 26.sp,
                    fontWeight = if (hasSynced && idx == activeIdx + 1) FontWeight.Bold else FontWeight.Medium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                  )
                }
              }
            }
          }
        }
      }

      // 3. Slim Mirrored Jewel Harmonic Ribbon (alive with the beat)
      JewelHarmonicRibbon(
        isPlaying = playback.isPlaying && !playback.karaokeIsSearching,
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 28.dp)
          .padding(bottom = 8.dp)
          .height(22.dp),
      )

      // 4. Sculpted Shadow-Layered Footer Dock (clean, bold, expensive)
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .navigationBarsPadding()
          .padding(horizontal = 18.dp)
          .padding(bottom = 14.dp)
          .shadow(
            elevation = 24.dp,
            shape = RoundedCornerShape(30.dp),
            ambientColor = JewelCrimson.copy(alpha = 0.45f),
            spotColor = Color.Black,
          )
          .clip(RoundedCornerShape(30.dp))
          .background(SmokedGlassDock)
          .border(
            width = 0.85.dp,
            brush = Brush.linearGradient(listOf(BurnishedGold.copy(alpha = 0.55f), JewelCrimson.copy(alpha = 0.45f), Color.Transparent)),
            shape = RoundedCornerShape(30.dp),
          )
          .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        val progress = if (sampledDurMs > 0L) (sampledPosMs.toFloat() / sampledDurMs.toFloat()).coerceIn(0f, 1f) else 0f
        var dragRatio by remember { mutableFloatStateOf(-1f) }
        val shown = if (dragRatio >= 0f) dragRatio else progress

        Box(
          modifier = Modifier
            .fillMaxWidth()
            .height(22.dp)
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
          Canvas(modifier = Modifier.fillMaxWidth().height(12.dp)) {
            val cy = size.height / 2f
            val tx = shown * size.width
            drawLine(Color.White.copy(alpha = 0.14f), Offset(0f, cy), Offset(size.width, cy), 3.dp.toPx(), StrokeCap.Round)
            drawLine(
              Brush.horizontalGradient(listOf(JewelCrimson, BurnishedGold)),
              Offset(0f, cy),
              Offset(tx, cy),
              3.dp.toPx(),
              StrokeCap.Round,
            )
            drawCircle(JewelCrimson.copy(alpha = 0.35f), radius = 9.dp.toPx(), center = Offset(tx, cy))
            drawCircle(IvorySilk, radius = 4.8.dp.toPx(), center = Offset(tx, cy))
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(formatTimeSec(sampledPosMs / 1000L), style = nothingMonoStyle(10.sp, IvorySilk.copy(alpha = 0.6f)))
          val centerMeta = if (lyricsInsights.lyricOffsetMs != 0L) {
            val sign = if (lyricsInsights.lyricOffsetMs > 0L) "+" else ""
            "Sync $sign${lyricsInsights.lyricOffsetMs / 1000.0}s"
          } else {
            "Tap Tune badge to switch track"
          }
          Text(centerMeta, color = BurnishedGold.copy(alpha = 0.72f), fontSize = 9.5.sp, fontWeight = FontWeight.Medium)
          Text(formatTimeSec(sampledDurMs / 1000L), style = nothingMonoStyle(10.sp, IvorySilk.copy(alpha = 0.6f)))
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          IconButton(onClick = onJumpToBestPart) {
            Icon(Icons.Rounded.AutoAwesome, contentDescription = "Best Part", tint = BurnishedGold, modifier = Modifier.size(22.dp))
          }
          IconButton(onClick = onSkipPrevious) {
            Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", tint = Color.White, modifier = Modifier.size(31.dp))
          }
          Box(
            modifier = Modifier
              .size(68.dp)
              .shadow(20.dp, CircleShape, ambientColor = JewelCrimson, spotColor = BurnishedGold)
              .clip(CircleShape)
              .background(Brush.linearGradient(listOf(JewelCrimson, BurnishedGold)))
              .padding(2.2.dp)
              .clip(CircleShape)
              .background(IvorySilk)
              .clickable(onClick = onTogglePlayPause),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = if (playback.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
              contentDescription = if (playback.isPlaying) "Pause" else "Play",
              tint = ObsidianAbyss,
              modifier = Modifier.size(34.dp),
            )
          }
          IconButton(onClick = onSkipNext) {
            Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = Color.White, modifier = Modifier.size(31.dp))
          }
          IconButton(onClick = { showControlsSheet = true }) {
            Icon(Icons.Rounded.Tune, contentDescription = "Tune controls & track search", tint = BurnishedGold, modifier = Modifier.size(22.dp))
          }
        }
      }
    }
  }

  if (showControlsSheet) {
    ModalBottomSheet(
      onDismissRequest = { showControlsSheet = false },
      containerColor = SheetVelvet,
      sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .navigationBarsPadding()
          .padding(horizontal = 22.dp)
          .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
      ) {
        Text("Pure Tune Studio", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold)

        // Manual Instrumental / Karaoke Search Box
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("SEARCH ANY TUNE / INSTRUMENTAL", color = BurnishedGold, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
              value = customTuneQuery,
              onValueChange = { customTuneQuery = it },
              placeholder = { Text("e.g. Kesariya flute, Excuses karaoke", color = IvorySilk.copy(alpha = 0.36f), fontSize = 12.5.sp) },
              singleLine = true,
              keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
              keyboardActions = KeyboardActions(onSearch = { onSearchKaraokeTracks(customTuneQuery) }),
              colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                focusedBorderColor = BurnishedGold,
                unfocusedBorderColor = HairlineLight,
                focusedContainerColor = Color.White.copy(alpha = 0.05f),
                unfocusedContainerColor = Color.White.copy(alpha = 0.04f),
              ),
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.weight(1f),
            )
            Box(
              modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Brush.linearGradient(listOf(JewelCrimson, BurnishedGold)))
                .clickable { onSearchKaraokeTracks(customTuneQuery) },
              contentAlignment = Alignment.Center,
            ) {
              if (playback.karaokeIsManualSearching) {
                CircularProgressIndicator(color = ObsidianAbyss, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
              } else {
                Icon(Icons.Rounded.Search, contentDescription = "Search tune", tint = ObsidianAbyss, modifier = Modifier.size(21.dp))
              }
            }
          }
        }

        // Combined Matched + Manual Search Tuning Results
        val listedTracks = remember(playback.karaokeCandidates, playback.karaokeSearchResults) {
          (playback.karaokeSearchResults + playback.karaokeCandidates).distinctBy { it.songKey }
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("TUNING SOURCE", color = BurnishedGold, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
          if (listedTracks.isEmpty() && !playback.karaokeIsSearching) {
            Text(
              "No verified studio instrumental matched automatically. Using STFT Tune Isolation — or search above for a karaoke / piano / flute version.",
              color = IvorySilk.copy(alpha = 0.6f),
              fontSize = 12.sp,
              lineHeight = 17.sp,
            )
          } else {
            listedTracks.forEach { cand ->
              val isSelected = playback.karaokeSourceType == KaraokeSourceType.INSTRUMENTAL &&
                playback.karaokeActiveTrack?.songKey == cand.songKey
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(14.dp))
                  .background(if (isSelected) JewelCrimson.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.04f))
                  .border(if (isSelected) 0.85.dp else 0.5.dp, if (isSelected) HairlineGold else HairlineLight, RoundedCornerShape(14.dp))
                  .clickable {
                    onSelectKaraokeTrack(cand)
                    showControlsSheet = false
                  }
                  .padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                  Text(cand.cleanTitle, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                  val durLabel = if (cand.duration > 0.0) " · ${formatTimeSec(cand.duration.toLong())}" else ""
                  Text("${cand.resolvedArtist}$durLabel", color = BurnishedGold.copy(alpha = 0.8f), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (isSelected) {
                  Spacer(modifier = Modifier.width(8.dp))
                  Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = BurnishedGold, modifier = Modifier.size(18.dp))
                }
              }
            }
          }

          val dspSelected = playback.karaokeSourceType == KaraokeSourceType.DSP_FALLBACK
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(14.dp))
              .background(if (dspSelected) JewelCrimson.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.04f))
              .border(if (dspSelected) 0.85.dp else 0.5.dp, if (dspSelected) HairlineGold else HairlineLight, RoundedCornerShape(14.dp))
              .clickable { onSelectDspFallback() }
              .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text("STFT Tune Isolation (Real-Time)", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
              Text("1024-pt coherence eliminator removes center & near-center vocals", color = IvorySilk.copy(alpha = 0.54f), fontSize = 11.sp)
            }
            if (dspSelected) {
              Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = BurnishedGold, modifier = Modifier.size(18.dp))
            }
          }
        }

        if (playback.karaokeSourceType == KaraokeSourceType.DSP_FALLBACK) {
          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
              Text("VOCAL SUPPRESSION · ${(playback.karaokeVocalCut * 100).toInt()}%", color = BurnishedGold, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
              Surface(
                shape = CircleShape,
                color = if (playback.karaokeBassPreserve) BurnishedGold.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.06f),
                border = BorderStroke(0.7.dp, if (playback.karaokeBassPreserve) HairlineGold else HairlineLight),
                modifier = Modifier.clip(CircleShape).clickable(onClick = onToggleBassPreserve),
              ) {
                Text(if (playback.karaokeBassPreserve) "Bass Lock ON" else "Bass Lock OFF", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
              }
            }
            Slider(
              value = playback.karaokeVocalCut,
              onValueChange = onSetVocalCut,
              valueRange = 0f..1f,
              colors = SliderDefaults.colors(
                thumbColor = IvorySilk,
                activeTrackColor = JewelCrimson,
                inactiveTrackColor = Color.White.copy(alpha = 0.16f),
              ),
            )
          }
        }

        HorizontalDivider(color = HairlineLight, thickness = 0.6.dp)

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("LYRIC TIMING", color = BurnishedGold, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("-0.5s" to { onAdjustLyricOffset(-500L) }, "Reset Sync" to onResyncLyrics, "+0.5s" to { onAdjustLyricOffset(500L) }).forEach { (label, fn) ->
              Box(
                modifier = Modifier
                  .weight(1f)
                  .clip(CircleShape)
                  .background(Color.White.copy(alpha = 0.07f))
                  .border(0.6.dp, HairlineLight, CircleShape)
                  .clickable(onClick = fn)
                  .padding(vertical = 9.dp),
                contentAlignment = Alignment.Center,
              ) {
                Text(label, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
              }
            }
          }
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text("TEMPO & STAGE ECHO", color = BurnishedGold, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(0.85f to "0.85×", 1.0f to "1×", 1.1f to "1.1×").forEach { (spd, lbl) ->
              val sel = abs(playback.playbackSpeed - spd) < 0.04f
              Box(
                modifier = Modifier
                  .weight(1f)
                  .clip(CircleShape)
                  .background(if (sel) IvorySilk else Color.White.copy(alpha = 0.07f))
                  .clickable { onSetPlaybackSpeed(spd) }
                  .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center,
              ) {
                Text(lbl, color = if (sel) ObsidianAbyss else Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
              }
            }
          }
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(
              ProgenitorReverbPreset.OFF.name to "Dry",
              ProgenitorReverbPreset.STUDIO.name to "Studio",
              ProgenitorReverbPreset.HALL.name to "Hall",
              ProgenitorReverbPreset.ARENA.name to "Arena",
            ).forEach { (preset, lbl) ->
              val sel = audioSettings.reverbPreset == preset
              Box(
                modifier = Modifier
                  .weight(1f)
                  .clip(CircleShape)
                  .background(if (sel) JewelCrimson else Color.White.copy(alpha = 0.07f))
                  .clickable { onSetReverbPreset(preset) }
                  .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center,
              ) {
                Text(lbl, color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun JewelHarmonicRibbon(
  isPlaying: Boolean,
  modifier: Modifier = Modifier,
) {
  val barsCount = 36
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
          display[i] = display[i] + (target - display[i]) * if (target > display[i]) 0.44f else 0.16f
        }
        frameTick++
      }
    }
  }

  Canvas(modifier = modifier) {
    @Suppress("UNUSED_EXPRESSION") frameTick
    val w = size.width
    val h = size.height
    val barW = (w / barsCount) * 0.44f
    val gap = (w - barsCount * barW) / (barsCount - 1).coerceAtLeast(1)
    val brush = Brush.horizontalGradient(listOf(JewelCrimson, BurnishedGold, IvorySilk, BurnishedGold, JewelCrimson))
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
