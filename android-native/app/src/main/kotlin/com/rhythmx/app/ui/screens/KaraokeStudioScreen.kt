package com.rhythmx.app.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rhythmx.app.audio.ProgenitorReverbPreset
import com.rhythmx.app.model.KaraokeMatcher
import com.rhythmx.app.model.SongDto
import com.rhythmx.app.ui.AudioSettingsSlice
import com.rhythmx.app.ui.KaraokeSourceType
import com.rhythmx.app.ui.LyricsInsightsSlice
import com.rhythmx.app.ui.PlaybackSlice
import com.rhythmx.app.ui.components.RhythmArtwork
import com.rhythmx.app.ui.components.ScallopedRosettePlayButton
import com.rhythmx.app.ui.components.WavyScrubber
import com.rhythmx.app.ui.components.formatTimeSec
import com.rhythmx.app.ui.theme.DynamicThemeColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

// Expensive Borderless Luxury Palette blended with Song Artwork Colors
private val ObsidianNoir = Color(0xFF060409)
private val SheetNoir = Color(0xFF0F0A14)
private val RoyalRuby = Color(0xFF9F1239)
private val ImperialPlum = Color(0xFF331048)
private val ChampagneGold = Color(0xFFEBC56D)
private val IvorySilk = Color(0xFFFAF6EE)

/**
 * RhythmX Borderless Pure-TUNE Sing Studio:
 * - Seamless `DstIn` blended hero banner infused with the song's extracted luxury palette
 * - Zero borders anywhere — tactile glass fills, color washes, and soft shadow depth only
 * - Exact Song-Playing transport style (`WavyScrubber`, `ScallopedRosettePlayButton`,
 *   `78×56dp` squircle Skip buttons, borderless utility dock)
 * - Strictly `TUNE` only (verified studio instrumental or 1024-pt STFT vocal eradication to 10.5 kHz).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KaraokeStudioScreen(
  playback: PlaybackSlice,
  audioSettings: AudioSettingsSlice,
  lyricsInsights: LyricsInsightsSlice,
  themeColors: DynamicThemeColors,
  positionMsFlow: StateFlow<Long>,
  durationMsFlow: StateFlow<Long>,
  resolveUrl: (String?) -> String,
  onTogglePlayPause: () -> Unit,
  onSkipPrevious: () -> Unit,
  onSkipNext: () -> Unit,
  onSeekToMs: (Long) -> Unit,
  onSelectKaraokeTrack: (SongDto) -> Unit,
  onSelectDspFallback: () -> Unit,
  onRetryAiSeparation: () -> Unit,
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

  // Expensive blended palette fusing the track's artwork tones with deep jewel obsidian
  val blendPrimary = remember(themeColors.accent) { lerp(RoyalRuby, themeColors.accent, 0.45f) }
  val blendDeep = remember(themeColors.heroTop) { lerp(ObsidianNoir, themeColors.heroTop, 0.58f) }
  val blendPlum = remember(themeColors.heroMid) { lerp(ImperialPlum, themeColors.heroMid, 0.42f) }
  val glassChip = Color.White.copy(alpha = 0.11f)
  val dockSurface = Color.White.copy(alpha = 0.08f)

  val inf = rememberInfiniteTransition(label = "blend_banner_aura")
  val auraPhase by inf.animateFloat(
    initialValue = 0f,
    targetValue = (2f * PI).toFloat(),
    animationSpec = infiniteRepeatable(tween(12000, easing = LinearEasing), RepeatMode.Restart),
    label = "blend_aura_phase",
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
    KaraokeSourceType.AI_INSTRUMENTAL -> "TUNE · AI INSTRUMENTAL"
    KaraokeSourceType.AI_PREPARING -> if (playback.karaokeAiError != null) "AI FAILED · TAP" else "AI PREPARING…"
    KaraokeSourceType.SEARCHING -> "FINDING TUNE…"
    KaraokeSourceType.INSTRUMENTAL -> playback.karaokeLabel.ifBlank { "PURE INSTRUMENTAL" }.uppercase()
    else -> "TUNE · STFT FILTER"
  }

  Box(modifier = Modifier.fillMaxSize().background(ObsidianNoir)) {
    // Full-screen rich jewel blend canvas (dynamic song hue + ruby + plum + gold)
    Canvas(modifier = Modifier.fillMaxSize()) {
      drawRect(
        Brush.verticalGradient(
          colorStops = arrayOf(
            0.00f to blendDeep,
            0.40f to lerp(blendPlum, ObsidianNoir, 0.55f),
            0.78f to lerp(blendDeep, ObsidianNoir, 0.80f),
            1.00f to ObsidianNoir,
          ),
        ),
      )
      val c1 = Offset(size.width * (0.20f + 0.14f * cos(auraPhase)), size.height * 0.22f)
      val c2 = Offset(size.width * (0.84f - 0.12f * sin(auraPhase)), size.height * 0.44f)
      val c3 = Offset(size.width * 0.46f, size.height * (0.88f + 0.05f * cos(auraPhase)))
      drawCircle(Brush.radialGradient(listOf(blendPrimary.copy(alpha = 0.52f), Color.Transparent), c1, size.width * 0.96f), size.width * 0.96f, c1)
      drawCircle(Brush.radialGradient(listOf(blendPlum.copy(alpha = 0.56f), Color.Transparent), c2, size.width * 0.92f), size.width * 0.92f, c2)
      drawCircle(Brush.radialGradient(listOf(ChampagneGold.copy(alpha = 0.18f), Color.Transparent), c3, size.width * 0.82f), size.width * 0.82f, c3)
    }

    // Seamless full-bleed artwork dissolving invisibly into the jewel backdrop (zero seam!)
    if (song != null) {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(336.dp)
          .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
          .drawWithContent {
            drawContent()
            drawRect(
              brush = Brush.verticalGradient(
                colorStops = arrayOf(
                  0.00f to Color.Black,
                  0.38f to Color.Black.copy(alpha = 0.82f),
                  0.72f to Color.Black.copy(alpha = 0.28f),
                  1.00f to Color.Transparent,
                ),
              ),
              blendMode = BlendMode.DstIn,
            )
          },
      ) {
        RhythmArtwork(
          imageUrl = resolveUrl(song.imageUrl),
          title = song.cleanTitle,
          artistHint = song.resolvedArtist,
          accentColor = blendPrimary,
          decodeSizePx = 1000,
          modifier = Modifier.fillMaxSize().graphicsLayer { alpha = 0.72f },
        )
        // Soft color-grade tint unifying artwork with the expensive palette
        Box(
          modifier = Modifier
            .fillMaxSize()
            .background(
              Brush.verticalGradient(
                listOf(
                  ObsidianNoir.copy(alpha = 0.42f),
                  blendPrimary.copy(alpha = 0.18f),
                  blendPlum.copy(alpha = 0.48f),
                ),
              ),
            ),
        )
      }
    }

    Column(
      modifier = Modifier
        .fillMaxSize()
        .statusBarsPadding()
        .navigationBarsPadding(),
    ) {
      // 1. Borderless Floating Header & Blended Hero Title
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(214.dp),
      ) {
        if (song != null) {
          Text(
            text = song.cleanTitle.uppercase(),
            color = Color.White.copy(alpha = 0.06f),
            fontSize = 68.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 2.sp,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Clip,
            modifier = Modifier
              .align(Alignment.BottomCenter)
              .padding(bottom = 18.dp),
          )
        }

        // Top Bar (100% borderless frosted circles + live TUNE pill)
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 10.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Box(
            modifier = Modifier
              .size(40.dp)
              .clip(CircleShape)
              .background(Color.Black.copy(alpha = 0.34f))
              .clickable(onClick = onDismiss),
            contentAlignment = Alignment.Center,
          ) {
            Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Close Sing Studio", tint = IvorySilk, modifier = Modifier.size(24.dp))
          }

          Row(
            modifier = Modifier
              .clip(CircleShape)
              .background(Color.Black.copy(alpha = 0.38f))
              .clickable { showControlsSheet = true }
              .padding(horizontal = 14.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
          ) {
            if (playback.karaokeIsSearching) {
              CircularProgressIndicator(color = ChampagneGold, strokeWidth = 1.6.dp, modifier = Modifier.size(10.dp))
            } else {
              Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = ChampagneGold, modifier = Modifier.size(13.dp))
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
              .size(40.dp)
              .clip(CircleShape)
              .background(Color.Black.copy(alpha = 0.34f))
              .clickable { if (song != null) onShareCard(song) },
            contentAlignment = Alignment.Center,
          ) {
            Icon(Icons.Rounded.Share, contentDescription = "Share Card", tint = IvorySilk, modifier = Modifier.size(17.dp))
          }
        }

        if (song != null) {
          Column(
            modifier = Modifier
              .align(Alignment.BottomStart)
              .fillMaxWidth()
              .padding(horizontal = 24.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
          ) {
            Text(
              text = song.cleanTitle,
              style = TextStyle(
                color = Color.White,
                fontSize = 28.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = (-0.5).sp,
                shadow = Shadow(
                  color = Color.Black.copy(alpha = 0.85f),
                  offset = Offset(0f, 5f),
                  blurRadius = 18f,
                ),
              ),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = song.resolvedArtist,
              style = TextStyle(
                color = ChampagneGold,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.3.sp,
                shadow = Shadow(
                  color = Color.Black.copy(alpha = 0.78f),
                  offset = Offset(0f, 2f),
                  blurRadius = 10f,
                ),
              ),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }

      if (secondsToStart in 0.0..6.0) {
        val lit = when {
          secondsToStart <= 0.8 -> 4
          secondsToStart <= 1.8 -> 3
          secondsToStart <= 3.0 -> 2
          else -> 1
        }
        Row(
          modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
          horizontalArrangement = Arrangement.Center,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text("SING IN  ", color = ChampagneGold, fontSize = 9.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
          for (d in 1..4) {
            Box(
              modifier = Modifier
                .padding(horizontal = 4.dp)
                .size(if (d <= lit) 8.dp else 5.dp)
                .clip(CircleShape)
                .background(if (d <= lit) ChampagneGold else Color.White.copy(alpha = 0.22f)),
            )
          }
        }
      }

      // 2. Seamless Alpha-Masked Floating 3D Shadow Lyrics
      Box(
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth()
          .padding(horizontal = 24.dp),
        contentAlignment = Alignment.Center,
      ) {
        when {
          playback.karaokeSourceType == KaraokeSourceType.AI_PREPARING -> {
            val aiErr = playback.karaokeAiError
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(14.dp),
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(26.dp))
                .background(Color.Black.copy(alpha = 0.34f))
                .padding(horizontal = 24.dp, vertical = 28.dp),
            ) {
              if (aiErr == null) {
                CircularProgressIndicator(
                  color = ChampagneGold,
                  strokeWidth = 2.6.dp,
                  modifier = Modifier.size(38.dp),
                )
                Text(
                  text = playback.karaokeAiStage.ifBlank { "Removing vocals with AI…" },
                  color = Color.White,
                  fontSize = 15.5.sp,
                  fontWeight = FontWeight.Bold,
                  textAlign = TextAlign.Center,
                )
                Box(
                  modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.14f)),
                ) {
                  Box(
                    modifier = Modifier
                      .fillMaxWidth(playback.karaokeAiProgress.coerceIn(0.03f, 1f))
                      .height(5.dp)
                      .clip(CircleShape)
                      .background(Brush.horizontalGradient(listOf(blendPrimary, ChampagneGold))),
                  )
                }
                Text(
                  text = "Creating a 100% pure studio instrumental locked to your synced lyrics. Cached forever after this!",
                  color = IvorySilk.copy(alpha = 0.60f),
                  fontSize = 12.sp,
                  textAlign = TextAlign.Center,
                  lineHeight = 17.sp,
                )
              } else {
                Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = ChampagneGold, modifier = Modifier.size(34.dp))
                Text(
                  text = "AI Separation Paused",
                  color = Color.White,
                  fontSize = 18.sp,
                  fontWeight = FontWeight.ExtraBold,
                )
                Text(
                  text = aiErr,
                  color = IvorySilk.copy(alpha = 0.62f),
                  fontSize = 12.sp,
                  textAlign = TextAlign.Center,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                  Box(
                    modifier = Modifier
                      .clip(CircleShape)
                      .background(IvorySilk)
                      .clickable(onClick = onRetryAiSeparation)
                      .padding(horizontal = 18.dp, vertical = 10.dp),
                  ) {
                    Text("Retry AI Tune", color = ObsidianNoir, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                  }
                  Box(
                    modifier = Modifier
                      .clip(CircleShape)
                      .background(Color.White.copy(alpha = 0.12f))
                      .clickable(onClick = onSelectDspFallback)
                      .padding(horizontal = 16.dp, vertical = 10.dp),
                  ) {
                    Text("STFT Filter", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                  }
                }
              }
            }
          }

          lyricsInsights.isLoadingLyrics -> Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            CircularProgressIndicator(color = ChampagneGold, strokeWidth = 2.dp, modifier = Modifier.size(30.dp))
            Text("Preparing synced lyrics…", color = IvorySilk.copy(alpha = 0.65f), fontSize = 13.sp)
          }

          lyrics.isEmpty() -> Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
              .clip(RoundedCornerShape(24.dp))
              .background(Color.White.copy(alpha = 0.06f))
              .padding(24.dp),
          ) {
            Icon(Icons.Rounded.Mic, contentDescription = null, tint = ChampagneGold, modifier = Modifier.size(30.dp))
            Text(
              if (playback.karaokeIsSearching) "Preparing Pure Tuning…" else "Tuning Stage Ready",
              color = Color.White,
              fontSize = 19.sp,
              fontWeight = FontWeight.ExtraBold,
            )
            Text(
              "No synced lyrics are available for this track yet. Sing freely with the pure tune.",
              color = IvorySilk.copy(alpha = 0.60f),
              fontSize = 12.5.sp,
              textAlign = TextAlign.Center,
            )
          }

          else -> LazyColumn(
            state = listState,
            contentPadding = PaddingValues(top = 60.dp, bottom = 84.dp),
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
                idx == activeIdx + 1 -> 0.56f
                else -> 0.25f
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
                        color = Color.Black.copy(alpha = 0.85f),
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
                          brush = Brush.horizontalGradient(listOf(ChampagneGold, IvorySilk, blendPrimary)),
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

      // 3. Exact Song-Playing Style Controls (100% Borderless — WavyScrubber + Squircle Skips + ScallopedRosettePlayButton)
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 22.dp)
          .padding(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        // Exact Wavy Scrubber from ExpandedPlayerOverlay
        WavyScrubber(
          positionMs = sampledPosMs,
          durationMs = sampledDurMs,
          isPlaying = playback.isPlaying && !playback.karaokeIsSearching,
          accentColor = Color.White.copy(alpha = 0.94f),
          onSeekToMs = onSeekToMs,
        )

        // Exact Playback Trio from ExpandedPlayerOverlay (Squircle Prev | Scalloped Rosette Play | Squircle Next)
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterHorizontally),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Box(
            modifier = Modifier
              .width(78.dp)
              .height(56.dp)
              .clip(RoundedCornerShape(20.dp))
              .background(glassChip)
              .clickable(onClick = onSkipPrevious),
            contentAlignment = Alignment.Center,
          ) {
            Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", tint = Color.White, modifier = Modifier.size(28.dp))
          }

          ScallopedRosettePlayButton(
            isPlaying = playback.isPlaying,
            isBuffering = playback.isBuffering || playback.karaokeIsSearching,
            containerColor = IvorySilk,
            iconColor = Color(0xFF120408),
            onClick = onTogglePlayPause,
            size = 76.dp,
          )

          Box(
            modifier = Modifier
              .width(78.dp)
              .height(56.dp)
              .clip(RoundedCornerShape(20.dp))
              .background(glassChip)
              .clickable(onClick = onSkipNext),
            contentAlignment = Alignment.Center,
          ) {
            Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = Color.White, modifier = Modifier.size(28.dp))
          }
        }

        // Exact Rounded-14dp Borderless Utility Toolbar + Detached Solid Tune Circle
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(
            modifier = Modifier
              .clip(RoundedCornerShape(14.dp))
              .background(dockSurface)
              .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Box(
              modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onJumpToBestPart),
              contentAlignment = Alignment.Center,
            ) {
              Icon(Icons.Rounded.AutoAwesome, contentDescription = "Best Part", tint = ChampagneGold, modifier = Modifier.size(20.dp))
            }
            Box(
              modifier = Modifier
                .height(40.dp)
                .clip(RoundedCornerShape(10.dp))
                .clickable { onAdjustLyricOffset(-500L) }
                .padding(horizontal = 10.dp),
              contentAlignment = Alignment.Center,
            ) {
              Text("-0.5s", color = IvorySilk.copy(alpha = 0.88f), fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
            Box(
              modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onResyncLyrics),
              contentAlignment = Alignment.Center,
            ) {
              Icon(Icons.Rounded.Refresh, contentDescription = "Reset lyric sync", tint = IvorySilk.copy(alpha = 0.88f), modifier = Modifier.size(19.dp))
            }
            Box(
              modifier = Modifier
                .height(40.dp)
                .clip(RoundedCornerShape(10.dp))
                .clickable { onAdjustLyricOffset(500L) }
                .padding(horizontal = 10.dp),
              contentAlignment = Alignment.Center,
            ) {
              Text("+0.5s", color = IvorySilk.copy(alpha = 0.88f), fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
          }

          Box(
            modifier = Modifier
              .size(44.dp)
              .clip(CircleShape)
              .background(IvorySilk)
              .clickable { showControlsSheet = true },
            contentAlignment = Alignment.Center,
          ) {
            Icon(Icons.Rounded.Tune, contentDescription = "Tune search & controls", tint = ObsidianNoir, modifier = Modifier.size(21.dp))
          }
        }
      }
    }
  }

  if (showControlsSheet) {
    ModalBottomSheet(
      onDismissRequest = { showControlsSheet = false },
      containerColor = SheetNoir,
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

        // Manual Instrumental / Karaoke Search Box (borderless filled surface)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("SEARCH ANY TUNE / INSTRUMENTAL", color = ChampagneGold, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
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
                focusedBorderColor = Color.Transparent,
                unfocusedBorderColor = Color.Transparent,
                focusedContainerColor = Color.White.copy(alpha = 0.08f),
                unfocusedContainerColor = Color.White.copy(alpha = 0.06f),
              ),
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.weight(1f),
            )
            Box(
              modifier = Modifier
                .size(50.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Brush.linearGradient(listOf(blendPrimary, ChampagneGold)))
                .clickable { onSearchKaraokeTracks(customTuneQuery) },
              contentAlignment = Alignment.Center,
            ) {
              if (playback.karaokeIsManualSearching) {
                CircularProgressIndicator(color = ObsidianNoir, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
              } else {
                Icon(Icons.Rounded.Search, contentDescription = "Search tune", tint = ObsidianNoir, modifier = Modifier.size(22.dp))
              }
            }
          }
        }

        val listedTracks = remember(playback.karaokeCandidates, playback.karaokeSearchResults) {
          (playback.karaokeSearchResults + playback.karaokeCandidates).distinctBy { it.songKey }
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("TUNING SOURCE", color = ChampagneGold, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)

          val aiSelected = playback.karaokeSourceType == KaraokeSourceType.AI_INSTRUMENTAL
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(14.dp))
              .background(if (aiSelected) blendPrimary.copy(alpha = 0.34f) else Color.White.copy(alpha = 0.07f))
              .clickable {
                onRetryAiSeparation()
                showControlsSheet = false
              }
              .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text("AI Instrumental (UVR MDX-Net)", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
              Text("Zero vocals · exact lyric sync · cached offline", color = ChampagneGold.copy(alpha = 0.86f), fontSize = 11.sp)
            }
            if (aiSelected) {
              Spacer(modifier = Modifier.width(8.dp))
              Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = ChampagneGold, modifier = Modifier.size(18.dp))
            }
          }

          if (listedTracks.isEmpty() && !playback.karaokeIsSearching) {
            Text(
              "No studio instrumental cover found on catalog — use AI Instrumental above for the exact song beat with vocals removed.",
              color = IvorySilk.copy(alpha = 0.56f),
              fontSize = 11.5.sp,
              lineHeight = 16.sp,
            )
          } else {
            listedTracks.forEach { cand ->
              val isSelected = playback.karaokeSourceType == KaraokeSourceType.INSTRUMENTAL &&
                playback.karaokeActiveTrack?.songKey == cand.songKey
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(14.dp))
                  .background(if (isSelected) blendPrimary.copy(alpha = 0.34f) else Color.White.copy(alpha = 0.05f))
                  .clickable {
                    onSelectKaraokeTrack(cand)
                    showControlsSheet = false
                  }
                  .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                  Text(cand.cleanTitle, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                  val durLabel = if (cand.duration > 0.0) " · ${formatTimeSec(cand.duration.toLong())}" else ""
                  Text("${cand.resolvedArtist}$durLabel", color = ChampagneGold.copy(alpha = 0.85f), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
              .background(if (dspSelected) blendPrimary.copy(alpha = 0.34f) else Color.White.copy(alpha = 0.05f))
              .clickable { onSelectDspFallback() }
              .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text("Pure STFT Isolation (Real-Time)", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
              Text("Center + sibilance vocal eradication up to 10.5 kHz", color = IvorySilk.copy(alpha = 0.56f), fontSize = 11.sp)
            }
            if (dspSelected) {
              Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = ChampagneGold, modifier = Modifier.size(18.dp))
            }
          }
        }

        if (playback.karaokeSourceType == KaraokeSourceType.DSP_FALLBACK) {
          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
              Text("VOCAL ERADICATION · ${(playback.karaokeVocalCut * 100).toInt()}%", color = ChampagneGold, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
              Box(
                modifier = Modifier
                  .clip(CircleShape)
                  .background(if (playback.karaokeBassPreserve) ChampagneGold.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.07f))
                  .clickable(onClick = onToggleBassPreserve)
                  .padding(horizontal = 11.dp, vertical = 5.dp),
              ) {
                Text(if (playback.karaokeBassPreserve) "Bass Lock ON" else "Bass Lock OFF", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
              }
            }
            Slider(
              value = playback.karaokeVocalCut,
              onValueChange = onSetVocalCut,
              valueRange = 0f..1f,
              colors = SliderDefaults.colors(
                thumbColor = IvorySilk,
                activeTrackColor = blendPrimary,
                inactiveTrackColor = Color.White.copy(alpha = 0.14f),
              ),
            )
          }
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text("TEMPO & STAGE ECHO", color = ChampagneGold, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(0.85f to "0.85×", 1.0f to "1×", 1.1f to "1.1×").forEach { (spd, lbl) ->
              val sel = abs(playback.playbackSpeed - spd) < 0.04f
              Box(
                modifier = Modifier
                  .weight(1f)
                  .clip(RoundedCornerShape(14.dp))
                  .background(if (sel) IvorySilk else Color.White.copy(alpha = 0.07f))
                  .clickable { onSetPlaybackSpeed(spd) }
                  .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
              ) {
                Text(lbl, color = if (sel) ObsidianNoir else Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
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
                  .clip(RoundedCornerShape(14.dp))
                  .background(if (sel) blendPrimary else Color.White.copy(alpha = 0.07f))
                  .clickable { onSetReverbPreset(preset) }
                  .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
              ) {
                Text(lbl, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
              }
            }
          }
        }
      }
    }
  }
}
