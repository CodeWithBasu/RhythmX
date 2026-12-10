package com.rhythmx.app.ui.screens

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import com.rhythmx.app.model.DynamicPaletteMode
import com.rhythmx.app.model.FloatingReaction
import com.rhythmx.app.model.PlayerViewMode
import com.rhythmx.app.model.SongDto
import com.rhythmx.app.model.VisualizerTheme
import com.rhythmx.app.ui.CatalogSlice
import com.rhythmx.app.ui.LyricsInsightsSlice
import com.rhythmx.app.ui.PlaybackSlice
import com.rhythmx.app.ui.components.RhythmArtwork
import com.rhythmx.app.ui.components.ScallopedRosettePlayButton
import com.rhythmx.app.ui.components.SpectrumVisualizerCanvas
import com.rhythmx.app.ui.components.TiltedArtwork3D
import com.rhythmx.app.ui.components.WavyScrubber
import com.rhythmx.app.ui.theme.DynamicThemeColors
import com.rhythmx.app.ui.theme.GlowMeshBackground
import com.rhythmx.app.ui.theme.RhythmDarkInk
import com.rhythmx.app.ui.theme.RhythmRed
import com.rhythmx.app.ui.theme.RhythmRose
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun ExpandedPlayerOverlay(
  visible: Boolean,
  playback: PlaybackSlice,
  positionMsFlow: StateFlow<Long> = MutableStateFlow(0L),
  durationMsFlow: StateFlow<Long> = MutableStateFlow(0L),
  catalog: CatalogSlice,
  lyricsInsights: LyricsInsightsSlice,
  reactions: List<FloatingReaction>,
  isPartyActive: Boolean,
  themeColors: DynamicThemeColors,
  resolveUrl: (String?) -> String,
  onMinimize: () -> Unit,
  onSetViewMode: (PlayerViewMode) -> Unit,
  onSetVisualizerTheme: (VisualizerTheme) -> Unit,
  onTogglePlayPause: () -> Unit,
  onSeekToMs: (Long) -> Unit,
  onSkipPrevious: () -> Unit,
  onSkipNext: () -> Unit,
  onToggleShuffle: () -> Unit,
  onCycleRepeat: () -> Unit,
  onToggle8D: () -> Unit,
  onToggleMute: () -> Unit,
  onCycleSpeed: () -> Unit,
  onToggleLike: (SongDto) -> Unit,
  onToggleFollowArtist: (String) -> Unit,
  onDownloadSong: (SongDto) -> Unit,
  onShareSong: (Activity, SongDto) -> Unit,
  onPlaySongFromUpNext: (SongDto, List<SongDto>) -> Unit,
  onOpenQueue: () -> Unit,
  onOpenSleep: () -> Unit,
  onOpenControls: () -> Unit,
  onOpenParty: () -> Unit,
  onOpenSongDna: () -> Unit = {},
  onOpenArtist: (String) -> Unit = {},
  onAdjustLyricOffset: (Long) -> Unit = {},
  onResyncLyrics: (Boolean) -> Unit = {},
) {
  AnimatedVisibility(
    visible = visible && playback.currentSong != null,
    enter = slideInVertically { it / 6 } + fadeIn(),
    exit = slideOutVertically { it / 6 } + fadeOut(),
  ) {
    val song = playback.currentSong ?: return@AnimatedVisibility
    val artUrl = resolveUrl(song.imageUrl).takeIf { it.isNotBlank() }
    val isLiked = song.songKey in catalog.likedIds
    val isFollowed = song.resolvedArtist in catalog.followedArtists
    val context = LocalContext.current
    val activity = context as? Activity
    val scrollState = rememberScrollState()
    val lyricsListState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val dismissThresholdPx = with(density) { 92.dp.toPx() }
    var rawDragY by remember { mutableFloatStateOf(0f) }
    var settleJob by remember { mutableStateOf<Job?>(null) }

    LaunchedEffect(visible) {
      if (visible) {
        settleJob?.cancel()
        rawDragY = 0f
      }
    }

    fun settleOrDismiss(velocityY: Float) {
      val cur = rawDragY
      if (cur <= 0f) return
      if (cur >= dismissThresholdPx || (velocityY > 480f && cur > 24f)) {
        settleJob?.cancel()
        rawDragY = 0f
        onMinimize()
      } else {
        settleJob?.cancel()
        settleJob = scope.launch {
          Animatable(cur).animateTo(
            targetValue = 0f,
            animationSpec = spring(dampingRatio = 0.84f, stiffness = 380f),
          ) {
            rawDragY = value
          }
        }
      }
    }

    Box(
      modifier = Modifier
        .fillMaxSize()
        .pointerInput(scrollState, lyricsListState, playback.playerViewMode, dismissThresholdPx) {
          awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val canPullAtStart = scrollState.value == 0 &&
              (playback.playerViewMode != PlayerViewMode.LYRICS ||
                (lyricsListState.firstVisibleItemIndex == 0 && lyricsListState.firstVisibleItemScrollOffset == 0))
            if (!canPullAtStart && rawDragY <= 0f) return@awaitEachGesture

            val startX = down.position.x
            val startY = down.position.y
            var isSheetPull = false
            var lastY = startY
            val tracker = VelocityTracker()
            tracker.addPosition(down.uptimeMillis, down.position)

            while (true) {
              val event = awaitPointerEvent(PointerEventPass.Initial)
              val change = event.changes.firstOrNull { it.id == down.id } ?: break
              if (!change.pressed) {
                if (isSheetPull) settleOrDismiss(tracker.calculateVelocity().y)
                break
              }
              val dx = change.position.x - startX
              val dyTotal = change.position.y - startY
              val stepY = change.position.y - lastY
              lastY = change.position.y
              tracker.addPosition(change.uptimeMillis, change.position)

              if (!isSheetPull) {
                if (dyTotal > 18f && dyTotal > abs(dx) * 1.15f) {
                  isSheetPull = true
                  settleJob?.cancel()
                  rawDragY = (dyTotal - 18f).coerceAtLeast(0f)
                  change.consume()
                } else if (abs(dx) > 24f || dyTotal < -20f) {
                  break
                }
              } else {
                change.consume()
                rawDragY = (rawDragY + stepY).coerceAtLeast(0f)
              }
            }
          }
        }
        .graphicsLayer {
          val drag = rawDragY
          val pullFrac = (drag / (dismissThresholdPx * 2.4f)).coerceIn(0f, 1f)
          translationY = drag
          val sc = 1f - (pullFrac * 0.06f)
          scaleX = sc
          scaleY = sc
          shape = RoundedCornerShape((pullFrac * 30f).dp)
          clip = drag > 0f
        }
        .background(Color(0xFF090306)),
    ) {
      // Exact album-derived background (`GlowMeshBackground` or 3-stop gradient stage glow)
      if (catalog.paletteMode == DynamicPaletteMode.GLOW) {
        GlowMeshBackground(orbColors = themeColors.orbColors)
      } else {
        val topState = animateColorAsState(themeColors.heroTop, tween(450), label = "epHeroTop")
        val midState = animateColorAsState(themeColors.heroMid, tween(450), label = "epHeroMid")
        val botState = animateColorAsState(themeColors.heroBottom, tween(450), label = "epHeroBot")
        val glowState = animateColorAsState(themeColors.shadowColor, tween(450), label = "epHeroGlow")
        Canvas(modifier = Modifier.fillMaxSize()) {
          drawRect(
            brush = Brush.verticalGradient(
              colors = listOf(topState.value, midState.value, botState.value),
            ),
          )
          drawRect(
            brush = Brush.radialGradient(
              colors = listOf(glowState.value.copy(alpha = 0.36f), Color.Transparent),
              center = Offset(size.width * 0.42f, size.height * 0.34f),
              radius = size.width * 0.85f,
            ),
          )
        }
      }

      Column(
        modifier = Modifier
          .fillMaxSize()
          .statusBarsPadding()
          .navigationBarsPadding()
          .verticalScroll(scrollState),
      ) {
        // Top Header: Minimize Circle | Frosted [Song | Visualizer | Lyrics] | Party Circle
        Column(
          modifier = Modifier.fillMaxWidth(),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          Box(
            modifier = Modifier
              .padding(top = 8.dp)
              .width(42.dp)
              .height(4.dp)
              .clip(CircleShape)
              .background(Color.White.copy(alpha = 0.25f)),
          )

          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Box(
              modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.34f))
                .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                .clickable(onClick = onMinimize),
              contentAlignment = Alignment.Center,
            ) {
              Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Minimize", tint = Color.White)
            }

            // Frosted Mode Switcher: Song | Visualizer | Lyrics (1:1 L5405)
            Row(
              modifier = Modifier
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.36f))
                .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                .padding(4.dp),
              horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
              val modes = listOf(
                Triple(PlayerViewMode.SONG, "Song", Icons.Rounded.MusicNote),
                Triple(PlayerViewMode.VISUALIZER, "Visualizer", Icons.Rounded.AutoAwesome),
                Triple(PlayerViewMode.LYRICS, "Lyrics", Icons.Rounded.Lyrics),
              )
              modes.forEach { (mode, label, icon) ->
                val active = playback.playerViewMode == mode
                Row(
                  modifier = Modifier
                    .clip(CircleShape)
                    .background(if (active) Color.White.copy(alpha = 0.22f) else Color.Transparent)
                    .clickable { onSetViewMode(mode) }
                    .padding(horizontal = 11.dp, vertical = 6.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                  Icon(icon, contentDescription = null, tint = if (active) Color.White else Color.White.copy(alpha = 0.65f), modifier = Modifier.size(14.dp))
                  Text(
                    text = label,
                    color = if (active) Color.White else Color.White.copy(alpha = 0.65f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                  )
                }
              }
            }

            Box(
              modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(if (isPartyActive) RhythmRed else Color.Black.copy(alpha = 0.34f))
                .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                .clickable(onClick = onOpenParty),
              contentAlignment = Alignment.Center,
            ) {
              Icon(Icons.Rounded.People, contentDescription = "Party Sync", tint = Color.White, modifier = Modifier.size(19.dp))
            }
          }
        }

        // Main Interactive Stage (Persistent 64-Band Spectrum + Foreground 3D Art or Karaoke Lyrics)
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 4.dp)
            .height(312.dp),
          contentAlignment = Alignment.Center,
        ) {
          // Persistent Spectrum Canvas in Song & Visualizer modes; clean backdrop in Lyrics mode
          val specAlpha = when (playback.playerViewMode) {
            PlayerViewMode.VISUALIZER -> 1.0f
            PlayerViewMode.SONG -> 0.22f
            PlayerViewMode.LYRICS -> 0f
          }
          if (specAlpha > 0f) {
            SpectrumVisualizerCanvas(
              isPlaying = playback.isPlaying,
              theme = catalog.visualizerTheme,
              alphaMultiplier = specAlpha,
              modifier = Modifier.align(Alignment.BottomCenter),
            )
          }

          if (playback.playerViewMode == PlayerViewMode.SONG) {
            TiltedArtwork3D(
              imageUrl = artUrl,
              title = song.cleanTitle,
              isPlaying = playback.isPlaying,
              is8DEnabled = playback.is8DEnabled,
              accentColor = themeColors.accent,
              shadowColor = themeColors.shadowColor,
              onSkipNext = onSkipNext,
              onSkipPrevious = onSkipPrevious,
              onTogglePlayPause = onTogglePlayPause,
              onDoubleTapLike = { if (!isLiked) onToggleLike(song) },
              modifier = Modifier.size(286.dp),
            )
          } else if (playback.playerViewMode == PlayerViewMode.LYRICS) {
            LyricsStageView(
              state = lyricsInsights,
              onSeekToMs = onSeekToMs,
              onAdjustOffset = onAdjustLyricOffset,
              onResync = onResyncLyrics,
              listState = lyricsListState,
            )
          }

          reactions.forEach { reaction ->
            Text(
              text = reaction.emoji,
              fontSize = 28.sp,
              modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = (reaction.xFraction * 240).dp, bottom = 20.dp),
            )
          }
        }

        // Controls Deck (`maxWidth` container matching L5553)
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp),
          verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          // Row 1: Artwork Thumb + Track Title & Artist + Exact White Action Pill Trio
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(
              modifier = Modifier.weight(1f).padding(end = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Box(
                modifier = Modifier
                  .size(56.dp)
                  .clip(RoundedCornerShape(16.dp))
                  .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(16.dp)),
              ) {
                RhythmArtwork(
                  imageUrl = artUrl,
                  title = song.cleanTitle,
                  accentColor = themeColors.accent,
                  modifier = Modifier.fillMaxSize(),
                )
              }

              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = song.cleanTitle,
                  color = Color.White,
                  fontSize = 18.sp,
                  fontWeight = FontWeight.Bold,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text = buildString {
                    append(song.resolvedArtist)
                    lyricsInsights.insights?.albumName?.let { append(" • $it") }
                  },
                  color = Color.White.copy(alpha = 0.74f),
                  fontSize = 12.sp,
                  fontWeight = FontWeight.Medium,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.clickable {
                    val artistName = song.resolvedArtist.trim()
                    if (artistName.isNotBlank() && !artistName.equals("Unknown Artist", true)) {
                      onOpenArtist(artistName)
                    } else {
                      scope.launch { scrollState.animateScrollTo(scrollState.maxValue) }
                    }
                  },
                )
              }
            }

            // Exact White Action Pills: White Circle Download + Joined Split [Share | Heart Like] (L5600)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
              val dlProgress = catalog.downloadingSongKeys[song.songKey.removePrefix("dl-")]
              val isDownloaded = catalog.downloadedSongs.any {
                it.songKey == "dl-${song.songKey.removePrefix("dl-")}" || it.songKey == song.songKey
              }
              Box(
                modifier = Modifier
                  .size(40.dp)
                  .clip(CircleShape)
                  .background(Color.White)
                  .clickable { onDownloadSong(song) },
                contentAlignment = Alignment.Center,
              ) {
                when {
                  dlProgress != null -> CircularProgressIndicator(
                    progress = { dlProgress.coerceIn(0.05f, 1f) },
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.2.dp,
                    color = RhythmRed,
                    trackColor = RhythmDarkInk.copy(alpha = 0.16f),
                  )
                  isDownloaded -> Icon(
                    Icons.Rounded.Check,
                    contentDescription = "Downloaded",
                    tint = Color(0xFF15803D),
                    modifier = Modifier.size(19.dp),
                  )
                  else -> Icon(
                    Icons.Rounded.Download,
                    contentDescription = "Download",
                    tint = RhythmDarkInk,
                    modifier = Modifier.size(18.dp),
                  )
                }
              }

              Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                Box(
                  modifier = Modifier
                    .height(40.dp)
                    .clip(RoundedCornerShape(topStart = 20.dp, bottomStart = 20.dp, topEnd = 6.dp, bottomEnd = 6.dp))
                    .background(Color.White)
                    .clickable { if (activity != null) onShareSong(activity, song) }
                    .padding(horizontal = 13.dp),
                  contentAlignment = Alignment.Center,
                ) {
                  Icon(Icons.Rounded.Share, contentDescription = "Share", tint = RhythmDarkInk, modifier = Modifier.size(17.dp))
                }

                Box(
                  modifier = Modifier
                    .height(40.dp)
                    .clip(RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp, topEnd = 20.dp, bottomEnd = 20.dp))
                    .background(Color.White)
                    .clickable { onToggleLike(song) }
                    .padding(horizontal = 13.dp),
                  contentAlignment = Alignment.Center,
                ) {
                  Icon(
                    imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = "Like",
                    tint = if (isLiked) Color(0xFFE11D48) else RhythmDarkInk,
                    modifier = Modifier.size(18.dp),
                  )
                }
              }
            }
          }

          // Row 2: Crisp White Wavy Scrubber + Side-by-Side Timestamps
          WavyScrubberSlot(
            positionMsFlow = positionMsFlow,
            durationMsFlow = durationMsFlow,
            isPlaying = playback.isPlaying,
            accentColor = Color.White.copy(alpha = 0.94f),
            onSeekToMs = onSeekToMs,
          )

          // Row 3: Exact Playback Trio (Glass Squircle Prev | White Scalloped Rosette Play/Pause | Squircle Next)
          Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Box(
              modifier = Modifier
                .width(78.dp)
                .height(56.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(Color.White.copy(alpha = 0.12f))
                .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(20.dp))
                .clickable(onClick = onSkipPrevious),
              contentAlignment = Alignment.Center,
            ) {
              Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", tint = Color.White, modifier = Modifier.size(28.dp))
            }

            ScallopedRosettePlayButton(
              isPlaying = playback.isPlaying,
              isBuffering = playback.isBuffering,
              containerColor = Color.White,
              iconColor = RhythmDarkInk,
              onClick = onTogglePlayPause,
              size = 76.dp,
            )

            Box(
              modifier = Modifier
                .width(78.dp)
                .height(56.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(Color.White.copy(alpha = 0.12f))
                .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(20.dp))
                .clickable(onClick = onSkipNext),
              contentAlignment = Alignment.Center,
            ) {
              Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = Color.White, modifier = Modifier.size(28.dp))
            }
          }

          // Quick Studio Pills (SOUND | 8D AUDIO | 1x) + Visualizer Palette Capsule matching `final_step_169.png`
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
          ) {
            QuickGlassPill(
              icon = if (playback.isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
              label = if (playback.isMuted) "MUTED" else "SOUND",
              active = playback.isMuted,
              onClick = onToggleMute,
            )
            QuickGlassPill(
              icon = Icons.Rounded.Headphones,
              label = if (playback.is8DEnabled) "8D AUDIO ON" else "8D AUDIO OFF",
              active = playback.is8DEnabled,
              onClick = onToggle8D,
            )
            QuickGlassPill(
              icon = Icons.Rounded.Speed,
              label = "${playback.playbackSpeed}x",
              active = playback.playbackSpeed != 1f,
              onClick = onCycleSpeed,
            )
          }

          if (playback.playerViewMode == PlayerViewMode.VISUALIZER) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.35f))
                .border(1.dp, Color.White.copy(alpha = 0.12f), CircleShape)
                .padding(4.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              VisualizerTheme.entries.forEach { t ->
                val selected = catalog.visualizerTheme == t
                Box(
                  modifier = Modifier
                    .weight(1f)
                    .clip(CircleShape)
                    .background(if (selected) Color.White else Color.Transparent)
                    .clickable { onSetVisualizerTheme(t) }
                    .padding(vertical = 7.dp),
                  contentAlignment = Alignment.Center,
                ) {
                  Text(
                    text = t.label.uppercase(),
                    color = if (selected) RhythmDarkInk else Color.White.copy(alpha = 0.7f),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                  )
                }
              }
            }
          }

          // Row 4: Rounded-14dp Utility Toolbar + Detached Solid White More Circle (L5740)
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(
              modifier = Modifier
                .clip(RoundedCornerShape(14.dp))
                .background(Color.Black.copy(alpha = 0.28f))
                .border(1.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(14.dp))
                .padding(4.dp),
              horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
              UtilitySquareButton(
                icon = Icons.AutoMirrored.Rounded.QueueMusic,
                active = false,
                onClick = onOpenQueue,
              )
              UtilitySquareButton(
                icon = Icons.Rounded.Bedtime,
                active = playback.sleepRemainingSec > 0,
                badge = if (playback.sleepRemainingSec > 0) "${(playback.sleepRemainingSec / 60).coerceAtLeast(1)}m" else null,
                onClick = onOpenSleep,
              )
              UtilitySquareButton(
                icon = Icons.Rounded.Lyrics,
                active = playback.playerViewMode == PlayerViewMode.LYRICS,
                onClick = {
                  onSetViewMode(
                    if (playback.playerViewMode == PlayerViewMode.LYRICS) PlayerViewMode.VISUALIZER else PlayerViewMode.LYRICS,
                  )
                },
              )
              UtilitySquareButton(
                icon = Icons.Rounded.Shuffle,
                active = playback.shuffleEnabled,
                onClick = onToggleShuffle,
              )
              UtilitySquareButton(
                icon = if (playback.repeatMode == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                active = playback.repeatMode != Player.REPEAT_MODE_OFF,
                onClick = onCycleRepeat,
              )
            }

            Box(
              modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(Color.White)
                .clickable(onClick = onOpenControls),
              contentAlignment = Alignment.Center,
            ) {
              Icon(Icons.Rounded.MoreVert, contentDescription = "More Studio Options", tint = RhythmDarkInk, modifier = Modifier.size(21.dp))
            }
          }

          // Quick actions row: Song & Artist scroll pill + Song DNA slide-up sheet
          Row(
            modifier = Modifier.align(Alignment.CenterHorizontally),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Box(
              modifier = Modifier
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.1f))
                .border(1.dp, Color.White.copy(alpha = 0.15f), CircleShape)
                .clickable { scope.launch { scrollState.animateScrollTo(scrollState.maxValue) } }
                .padding(horizontal = 14.dp, vertical = 7.dp),
            ) {
              Text("Song & Artist ↓", color = Color.White.copy(alpha = 0.88f), fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
            Box(
              modifier = Modifier
                .clip(CircleShape)
                .background(themeColors.accent.copy(alpha = 0.22f))
                .border(1.dp, themeColors.accent.copy(alpha = 0.45f), CircleShape)
                .clickable(onClick = onOpenSongDna)
                .padding(horizontal = 14.dp, vertical = 7.dp),
            ) {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = themeColors.accent, modifier = Modifier.size(13.dp))
                Text("Song DNA", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
              }
            }
          }

          Spacer(Modifier.height(8.dp))

          // Below-the-Stage Track Details & Artist Bio + Follow toggle
          TrackInsightsSection(
            song = song,
            isFollowed = isFollowed,
            lyricsInsights = lyricsInsights,
            accentColor = themeColors.accent,
            onToggleFollow = { onToggleFollowArtist(song.resolvedArtist) },
            onOpenSongDna = onOpenSongDna,
          )

          // Up Next Queue
          val upNext = remember(playback.queue, song.songKey) {
            val idx = playback.queue.indexOfFirst { it.songKey == song.songKey }
            if (idx >= 0 && idx + 1 < playback.queue.size) playback.queue.drop(idx + 1).take(5) else emptyList()
          }
          if (upNext.isNotEmpty()) {
            Text("Up Next", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            upNext.forEach { nextTrack ->
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(20.dp))
                  .background(Color.White.copy(alpha = 0.06f))
                  .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(20.dp))
                  .clickable { onPlaySongFromUpNext(nextTrack, playback.queue) }
                  .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                RhythmArtwork(
                  imageUrl = resolveUrl(nextTrack.imageUrl).takeIf { it.isNotBlank() },
                  title = nextTrack.cleanTitle,
                  accentColor = themeColors.accent,
                  modifier = Modifier.size(42.dp).clip(CircleShape),
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                  Text(nextTrack.cleanTitle, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                  Text(nextTrack.resolvedArtist, color = Color.White.copy(alpha = 0.62f), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
              }
            }
          }

          Spacer(Modifier.height(26.dp))
        }
      }
    }
  }
}

@Composable
private fun QuickGlassPill(
  icon: ImageVector,
  label: String,
  active: Boolean,
  onClick: () -> Unit,
) {
  Row(
    modifier = Modifier
      .clip(CircleShape)
      .background(if (active) Brush.horizontalGradient(listOf(RhythmRed, RhythmRose)) else Brush.horizontalGradient(listOf(Color.White.copy(alpha = 0.08f), Color.White.copy(alpha = 0.08f))))
      .border(1.dp, Color.White.copy(alpha = if (active) 0.4f else 0.14f), CircleShape)
      .clickable(onClick = onClick)
      .padding(horizontal = 11.dp, vertical = 6.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(5.dp),
  ) {
    Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
    Text(label, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.4.sp)
  }
}

@Composable
private fun UtilitySquareButton(
  icon: ImageVector,
  active: Boolean,
  badge: String? = null,
  onClick: () -> Unit,
) {
  Box(
    modifier = Modifier
      .size(40.dp)
      .clip(RoundedCornerShape(10.dp))
      .background(if (active) Color.White else Color.Transparent)
      .clickable(onClick = onClick),
    contentAlignment = Alignment.Center,
  ) {
    Icon(
      imageVector = icon,
      contentDescription = null,
      tint = if (active) RhythmDarkInk else Color.White.copy(alpha = 0.88f),
      modifier = Modifier.size(18.dp),
    )
    if (badge != null) {
      Box(
        modifier = Modifier
          .align(Alignment.TopEnd)
          .padding(2.dp)
          .clip(CircleShape)
          .background(RhythmRose)
          .padding(horizontal = 3.dp),
      ) {
        Text(badge, color = Color.White, fontSize = 8.sp, fontWeight = FontWeight.Bold)
      }
    }
  }
}

@Composable
private fun LyricsStageView(
  state: LyricsInsightsSlice,
  onSeekToMs: (Long) -> Unit,
  onAdjustOffset: (Long) -> Unit = {},
  onResync: (Boolean) -> Unit = {},
  listState: LazyListState = rememberLazyListState(),
) {
  LaunchedEffect(state.activeLyricIndex, state.lyrics.size, state.snapScrollToken) {
    if (state.activeLyricIndex >= 0 && state.activeLyricIndex < state.lyrics.size) {
      val viewportH = listState.layoutInfo.viewportSize.height
      val centerOffset = if (viewportH > 0) -((viewportH * 0.28f).roundToInt()) else 0
      listState.animateScrollToItem(index = state.activeLyricIndex, scrollOffset = centerOffset)
    }
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .padding(horizontal = 8.dp, vertical = 4.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = when {
          state.isLoadingLyrics -> "SYNCING LYRICS..."
          state.lyrics.isNotEmpty() -> {
            val prov = state.lyricsProvider?.uppercase()?.let { " • $it" }.orEmpty()
            "SYNCED LYRICS$prov"
          }
          else -> "LIVE LYRICS"
        },
        color = Color.White.copy(alpha = 0.65f),
        fontSize = 10.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.8.sp,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f).padding(end = 8.dp),
      )

      if (state.isSynced && state.lyrics.isNotEmpty()) {
        Row(
          modifier = Modifier.wrapContentWidth(unbounded = false),
          horizontalArrangement = Arrangement.spacedBy(5.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Box(
            modifier = Modifier
              .clip(CircleShape)
              .background(Color.White.copy(alpha = 0.12f))
              .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape)
              .clickable { onAdjustOffset(-500L) }
              .padding(horizontal = 8.dp, vertical = 4.dp),
          ) {
            Text(
              text = "-0.5s",
              color = Color.White,
              fontSize = 10.sp,
              fontWeight = FontWeight.SemiBold,
              maxLines = 1,
              softWrap = false,
            )
          }
          Row(
            modifier = Modifier
              .clip(CircleShape)
              .background(Color.White.copy(alpha = if (state.lyricOffsetMs != 0L) 0.24f else 0.14f))
              .border(1.dp, Color.White.copy(alpha = 0.18f), CircleShape)
              .clickable { onResync(false) }
              .padding(horizontal = 9.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Icon(Icons.Rounded.Refresh, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
            val label = if (state.lyricOffsetMs != 0L) {
              val sign = if (state.lyricOffsetMs > 0) "+" else ""
              "Re-sync (${sign}${state.lyricOffsetMs / 1000.0}s)"
            } else {
              "Re-sync"
            }
            Text(
              text = label,
              color = Color.White,
              fontSize = 10.sp,
              fontWeight = FontWeight.SemiBold,
              maxLines = 1,
              softWrap = false,
            )
          }
          Box(
            modifier = Modifier
              .clip(CircleShape)
              .background(Color.White.copy(alpha = 0.12f))
              .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape)
              .clickable { onAdjustOffset(500L) }
              .padding(horizontal = 8.dp, vertical = 4.dp),
          ) {
            Text(
              text = "+0.5s",
              color = Color.White,
              fontSize = 10.sp,
              fontWeight = FontWeight.SemiBold,
              maxLines = 1,
              softWrap = false,
            )
          }
        }
      }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
      when {
        state.isLoadingLyrics -> CircularProgressIndicator(color = Color.White)
        state.lyrics.isEmpty() -> Text(
          text = "No timed lyrics found for this song yet.",
          color = Color.White.copy(alpha = 0.6f),
          fontSize = 15.sp,
          textAlign = TextAlign.Start,
          modifier = Modifier.fillMaxWidth(),
        )
        else -> LazyColumn(
          state = listState,
          modifier = Modifier.fillMaxSize(),
          contentPadding = PaddingValues(top = 24.dp, bottom = 92.dp),
          verticalArrangement = Arrangement.spacedBy(13.dp),
        ) {
          itemsIndexed(
            items = state.lyrics,
            key = { idx, line -> "${idx}_${line.timeSec}_${line.text.hashCode()}" },
            contentType = { _, _ -> "lyric_line" },
          ) { idx, line ->
            val isCurrent = idx == state.activeLyricIndex
            val near = state.activeLyricIndex >= 0 && kotlin.math.abs(idx - state.activeLyricIndex) <= 2
            Text(
              text = line.text,
              color = when {
                !state.isSynced -> Color.White.copy(alpha = 0.9f)
                isCurrent -> Color.White
                near -> Color.White.copy(alpha = 0.45f)
                else -> Color.White.copy(alpha = 0.22f)
              },
              fontSize = when {
                isCurrent -> 22.sp
                near -> 17.sp
                else -> 14.sp
              },
              fontWeight = if (isCurrent) FontWeight.ExtraBold else FontWeight.Bold,
              lineHeight = if (isCurrent) 29.sp else 23.sp,
              modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = state.isSynced && line.timeSec >= 0.0) {
                  val seekTargetMs = ((line.timeSec * 1000.0).toLong() - state.lyricOffsetMs).coerceAtLeast(0L)
                  onSeekToMs(seekTargetMs)
                }
                .padding(vertical = 2.dp),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun TrackInsightsSection(
  song: SongDto,
  isFollowed: Boolean,
  lyricsInsights: LyricsInsightsSlice,
  accentColor: Color,
  onToggleFollow: () -> Unit,
  onOpenSongDna: () -> Unit = {},
) {
  val insights = lyricsInsights.insights
  val context = LocalContext.current

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(24.dp))
      .background(Color.White.copy(alpha = 0.06f))
      .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(24.dp))
      .padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = accentColor, modifier = Modifier.size(18.dp))
        Text("About Track & Artist", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
      }
      Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
          modifier = Modifier
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.12f))
            .border(1.dp, accentColor.copy(alpha = 0.4f), CircleShape)
            .clickable(onClick = onOpenSongDna)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        ) {
          Text("DNA", color = accentColor, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
        Box(
          modifier = Modifier
            .clip(CircleShape)
            .background(if (isFollowed) Brush.horizontalGradient(listOf(RhythmRed, RhythmRose)) else Brush.horizontalGradient(listOf(Color.White.copy(alpha = 0.1f), Color.White.copy(alpha = 0.1f))))
            .clickable(onClick = onToggleFollow)
            .padding(horizontal = 12.dp, vertical = 4.dp),
        ) {
          Text(if (isFollowed) "Following" else "+ Follow", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
      }
    }

    if (lyricsInsights.isLoadingInsights) {
      Text("Fetching iTunes & Wikipedia notes...", color = Color.White.copy(alpha = 0.55f), fontSize = 12.sp)
    } else {
      val chips = buildList {
        insights?.albumName?.let { add("Album: $it") }
        insights?.genre?.let { add(it) }
        insights?.releaseYear?.let { add(it) }
        add(song.language)
        if (!song.mood.isNullOrBlank()) add(song.mood)
      }
      Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        chips.forEach { label ->
          Box(
            modifier = Modifier
              .clip(CircleShape)
              .background(Color.White.copy(alpha = 0.08f))
              .padding(horizontal = 10.dp, vertical = 4.dp),
          ) {
            Text(label, color = Color.White.copy(alpha = 0.85f), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
          }
        }
      }

      val bio = insights?.artistBio
      if (!bio.isNullOrBlank()) {
        Text(
          text = bio,
          color = Color.White.copy(alpha = 0.72f),
          fontSize = 13.sp,
          lineHeight = 19.sp,
          maxLines = 5,
          overflow = TextOverflow.Ellipsis,
        )
        val wiki = insights.wikiUrl
        if (!wiki.isNullOrBlank()) {
          Row(
            modifier = Modifier
              .clip(CircleShape)
              .clickable {
                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(wiki))) }
              }
              .padding(vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Text("Read on Wikipedia", color = accentColor, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, tint = accentColor, modifier = Modifier.size(13.dp))
          }
        }
      }
    }
  }
}

@Composable
private fun WavyScrubberSlot(
  positionMsFlow: StateFlow<Long>,
  durationMsFlow: StateFlow<Long>,
  isPlaying: Boolean,
  accentColor: Color,
  onSeekToMs: (Long) -> Unit,
) {
  val posMs by positionMsFlow.collectAsState()
  val durMs by durationMsFlow.collectAsState()
  WavyScrubber(
    positionMs = posMs,
    durationMs = durMs,
    isPlaying = isPlaying,
    accentColor = accentColor,
    onSeekToMs = onSeekToMs,
  )
}
