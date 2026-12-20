package com.rhythmx.app.ui.screens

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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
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
import com.rhythmx.app.audio.ProgenitorReverbPreset
import com.rhythmx.app.model.KaraokeMatcher
import com.rhythmx.app.model.SongDto
import com.rhythmx.app.ui.AudioSettingsSlice
import com.rhythmx.app.ui.KaraokeMode
import com.rhythmx.app.ui.KaraokeSourceType
import com.rhythmx.app.ui.LyricsInsightsSlice
import com.rhythmx.app.ui.PlaybackSlice
import com.rhythmx.app.ui.components.RhythmArtwork
import com.rhythmx.app.ui.components.formatTimeSec
import com.rhythmx.app.ui.components.nothingMonoStyle
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.abs

// Minimalist Quiet-Luxury Clean Banner Palette
private val VelvetObsidian = Color(0xFF08080A)
private val SheetObsidian = Color(0xFF111115)
private val WarmIvory = Color(0xFFFAF6EE)
private val ChampagneGold = Color(0xFFDFC487)
private val SoftRoseDot = Color(0xFFE0647A)
private val HairlineWhite = Color(0x1CFFFFFF)
private val HairlineGold = Color(0x52DFC487)

/**
 * RhythmX Minimalist Clean-Banner Sing Studio:
 * - Full-bleed top album banner dissolving seamlessly into pure Velvet Obsidian
 * - True studio instrumental/karaoke playback (`Tune`) · clean `Original` guide · pure `Silent` teleprompter
 * - Seamless `DstIn` alpha-masked floating lyrics (no harsh rectangular gradient boxes)
 * - Open-air minimalist seekbar & transport deck, with tuning switcher & studio tweaks inside a clean sheet.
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
  onSetKaraokeMode: (KaraokeMode) -> Unit,
  onSelectKaraokeTrack: (SongDto) -> Unit,
  onSelectDspFallback: () -> Unit,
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

  val eyebrowLabel = when (playback.karaokeSourceType) {
    KaraokeSourceType.SEARCHING -> "FINDING STUDIO TUNING"
    KaraokeSourceType.INSTRUMENTAL -> playback.karaokeLabel.ifBlank { "STUDIO INSTRUMENTAL" }.uppercase()
    KaraokeSourceType.DSP_FALLBACK -> playback.karaokeLabel.ifBlank { "VOCAL FILTER" }.uppercase()
    KaraokeSourceType.GUIDE -> "ORIGINAL GUIDE"
    KaraokeSourceType.MUTE -> "SILENT TELEPROMPTER"
  }
  val eyebrowDotColor = when (playback.karaokeSourceType) {
    KaraokeSourceType.INSTRUMENTAL -> ChampagneGold
    KaraokeSourceType.SEARCHING -> ChampagneGold.copy(alpha = 0.7f)
    KaraokeSourceType.MUTE -> SoftRoseDot
    KaraokeSourceType.DSP_FALLBACK -> WarmIvory.copy(alpha = 0.55f)
    KaraokeSourceType.GUIDE -> WarmIvory.copy(alpha = 0.78f)
  }

  Box(modifier = Modifier.fillMaxSize().background(VelvetObsidian)) {
    Column(modifier = Modifier.fillMaxSize()) {
      // 1. Clean Seamless Editorial Banner Header
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(252.dp),
      ) {
        if (song != null) {
          RhythmArtwork(
            imageUrl = resolveUrl(song.imageUrl),
            title = song.cleanTitle,
            artistHint = song.resolvedArtist,
            accentColor = ChampagneGold,
            decodeSizePx = 900,
            modifier = Modifier.fillMaxSize(),
          )
        }
        // Silky multi-stop dissolve into pure Velvet Obsidian (zero hard horizontal edge)
        Box(
          modifier = Modifier
            .fillMaxSize()
            .background(
              Brush.verticalGradient(
                colorStops = arrayOf(
                  0.00f to VelvetObsidian.copy(alpha = 0.58f),
                  0.28f to VelvetObsidian.copy(alpha = 0.16f),
                  0.58f to VelvetObsidian.copy(alpha = 0.62f),
                  0.84f to VelvetObsidian.copy(alpha = 0.94f),
                  1.00f to VelvetObsidian,
                ),
              ),
            ),
        )

        // Minimal floating chrome buttons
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
              .size(36.dp)
              .clip(CircleShape)
              .background(Color.Black.copy(alpha = 0.34f))
              .border(0.6.dp, Color.White.copy(alpha = 0.18f), CircleShape)
              .clickable(onClick = onDismiss),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              Icons.Rounded.KeyboardArrowDown,
              contentDescription = "Close Sing Studio",
              tint = WarmIvory,
              modifier = Modifier.size(22.dp),
            )
          }

          Box(
            modifier = Modifier
              .size(36.dp)
              .clip(CircleShape)
              .background(Color.Black.copy(alpha = 0.34f))
              .border(0.6.dp, Color.White.copy(alpha = 0.18f), CircleShape)
              .clickable { if (song != null) onShareCard(song) },
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              Icons.Rounded.Share,
              contentDescription = "Share Card",
              tint = WarmIvory,
              modifier = Modifier.size(16.dp),
            )
          }
        }

        // Editorial Banner Title + Tappable Tuning Status Eyebrow
        if (song != null) {
          Column(
            modifier = Modifier
              .align(Alignment.BottomStart)
              .fillMaxWidth()
              .padding(horizontal = 24.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Row(
              modifier = Modifier
                .clip(CircleShape)
                .clickable { showControlsSheet = true }
                .padding(vertical = 2.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
              if (playback.karaokeIsSearching) {
                CircularProgressIndicator(
                  color = ChampagneGold,
                  strokeWidth = 1.5.dp,
                  modifier = Modifier.size(9.dp),
                )
              } else {
                Box(
                  modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(eyebrowDotColor),
                )
              }
              Text(
                text = eyebrowLabel,
                color = if (playback.karaokeSourceType == KaraokeSourceType.INSTRUMENTAL) ChampagneGold else WarmIvory.copy(alpha = 0.72f),
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.6.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              if (playback.karaokeCandidates.size > 1) {
                Icon(
                  Icons.Rounded.KeyboardArrowDown,
                  contentDescription = "Switch tuning version",
                  tint = ChampagneGold.copy(alpha = 0.8f),
                  modifier = Modifier.size(13.dp),
                )
              }
            }

            Text(
              text = song.cleanTitle,
              color = WarmIvory,
              fontSize = 24.sp,
              fontWeight = FontWeight.ExtraBold,
              letterSpacing = (-0.4).sp,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = song.resolvedArtist,
              color = WarmIvory.copy(alpha = 0.62f),
              fontSize = 13.sp,
              fontWeight = FontWeight.Medium,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(14.dp))

      // 2. Quiet Hairline 3-Mode Bar (Tune | Original | Silent)
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 24.dp)
          .height(38.dp)
          .clip(CircleShape)
          .background(Color.White.copy(alpha = 0.04f))
          .border(0.6.dp, HairlineWhite, CircleShape)
          .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
      ) {
        val modes = listOf(
          Triple(KaraokeMode.TUNE, "Tune", Icons.Rounded.GraphicEq),
          Triple(KaraokeMode.GUIDE, "Original", Icons.Rounded.Mic),
          Triple(KaraokeMode.MUTE, "Silent", Icons.AutoMirrored.Rounded.VolumeOff),
        )
        modes.forEach { (mode, label, icon) ->
          val active = playback.karaokeMode == mode
          Box(
            modifier = Modifier
              .weight(1f)
              .fillMaxSize()
              .clip(CircleShape)
              .background(if (active) ChampagneGold.copy(alpha = 0.16f) else Color.Transparent)
              .then(
                if (active) Modifier.border(0.75.dp, HairlineGold, CircleShape)
                else Modifier,
              )
              .clickable { onSetKaraokeMode(mode) },
            contentAlignment = Alignment.Center,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
              Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (active) ChampagneGold else WarmIvory.copy(alpha = 0.48f),
                modifier = Modifier.size(13.dp),
              )
              Text(
                text = label,
                color = if (active) WarmIvory else WarmIvory.copy(alpha = 0.54f),
                fontSize = 11.5.sp,
                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                letterSpacing = 0.2.sp,
              )
            }
          }
        }
      }

      // Subtle 4-dot count-in indicator during intro silence
      if (secondsToStart in 0.0..6.0) {
        val lit = when {
          secondsToStart <= 0.8 -> 4
          secondsToStart <= 1.8 -> 3
          secondsToStart <= 3.0 -> 2
          else -> 1
        }
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp),
          horizontalArrangement = Arrangement.Center,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            "BEGIN IN  ",
            color = ChampagneGold.copy(alpha = 0.78f),
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 2.sp,
          )
          for (d in 1..4) {
            Box(
              modifier = Modifier
                .padding(horizontal = 4.dp)
                .size(if (d <= lit) 7.dp else 5.dp)
                .clip(CircleShape)
                .background(if (d <= lit) ChampagneGold else WarmIvory.copy(alpha = 0.16f)),
            )
          }
        }
      }

      // 3. Seamless Alpha-Masked Floating Teleprompter Lyrics (zero black rectangle seams)
      Box(
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth()
          .padding(horizontal = 24.dp),
        contentAlignment = Alignment.Center,
      ) {
        when {
          lyricsInsights.isLoadingLyrics -> Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            CircularProgressIndicator(color = ChampagneGold, strokeWidth = 1.8.dp, modifier = Modifier.size(28.dp))
            Text(
              "Preparing synced lyrics…",
              color = WarmIvory.copy(alpha = 0.56f),
              fontSize = 12.5.sp,
              letterSpacing = 0.3.sp,
            )
          }

          lyrics.isEmpty() -> Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(horizontal = 16.dp),
          ) {
            Icon(
              Icons.Rounded.Mic,
              contentDescription = null,
              tint = ChampagneGold.copy(alpha = 0.78f),
              modifier = Modifier.size(28.dp),
            )
            Text(
              text = when (playback.karaokeSourceType) {
                KaraokeSourceType.INSTRUMENTAL -> "Studio Instrumental Ready"
                KaraokeSourceType.MUTE -> "Silent Stage Ready"
                else -> "Ready to Sing"
              },
              color = WarmIvory,
              fontSize = 19.sp,
              fontWeight = FontWeight.Bold,
            )
            Text(
              "No synced lyrics are available for this track yet.",
              color = WarmIvory.copy(alpha = 0.48f),
              fontSize = 12.5.sp,
              textAlign = TextAlign.Center,
            )
          }

          else -> LazyColumn(
            state = listState,
            contentPadding = PaddingValues(top = 68.dp, bottom = 92.dp),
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
                !hasSynced -> 0.86f
                isCurrent -> 1f
                isPast -> 0.16f
                idx == activeIdx + 1 -> 0.50f
                else -> 0.24f
              }
              Box(
                modifier = Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(12.dp))
                  .clickable(enabled = hasSynced && line.timeSec >= 0.0) {
                    val ms = ((line.timeSec * 1000.0).toLong() - lyricsInsights.lyricOffsetMs).coerceAtLeast(0L)
                    onSeekToMs(ms)
                  }
                  .padding(horizontal = 4.dp, vertical = 2.dp),
              ) {
                if (isCurrent) {
                  Text(
                    text = line.text,
                    color = WarmIvory,
                    fontSize = 28.sp,
                    lineHeight = 36.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                      .fillMaxWidth()
                      .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                      .drawWithContent {
                        drawContent()
                        val wipeW = (size.width * lineFill).coerceIn(0f, size.width)
                        drawRect(
                          brush = Brush.horizontalGradient(listOf(ChampagneGold, Color(0xFFF3DFAA))),
                          size = Size(wipeW, size.height),
                          blendMode = BlendMode.SrcAtop,
                        )
                      },
                  )
                } else {
                  Text(
                    text = line.text,
                    color = WarmIvory.copy(alpha = alpha),
                    fontSize = if (hasSynced && idx == activeIdx + 1) 19.sp else 17.sp,
                    lineHeight = 25.sp,
                    fontWeight = if (hasSynced && idx == activeIdx + 1) FontWeight.SemiBold else FontWeight.Medium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                  )
                }
              }
            }
          }
        }
      }

      // 4. Open-Air Minimalist Transport Footer (no heavy bordered card)
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .navigationBarsPadding()
          .padding(horizontal = 26.dp)
          .padding(top = 6.dp, bottom = 18.dp),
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
          Canvas(modifier = Modifier.fillMaxWidth().height(10.dp)) {
            val cy = size.height / 2f
            val tx = shown * size.width
            drawLine(WarmIvory.copy(alpha = 0.14f), Offset(0f, cy), Offset(size.width, cy), 2.dp.toPx(), StrokeCap.Round)
            drawLine(
              Brush.horizontalGradient(listOf(ChampagneGold, WarmIvory)),
              Offset(0f, cy),
              Offset(tx, cy),
              2.dp.toPx(),
              StrokeCap.Round,
            )
            drawCircle(WarmIvory, radius = 4.2.dp.toPx(), center = Offset(tx, cy))
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(formatTimeSec(sampledPosMs / 1000L), style = nothingMonoStyle(10.sp, WarmIvory.copy(alpha = 0.46f)))
          if (lyricsInsights.lyricOffsetMs != 0L) {
            val sign = if (lyricsInsights.lyricOffsetMs > 0L) "+" else ""
            Text(
              "Sync $sign${lyricsInsights.lyricOffsetMs / 1000.0}s",
              style = nothingMonoStyle(9.5.sp, ChampagneGold.copy(alpha = 0.85f)),
            )
          }
          Text(formatTimeSec(sampledDurMs / 1000L), style = nothingMonoStyle(10.sp, WarmIvory.copy(alpha = 0.46f)))
        }

        Spacer(modifier = Modifier.height(4.dp))

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          IconButton(onClick = onJumpToBestPart) {
            Icon(
              Icons.Rounded.AutoAwesome,
              contentDescription = "Jump to chorus",
              tint = ChampagneGold.copy(alpha = 0.86f),
              modifier = Modifier.size(21.dp),
            )
          }
          IconButton(onClick = onSkipPrevious) {
            Icon(
              Icons.Rounded.SkipPrevious,
              contentDescription = "Previous",
              tint = WarmIvory,
              modifier = Modifier.size(29.dp),
            )
          }
          Box(
            modifier = Modifier
              .size(64.dp)
              .clip(CircleShape)
              .border(1.dp, ChampagneGold.copy(alpha = 0.35f), CircleShape)
              .padding(3.dp)
              .clip(CircleShape)
              .background(WarmIvory)
              .clickable(onClick = onTogglePlayPause),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = if (playback.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
              contentDescription = if (playback.isPlaying) "Pause" else "Play",
              tint = VelvetObsidian,
              modifier = Modifier.size(31.dp),
            )
          }
          IconButton(onClick = onSkipNext) {
            Icon(
              Icons.Rounded.SkipNext,
              contentDescription = "Next",
              tint = WarmIvory,
              modifier = Modifier.size(29.dp),
            )
          }
          IconButton(onClick = { showControlsSheet = true }) {
            Icon(
              Icons.Rounded.Tune,
              contentDescription = "Studio controls & tuning tracks",
              tint = WarmIvory.copy(alpha = 0.84f),
              modifier = Modifier.size(21.dp),
            )
          }
        }
      }
    }
  }

  if (showControlsSheet) {
    ModalBottomSheet(
      onDismissRequest = { showControlsSheet = false },
      containerColor = SheetObsidian,
      sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .navigationBarsPadding()
          .padding(horizontal = 22.dp)
          .padding(bottom = 26.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
      ) {
        Text(
          "Studio Controls",
          color = WarmIvory,
          fontSize = 18.sp,
          fontWeight = FontWeight.Bold,
          letterSpacing = (-0.2).sp,
        )

        // Tuning Version Switcher
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            "TUNING SOURCE",
            color = ChampagneGold,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.6.sp,
          )

          if (playback.karaokeIsSearching) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
              modifier = Modifier.padding(vertical = 6.dp),
            ) {
              CircularProgressIndicator(color = ChampagneGold, strokeWidth = 1.6.dp, modifier = Modifier.size(16.dp))
              Text("Searching studio instrumentals…", color = WarmIvory.copy(alpha = 0.65f), fontSize = 12.5.sp)
            }
          } else if (playback.karaokeCandidates.isEmpty()) {
            Text(
              "No studio instrumental found for this song. Using Vocal Filter fallback — or switch to Silent mode.",
              color = WarmIvory.copy(alpha = 0.56f),
              fontSize = 12.sp,
              lineHeight = 17.sp,
            )
          } else {
            playback.karaokeCandidates.forEach { cand ->
              val isSelected = playback.karaokeSourceType == KaraokeSourceType.INSTRUMENTAL &&
                playback.karaokeActiveTrack?.songKey == cand.songKey
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(14.dp))
                  .background(if (isSelected) ChampagneGold.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.04f))
                  .border(
                    width = if (isSelected) 0.8.dp else 0.5.dp,
                    color = if (isSelected) HairlineGold else HairlineWhite,
                    shape = RoundedCornerShape(14.dp),
                  )
                  .clickable {
                    onSelectKaraokeTrack(cand)
                    showControlsSheet = false
                  }
                  .padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                  Text(
                    KaraokeMatcher.describeTrack(cand),
                    color = WarmIvory,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  val durLabel = if (cand.duration > 0.0) " · ${formatTimeSec(cand.duration.toLong())}" else ""
                  Text(
                    "${cand.resolvedArtist}$durLabel",
                    color = WarmIvory.copy(alpha = 0.52f),
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                if (isSelected) {
                  Spacer(modifier = Modifier.width(8.dp))
                  Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = ChampagneGold, modifier = Modifier.size(18.dp))
                }
              }
            }
          }

          val dspSelected = playback.karaokeSourceType == KaraokeSourceType.DSP_FALLBACK
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(14.dp))
              .background(if (dspSelected) ChampagneGold.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.04f))
              .border(
                width = if (dspSelected) 0.8.dp else 0.5.dp,
                color = if (dspSelected) HairlineGold else HairlineWhite,
                shape = RoundedCornerShape(14.dp),
              )
              .clickable { onSelectDspFallback() }
              .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text("Vocal Filter (Original Audio)", color = WarmIvory, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
              Text("Removes center vocals + reverb band in real time", color = WarmIvory.copy(alpha = 0.50f), fontSize = 11.sp)
            }
            if (dspSelected) {
              Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = ChampagneGold, modifier = Modifier.size(18.dp))
            }
          }
        }

        if (playback.karaokeSourceType == KaraokeSourceType.DSP_FALLBACK) {
          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                "VOCAL CUT · ${(playback.karaokeVocalCut * 100).toInt()}%",
                color = ChampagneGold,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.5.sp,
              )
              Surface(
                shape = CircleShape,
                color = if (playback.karaokeBassPreserve) ChampagneGold.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.05f),
                border = BorderStroke(0.6.dp, if (playback.karaokeBassPreserve) HairlineGold else HairlineWhite),
                modifier = Modifier.clip(CircleShape).clickable(onClick = onToggleBassPreserve),
              ) {
                Text(
                  if (playback.karaokeBassPreserve) "Bass Lock ON" else "Bass Lock OFF",
                  color = WarmIvory,
                  fontSize = 10.sp,
                  fontWeight = FontWeight.SemiBold,
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
              }
            }
            Slider(
              value = playback.karaokeVocalCut,
              onValueChange = onSetVocalCut,
              valueRange = 0f..1f,
              colors = SliderDefaults.colors(
                thumbColor = WarmIvory,
                activeTrackColor = ChampagneGold,
                inactiveTrackColor = Color.White.copy(alpha = 0.14f),
              ),
            )
          }
        }

        HorizontalDivider(color = HairlineWhite, thickness = 0.6.dp)

        // Lyric Sync Alignment
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            "LYRIC TIMING",
            color = ChampagneGold,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.6.sp,
          )
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
              "-0.5s" to { onAdjustLyricOffset(-500L) },
              "Reset Sync" to onResyncLyrics,
              "+0.5s" to { onAdjustLyricOffset(500L) },
            ).forEach { (label, fn) ->
              Box(
                modifier = Modifier
                  .weight(1f)
                  .clip(CircleShape)
                  .background(Color.White.copy(alpha = 0.06f))
                  .border(0.5.dp, HairlineWhite, CircleShape)
                  .clickable(onClick = fn)
                  .padding(vertical = 9.dp),
                contentAlignment = Alignment.Center,
              ) {
                Text(label, color = WarmIvory, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
              }
            }
          }
        }

        // Tempo & Stage Echo
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(
            "TEMPO & STAGE ECHO",
            color = ChampagneGold,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.6.sp,
          )
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(0.85f to "0.85×", 1.0f to "1×", 1.1f to "1.1×").forEach { (spd, lbl) ->
              val sel = abs(playback.playbackSpeed - spd) < 0.04f
              Box(
                modifier = Modifier
                  .weight(1f)
                  .clip(CircleShape)
                  .background(if (sel) WarmIvory else Color.White.copy(alpha = 0.06f))
                  .clickable { onSetPlaybackSpeed(spd) }
                  .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center,
              ) {
                Text(lbl, color = if (sel) VelvetObsidian else WarmIvory, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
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
                  .background(if (sel) ChampagneGold.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.06f))
                  .then(if (sel) Modifier.border(0.75.dp, HairlineGold, CircleShape) else Modifier)
                  .clickable { onSetReverbPreset(preset) }
                  .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center,
              ) {
                Text(lbl, color = if (sel) WarmIvory else WarmIvory.copy(alpha = 0.72f), fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
              }
            }
          }
        }
      }
    }
  }
}
