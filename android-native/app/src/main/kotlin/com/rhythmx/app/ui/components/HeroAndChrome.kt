package com.rhythmx.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.WifiOff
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import com.rhythmx.app.model.AppTab
import com.rhythmx.app.model.HomeCategory
import com.rhythmx.app.model.SongDto
import com.rhythmx.app.ui.theme.RhythmSurfaceGlass
import kotlinx.coroutines.delay
import kotlin.math.absoluteValue
import kotlin.math.roundToInt

/**
 * Category filter strip + GPU-interpolated HorizontalPager hero showcase with constant 6dp spacing,
 * parallax scale/opacity depth, and hands-free 5s auto-advance (paused while dragging).
 */
@Composable
fun HeroMoodCarousel(
  songs: List<SongDto>,
  activeCategory: HomeCategory,
  currentSongKey: String?,
  isPlaying: Boolean,
  accentColor: Color,
  resolveUrl: (String?) -> String,
  onSelectCategory: (HomeCategory) -> Unit,
  onPlaySong: (SongDto, List<SongDto>) -> Unit,
  modifier: Modifier = Modifier,
) {
  val featured = remember(songs) { songs.take(8) }
  val pagerState = rememberPagerState(pageCount = { featured.size.coerceAtLeast(1) })

  LaunchedEffect(activeCategory, featured.size) {
    if (featured.isNotEmpty() && pagerState.currentPage >= featured.size) {
      pagerState.scrollToPage(0)
    }
  }

  LaunchedEffect(featured.size, pagerState.isScrollInProgress) {
    if (featured.size <= 1 || pagerState.isScrollInProgress) return@LaunchedEffect
    while (true) {
      delay(5000L)
      if (!pagerState.isScrollInProgress && featured.size > 1) {
        val next = (pagerState.currentPage + 1) % featured.size
        pagerState.animateScrollToPage(next)
      }
    }
  }

  Column(modifier = modifier.fillMaxWidth()) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState())
        .padding(horizontal = 18.dp, vertical = 8.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      HomeCategory.entries.forEach { cat ->
        val selected = cat == activeCategory
        val pillBg by animateColorAsState(
          targetValue = if (selected) Color.White else Color.White.copy(alpha = 0.08f),
          label = "heroCatBg",
        )
        Box(
          modifier = Modifier
            .clip(CircleShape)
            .background(pillBg)
            .clickable { onSelectCategory(cat) }
            .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
          Text(
            text = cat.label,
            color = if (selected) Color(0xFF0A0A0D) else Color.White.copy(alpha = 0.85f),
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
          )
        }
      }
    }

    if (featured.isEmpty()) {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 24.dp, vertical = 14.dp)
          .height(220.dp)
          .clip(RoundedCornerShape(28.dp))
          .background(Color.White.copy(alpha = 0.05f)),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = "No tracks match ${activeCategory.label} yet.",
          color = Color.White.copy(alpha = 0.65f),
          fontSize = 14.sp,
        )
      }
      return
    }

    HorizontalPager(
      state = pagerState,
      contentPadding = PaddingValues(horizontal = 42.dp),
      pageSpacing = 6.dp,
      beyondViewportPageCount = 2,
      modifier = Modifier
        .fillMaxWidth()
        .padding(top = 6.dp),
    ) { page ->
      val song = featured[page]
      val isActiveTrack = currentSongKey == song.songKey
      val artUrl = resolveUrl(song.imageUrl).takeIf { it.isNotBlank() }

      Box(
        modifier = Modifier
          .fillMaxWidth()
          .aspectRatio(1.06f)
          .graphicsLayer {
            val offset = ((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction).absoluteValue
            val clamped = offset.coerceIn(0f, 1f)
            val scale = lerp(1f, 0.88f, clamped)
            scaleX = scale
            scaleY = scale
            alpha = lerp(1f, 0.66f, clamped)
            shadowElevation = if (clamped < 0.25f) 24.dp.toPx() else 6.dp.toPx()
            shape = RoundedCornerShape(28.dp)
            clip = true
          }
          .clickable { onPlaySong(song, featured) },
      ) {
        RhythmArtwork(
          imageUrl = artUrl,
          title = song.cleanTitle,
          accentColor = accentColor,
          modifier = Modifier.fillMaxSize(),
        )

        Box(
          modifier = Modifier
            .fillMaxSize()
            .background(
              Brush.verticalGradient(
                colors = listOf(
                  Color.Transparent,
                  Color.Black.copy(alpha = 0.22f),
                  Color.Black.copy(alpha = 0.84f),
                ),
              ),
            ),
        )

        Row(
          modifier = Modifier
            .align(Alignment.BottomStart)
            .fillMaxWidth()
            .padding(18.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            if (!song.mood.isNullOrBlank()) {
              Text(
                text = song.mood.uppercase(),
                color = accentColor,
                fontSize = 10.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 1.sp,
              )
              Spacer(Modifier.height(2.dp))
            }
            Text(
              text = song.cleanTitle,
              color = Color.White,
              fontSize = 19.sp,
              fontWeight = FontWeight.ExtraBold,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = song.resolvedArtist,
              color = Color.White.copy(alpha = 0.72f),
              fontSize = 13.sp,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }

          Box(
            modifier = Modifier
              .size(46.dp)
              .clip(CircleShape)
              .background(if (isActiveTrack && isPlaying) accentColor else Color.White)
              .clickable { onPlaySong(song, featured) },
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = if (isActiveTrack && isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
              contentDescription = "Play ${song.cleanTitle}",
              tint = Color(0xFF0A0A0D),
              modifier = Modifier.size(26.dp),
            )
          }
        }
      }
    }

    if (featured.size > 1) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(top = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        repeat(featured.size) { index ->
          val active = pagerState.currentPage == index
          Box(
            modifier = Modifier
              .padding(horizontal = 3.dp)
              .height(6.dp)
              .width(if (active) 18.dp else 6.dp)
              .clip(CircleShape)
              .background(if (active) accentColor else Color.White.copy(alpha = 0.28f)),
          )
        }
      }
    }
  }
}

/**
 * Tactile floating Mini Player with circular artwork radial progress ring, rubber-band drag-down
 * dismissal, live spectrum badge, and direct tap expansion.
 */
@Composable
fun MiniPlayerBar(
  song: SongDto,
  isPlaying: Boolean,
  progress: Float,
  accentColor: Color,
  isLiked: Boolean,
  artUrl: String?,
  onTogglePlay: () -> Unit,
  onToggleLike: () -> Unit,
  onExpand: () -> Unit,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var dragOffsetY by remember { mutableFloatStateOf(0f) }
  val animatedY by animateFloatAsState(
    targetValue = dragOffsetY,
    animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
    label = "miniDragY",
  )
  val haptics = LocalHapticFeedback.current

  Box(
    modifier = modifier
      .fillMaxWidth()
      .padding(horizontal = 12.dp)
      .graphicsLayer {
        translationY = animatedY
        alpha = (1f - (animatedY / 260f)).coerceIn(0.2f, 1f)
      }
      .pointerInput(Unit) {
        detectVerticalDragGestures(
          onDragEnd = {
            if (dragOffsetY > 110f) {
              haptics.performHapticFeedback(HapticFeedbackType.LongPress)
              dragOffsetY = 0f
              onDismiss()
            } else {
              dragOffsetY = 0f
            }
          },
          onDragCancel = { dragOffsetY = 0f },
        ) { _, dragAmount ->
          dragOffsetY = (dragOffsetY + dragAmount * 0.85f).coerceIn(-14f, 190f)
        }
      }
      .clip(RoundedCornerShape(22.dp))
      .background(RhythmSurfaceGlass)
      .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(22.dp))
      .clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = null,
        onClick = onExpand,
      )
      .padding(horizontal = 10.dp, vertical = 8.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(
        modifier = Modifier.size(46.dp),
        contentAlignment = Alignment.Center,
      ) {
        RhythmArtwork(
          imageUrl = artUrl,
          title = song.cleanTitle,
          accentColor = accentColor,
          modifier = Modifier
            .size(38.dp)
            .clip(CircleShape),
        )
        Canvas(modifier = Modifier.fillMaxSize()) {
          val stroke = 2.6.dp.toPx()
          drawArc(
            color = Color.White.copy(alpha = 0.16f),
            startAngle = 0f,
            sweepAngle = 360f,
            useCenter = false,
            style = Stroke(width = stroke),
          )
          drawArc(
            color = accentColor,
            startAngle = -90f,
            sweepAngle = 360f * progress.coerceIn(0f, 1f),
            useCenter = false,
            style = Stroke(width = stroke, cap = StrokeCap.Round),
          )
        }
      }

      Spacer(Modifier.width(12.dp))

      Column(modifier = Modifier.weight(1f)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(
            text = song.cleanTitle,
            color = Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
          )
          if (isPlaying) {
            Icon(
              imageVector = Icons.Rounded.GraphicEq,
              contentDescription = null,
              tint = accentColor,
              modifier = Modifier.size(14.dp),
            )
          }
        }
        Text(
          text = song.resolvedArtist,
          color = Color.White.copy(alpha = 0.65f),
          fontSize = 12.sp,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }

      IconButton(onClick = onToggleLike, modifier = Modifier.size(36.dp)) {
        Icon(
          imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
          contentDescription = "Like",
          tint = if (isLiked) Color(0xFFFB7185) else Color.White.copy(alpha = 0.72f),
          modifier = Modifier.size(20.dp),
        )
      }

      Spacer(Modifier.width(2.dp))

      Box(
        modifier = Modifier
          .size(38.dp)
          .clip(CircleShape)
          .background(accentColor)
          .clickable(onClick = onTogglePlay),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
          contentDescription = if (isPlaying) "Pause" else "Play",
          tint = Color(0xFF0A0A0D),
          modifier = Modifier.size(22.dp),
        )
      }
    }
  }
}

private data class NavTabSpec(
  val tab: AppTab,
  val icon: ImageVector,
)

private val NAV_TABS = listOf(
  NavTabSpec(AppTab.HOME, Icons.Rounded.Home),
  NavTabSpec(AppTab.SEARCH, Icons.Rounded.Search),
  NavTabSpec(AppTab.LIBRARY, Icons.Rounded.LibraryMusic),
  NavTabSpec(AppTab.CREATE, Icons.Rounded.AddCircle),
  NavTabSpec(AppTab.LIKED, Icons.Rounded.Favorite),
)

/**
 * Floating translucent Material 3 navigation dock that auto-retracts cleanly while scrolling
 * down and restores immediately when scrolling up or switching focus.
 */
@Composable
fun AutoCollapsingBottomDock(
  activeTab: AppTab,
  likedCount: Int,
  isVisible: Boolean,
  isOffline: Boolean,
  accentColor: Color,
  onSelectTab: (AppTab) -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier
      .fillMaxWidth()
      .navigationBarsPadding()
      .padding(horizontal = 16.dp, vertical = 10.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    AnimatedVisibility(visible = isOffline, enter = fadeIn(), exit = fadeOut()) {
      Row(
        modifier = Modifier
          .padding(bottom = 8.dp)
          .clip(CircleShape)
          .background(Color(0xFF7F1D1D))
          .padding(horizontal = 12.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Icon(Icons.Rounded.WifiOff, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
        Text("Offline Mode • Local Studio Ready", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
      }
    }

    AnimatedVisibility(
      visible = isVisible,
      enter = slideInVertically { it } + fadeIn(),
      exit = slideOutVertically { it } + fadeOut(),
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(30.dp))
          .background(Color(0xEB14141A))
          .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(30.dp))
          .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        NAV_TABS.forEach { item ->
          val selected = item.tab == activeTab
          Column(
            modifier = Modifier
              .weight(1f)
              .clip(RoundedCornerShape(22.dp))
              .background(if (selected) accentColor.copy(alpha = 0.16f) else Color.Transparent)
              .clickable { onSelectTab(item.tab) }
              .padding(vertical = 7.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            Box {
              Icon(
                imageVector = item.icon,
                contentDescription = item.tab.label,
                tint = if (selected) accentColor else Color.White.copy(alpha = 0.62f),
                modifier = Modifier.size(21.dp),
              )
              if (item.tab == AppTab.LIKED && likedCount > 0) {
                Box(
                  modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFFB7185)),
                )
              }
            }
            Spacer(Modifier.height(2.dp))
            Text(
              text = item.tab.label,
              color = if (selected) accentColor else Color.White.copy(alpha = 0.62f),
              fontSize = 10.sp,
              fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
              maxLines = 1,
            )
          }
        }
      }
    }
  }
}
