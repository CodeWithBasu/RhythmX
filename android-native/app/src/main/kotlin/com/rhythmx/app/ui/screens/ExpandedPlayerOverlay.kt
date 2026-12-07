package com.rhythmx.app.ui.screens

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SurroundSound
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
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
import com.rhythmx.app.ui.theme.RhythmBackground

@Composable
fun ExpandedPlayerOverlay(
  visible: Boolean,
  playback: PlaybackSlice,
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
  onToggleLike: (SongDto) -> Unit,
  onToggleFollowArtist: (String) -> Unit,
  onDownloadSong: (SongDto) -> Unit,
  onShareSong: (Activity, SongDto) -> Unit,
  onPlaySongFromUpNext: (SongDto, List<SongDto>) -> Unit,
  onOpenQueue: () -> Unit,
  onOpenSleep: () -> Unit,
  onOpenControls: () -> Unit,
  onOpenParty: () -> Unit,
) {
  AnimatedVisibility(
    visible = visible && playback.currentSong != null,
    enter = slideInVertically { it } + fadeIn(),
    exit = slideOutVertically { it } + fadeOut(),
  ) {
    val song = playback.currentSong ?: return@AnimatedVisibility
    val artUrl = resolveUrl(song.imageUrl).takeIf { it.isNotBlank() }
    val isLiked = song.songKey in catalog.likedIds
    val isFollowed = song.resolvedArtist in catalog.followedArtists
    val context = LocalContext.current
    val activity = context as? Activity
    var headerDragY by remember { mutableFloatStateOf(0f) }

    Box(
      modifier = Modifier
        .fillMaxSize()
        .graphicsLayer { translationY = headerDragY.coerceAtLeast(0f) }
        .background(
          Brush.verticalGradient(
            colors = listOf(themeColors.heroTop, themeColors.surfaceTint, RhythmBackground, Color.Black),
          ),
        ),
    ) {
      Column(
        modifier = Modifier
          .fillMaxSize()
          .statusBarsPadding()
          .navigationBarsPadding()
          .verticalScroll(rememberScrollState()),
      ) {
        // Drag-to-minimize header handle + Mode switcher
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .pointerInput(Unit) {
              detectVerticalDragGestures(
                onDragEnd = {
                  if (headerDragY > 120f) onMinimize()
                  headerDragY = 0f
                },
                onDragCancel = { headerDragY = 0f },
              ) { _, dragAmount ->
                headerDragY = (headerDragY + dragAmount).coerceIn(0f, 380f)
              }
            },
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
              .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            IconButton(
              onClick = onMinimize,
              modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.08f)),
            ) {
              Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Minimize Player", tint = Color.White)
            }

            Row(
              modifier = Modifier
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.36f))
                .border(1.dp, Color.White.copy(alpha = 0.12f), CircleShape)
                .padding(4.dp),
              horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              PlayerViewMode.entries.forEach { mode ->
                val active = playback.playerViewMode == mode
                Box(
                  modifier = Modifier
                    .clip(CircleShape)
                    .background(if (active) themeColors.accent else Color.Transparent)
                    .clickable { onSetViewMode(mode) }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                ) {
                  Text(
                    text = mode.label,
                    color = if (active) Color(0xFF0A0A0D) else Color.White.copy(alpha = 0.72f),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                  )
                }
              }
            }

            IconButton(
              onClick = onOpenParty,
              modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(if (isPartyActive) themeColors.accent else Color.White.copy(alpha = 0.08f)),
            ) {
              Icon(
                Icons.Rounded.People,
                contentDescription = "Party Sync",
                tint = if (isPartyActive) Color(0xFF0A0A0D) else Color.White,
                modifier = Modifier.size(19.dp),
              )
            }
          }
        }

        // Main Interactive Stage (3D Art / 64-Band Audio Spectrum / Clickable LRCLIB Lyrics)
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 10.dp)
            .height(332.dp),
          contentAlignment = Alignment.Center,
        ) {
          AnimatedContent(
            targetState = playback.playerViewMode,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "stageSwitch",
          ) { mode ->
            when (mode) {
              PlayerViewMode.SONG -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                  TiltedArtwork3D(
                    imageUrl = artUrl,
                    title = song.cleanTitle,
                    isPlaying = playback.isPlaying,
                    is8DEnabled = playback.is8DEnabled,
                    accentColor = themeColors.accent,
                    modifier = Modifier.size(308.dp),
                  )
                }
              }

              PlayerViewMode.VISUALIZER -> {
                Column(
                  modifier = Modifier.fillMaxSize(),
                  verticalArrangement = Arrangement.Center,
                ) {
                  SpectrumVisualizerCanvas(
                    isPlaying = playback.isPlaying,
                    theme = catalog.visualizerTheme,
                    accentColor = themeColors.accent,
                  )
                  Spacer(Modifier.height(14.dp))
                  Row(
                    modifier = Modifier
                      .fillMaxWidth()
                      .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.Center,
                  ) {
                    VisualizerTheme.entries.forEach { vTheme ->
                      val selected = catalog.visualizerTheme == vTheme
                      Box(
                        modifier = Modifier
                          .padding(horizontal = 4.dp)
                          .clip(CircleShape)
                          .background(if (selected) themeColors.accent else Color.White.copy(alpha = 0.08f))
                          .clickable { onSetVisualizerTheme(vTheme) }
                          .padding(horizontal = 12.dp, vertical = 6.dp),
                      ) {
                        Text(
                          text = vTheme.label,
                          color = if (selected) Color(0xFF0A0A0D) else Color.White,
                          fontSize = 11.sp,
                          fontWeight = FontWeight.Bold,
                        )
                      }
                    }
                  }
                }
              }

              PlayerViewMode.LYRICS -> {
                LyricsStageView(
                  state = lyricsInsights,
                  accentColor = themeColors.accent,
                  onSeekToMs = onSeekToMs,
                )
              }
            }
          }

          // Floating Party Reactions overlay
          reactions.forEach { reaction ->
            Text(
              text = reaction.emoji,
              fontSize = 28.sp,
              modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = (reaction.xFraction * 240).dp, bottom = 24.dp),
            )
          }
        }

        // Track Heading + Expressive White Pill Action Buttons
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 6.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
              Text(
                text = song.cleanTitle,
                color = Color.White,
                fontSize = 24.sp,
                fontWeight = FontWeight.Black,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Spacer(Modifier.height(2.dp))
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                  text = song.resolvedArtist,
                  color = Color.White.copy(alpha = 0.72f),
                  fontSize = 15.sp,
                  fontWeight = FontWeight.SemiBold,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.weight(1f, fill = false),
                )
                Box(
                  modifier = Modifier
                    .clip(CircleShape)
                    .background(if (isFollowed) themeColors.accent else Color.White.copy(alpha = 0.1f))
                    .clickable { onToggleFollowArtist(song.resolvedArtist) }
                    .padding(horizontal = 10.dp, vertical = 3.dp),
                ) {
                  Text(
                    text = if (isFollowed) "Following" else "+ Follow",
                    color = if (isFollowed) Color(0xFF0A0A0D) else Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                  )
                }
              }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
              WhitePillIconButton(
                icon = Icons.Rounded.Download,
                contentDescription = "Download",
                onClick = { onDownloadSong(song) },
              )
              if (activity != null) {
                WhitePillIconButton(
                  icon = Icons.Rounded.Share,
                  contentDescription = "Share",
                  onClick = { onShareSong(activity, song) },
                )
              }
              WhitePillIconButton(
                icon = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                contentDescription = "Like",
                tint = if (isLiked) Color(0xFFE11D48) else Color(0xFF0A0A0D),
                onClick = { onToggleLike(song) },
              )
            }
          }

          Spacer(Modifier.height(16.dp))

          // Wavy Expressive Progress Bar
          WavyScrubber(
            positionMs = playback.positionMs,
            durationMs = playback.durationMs,
            isPlaying = playback.isPlaying,
            accentColor = themeColors.accent,
            onSeekToMs = onSeekToMs,
          )

          Spacer(Modifier.height(14.dp))

          // Transport Controls with Rotating 10-Lobed Scalloped Rosette
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            IconButton(onClick = onToggleShuffle) {
              Icon(
                Icons.Rounded.Shuffle,
                contentDescription = "Shuffle",
                tint = if (playback.shuffleEnabled) themeColors.accent else Color.White.copy(alpha = 0.65f),
                modifier = Modifier.size(24.dp),
              )
            }

            IconButton(onClick = onSkipPrevious, modifier = Modifier.size(48.dp)) {
              Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", tint = Color.White, modifier = Modifier.size(34.dp))
            }

            ScallopedRosettePlayButton(
              isPlaying = playback.isPlaying,
              isBuffering = playback.isBuffering,
              containerColor = themeColors.accent,
              iconColor = themeColors.onAccent,
              onClick = onTogglePlayPause,
            )

            IconButton(onClick = onSkipNext, modifier = Modifier.size(48.dp)) {
              Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = Color.White, modifier = Modifier.size(34.dp))
            }

            IconButton(onClick = onCycleRepeat) {
              val repeatActive = playback.repeatMode != Player.REPEAT_MODE_OFF
              Icon(
                imageVector = if (playback.repeatMode == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                contentDescription = "Repeat",
                tint = if (repeatActive) themeColors.accent else Color.White.copy(alpha = 0.65f),
                modifier = Modifier.size(24.dp),
              )
            }
          }

          Spacer(Modifier.height(16.dp))

          // Expressive Feature Toolbar
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(22.dp))
              .background(Color.White.copy(alpha = 0.06f))
              .padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            ToolbarChip(
              icon = Icons.Rounded.SurroundSound,
              label = "8D Audio",
              active = playback.is8DEnabled,
              accentColor = themeColors.accent,
              onClick = onToggle8D,
            )
            ToolbarChip(
              icon = Icons.Rounded.Speed,
              label = "${playback.playbackSpeed}x",
              active = playback.playbackSpeed != 1f,
              accentColor = themeColors.accent,
              onClick = onOpenControls,
            )
            ToolbarChip(
              icon = Icons.Rounded.Bedtime,
              label = if (playback.sleepRemainingSec > 0) "${playback.sleepRemainingSec / 60}m" else "Sleep",
              active = playback.sleepRemainingSec > 0,
              accentColor = themeColors.accent,
              onClick = onOpenSleep,
            )
            ToolbarChip(
              icon = Icons.Rounded.Lyrics,
              label = "Lyrics",
              active = playback.playerViewMode == PlayerViewMode.LYRICS,
              accentColor = themeColors.accent,
              onClick = {
                onSetViewMode(
                  if (playback.playerViewMode == PlayerViewMode.LYRICS) PlayerViewMode.SONG else PlayerViewMode.LYRICS,
                )
              },
            )
            ToolbarChip(
              icon = Icons.AutoMirrored.Rounded.QueueMusic,
              label = "Queue",
              active = false,
              accentColor = themeColors.accent,
              onClick = onOpenQueue,
            )
          }

          Spacer(Modifier.height(24.dp))

          // Below-the-Stage Track Insights & Wikipedia Bio
          TrackInsightsSection(
            song = song,
            lyricsInsights = lyricsInsights,
            accentColor = themeColors.accent,
          )

          // Up Next Preview
          val upNext = remember(playback.queue, song.songKey) {
            val idx = playback.queue.indexOfFirst { it.songKey == song.songKey }
            if (idx >= 0 && idx + 1 < playback.queue.size) playback.queue.drop(idx + 1).take(5) else emptyList()
          }
          if (upNext.isNotEmpty()) {
            Spacer(Modifier.height(22.dp))
            Text("Up Next in Queue", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
            Spacer(Modifier.height(10.dp))
            upNext.forEach { nextTrack ->
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(vertical = 4.dp)
                  .clip(RoundedCornerShape(16.dp))
                  .background(Color.White.copy(alpha = 0.05f))
                  .clickable { onPlaySongFromUpNext(nextTrack, playback.queue) }
                  .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                RhythmArtwork(
                  imageUrl = resolveUrl(nextTrack.imageUrl).takeIf { it.isNotBlank() },
                  title = nextTrack.cleanTitle,
                  accentColor = themeColors.accent,
                  modifier = Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)),
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                  Text(nextTrack.cleanTitle, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                  Text(nextTrack.resolvedArtist, color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
              }
            }
          }

          Spacer(Modifier.height(34.dp))
        }
      }
    }
  }
}

@Composable
private fun WhitePillIconButton(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  contentDescription: String,
  onClick: () -> Unit,
  tint: Color = Color(0xFF0A0A0D),
) {
  Box(
    modifier = Modifier
      .size(38.dp)
      .clip(CircleShape)
      .background(Color.White)
      .clickable(onClick = onClick),
    contentAlignment = Alignment.Center,
  ) {
    Icon(icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(19.dp))
  }
}

@Composable
private fun ToolbarChip(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  label: String,
  active: Boolean,
  accentColor: Color,
  onClick: () -> Unit,
) {
  Column(
    modifier = Modifier
      .clip(RoundedCornerShape(14.dp))
      .clickable(onClick = onClick)
      .padding(horizontal = 10.dp, vertical = 4.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Icon(
      imageVector = icon,
      contentDescription = label,
      tint = if (active) accentColor else Color.White.copy(alpha = 0.72f),
      modifier = Modifier.size(20.dp),
    )
    Spacer(Modifier.height(3.dp))
    Text(
      text = label,
      color = if (active) accentColor else Color.White.copy(alpha = 0.65f),
      fontSize = 10.sp,
      fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
    )
  }
}

@Composable
private fun LyricsStageView(
  state: LyricsInsightsSlice,
  accentColor: Color,
  onSeekToMs: (Long) -> Unit,
) {
  val listState = rememberLazyListState()

  LaunchedEffect(state.activeLyricIndex) {
    if (state.activeLyricIndex >= 0 && state.activeLyricIndex < state.lyrics.size) {
      listState.animateScrollToItem((state.activeLyricIndex - 1).coerceAtLeast(0))
    }
  }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .clip(RoundedCornerShape(28.dp))
      .background(Color.Black.copy(alpha = 0.38f))
      .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(28.dp))
      .padding(horizontal = 18.dp, vertical = 14.dp),
    contentAlignment = Alignment.Center,
  ) {
    when {
      state.isLoadingLyrics -> CircularProgressIndicator(color = accentColor)
      state.lyrics.isEmpty() -> {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
          Icon(Icons.Rounded.Lyrics, contentDescription = null, tint = accentColor, modifier = Modifier.size(34.dp))
          Spacer(Modifier.height(10.dp))
          Text(
            text = "No synchronized lyrics found on LRCLIB for this track yet.",
            color = Color.White.copy(alpha = 0.65f),
            fontSize = 14.sp,
            textAlign = TextAlign.Center,
          )
        }
      }

      else -> {
        LazyColumn(
          state = listState,
          modifier = Modifier.fillMaxSize(),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          itemsIndexed(state.lyrics) { idx, line ->
            val isActive = idx == state.activeLyricIndex
            Text(
              text = line.text,
              color = when {
                !state.isSynced -> Color.White.copy(alpha = 0.9f)
                isActive -> accentColor
                else -> Color.White.copy(alpha = 0.44f)
              },
              fontSize = if (isActive) 20.sp else 16.sp,
              fontWeight = if (isActive) FontWeight.Black else FontWeight.SemiBold,
              lineHeight = 25.sp,
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .clickable(enabled = state.isSynced && line.timeSec >= 0.0) {
                  onSeekToMs((line.timeSec * 1000.0).toLong())
                }
                .padding(vertical = 3.dp, horizontal = 4.dp),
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
  lyricsInsights: LyricsInsightsSlice,
  accentColor: Color,
) {
  val insights = lyricsInsights.insights
  val context = LocalContext.current

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(24.dp))
      .background(Color.White.copy(alpha = 0.05f))
      .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(24.dp))
      .padding(18.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = accentColor, modifier = Modifier.size(18.dp))
      Text("About Track & Artist", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
    }

    if (lyricsInsights.isLoadingInsights) {
      Text("Fetching iTunes & Wikipedia notes...", color = Color.White.copy(alpha = 0.55f), fontSize = 13.sp)
    } else {
      val metaChips = buildList {
        insights?.albumName?.let { add("Album: $it") }
        insights?.genre?.let { add(it) }
        insights?.releaseYear?.let { add(it) }
        add("Language: ${song.language}")
        if (!song.mood.isNullOrBlank()) add("Mood: ${song.mood}")
      }
      Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        metaChips.forEach { label ->
          Box(
            modifier = Modifier
              .clip(CircleShape)
              .background(Color.White.copy(alpha = 0.08f))
              .padding(horizontal = 10.dp, vertical = 5.dp),
          ) {
            Text(label, color = Color.White.copy(alpha = 0.88f), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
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
      } else {
        Text(
          text = "Streamed in high-definition audio directly by RhythmX Native Engine.",
          color = Color.White.copy(alpha = 0.6f),
          fontSize = 13.sp,
        )
      }
    }
  }
}
