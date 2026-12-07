package com.rhythmx.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import com.rhythmx.app.model.AppTab
import com.rhythmx.app.model.HomeCategory
import com.rhythmx.app.model.SongDto
import com.rhythmx.app.ui.theme.RhythmDarkInk
import com.rhythmx.app.ui.theme.RhythmHeart
import com.rhythmx.app.ui.theme.RhythmRed
import com.rhythmx.app.ui.theme.RhythmRose
import com.rhythmx.app.ui.theme.RhythmSurfaceGlass
import kotlinx.coroutines.delay
import kotlin.math.absoluteValue

data class FloatingMenuTileSpec(
  val label: String,
  val active: Boolean,
  val onClick: () -> Unit,
)

/**
 * 1:1 port of `components/ui/floating-menu.tsx`:
 * top-center frosted capsule showing `[ Menu   = ]` (or circular playing art + track notch when playing)
 * expanding smoothly into navigation/support tiles.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FloatingMenuIsland(
  title: String,
  currentSong: SongDto?,
  isPlaying: Boolean,
  artUrl: String?,
  items: List<FloatingMenuTileSpec>,
  onExpandPlayer: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var expanded by remember { mutableStateOf(false) }

  Column(
    modifier = modifier
      .fillMaxWidth()
      .statusBarsPadding()
      .padding(top = 10.dp, start = 16.dp, end = 16.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Column(
      modifier = Modifier
        .animateContentSize(animationSpec = spring(dampingRatio = 0.84f, stiffness = Spring.StiffnessMediumLow))
        .clip(RoundedCornerShape(24.dp))
        .background(Color(0xD8160208))
        .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(24.dp))
        .padding(horizontal = 14.dp, vertical = 9.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        if (currentSong != null) {
          Row(
            modifier = Modifier
              .weight(1f, fill = false)
              .clip(CircleShape)
              .clickable {
                expanded = false
                onExpandPlayer()
              },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            RhythmArtwork(
              imageUrl = artUrl,
              title = currentSong.cleanTitle,
              accentColor = RhythmRose,
              modifier = Modifier
                .size(26.dp)
                .clip(CircleShape),
            )
            Text(
              text = currentSong.cleanTitle,
              color = Color.White,
              fontSize = 13.sp,
              fontWeight = FontWeight.Bold,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            if (isPlaying) PulsingEqBars()
          }
        } else {
          Text(
            text = title,
            color = Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
              .clickable { expanded = !expanded }
              .padding(horizontal = 8.dp),
          )
        }

        IconButton(
          onClick = { expanded = !expanded },
          modifier = Modifier.size(28.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.DragHandle,
            contentDescription = "Toggle menu",
            tint = Color.White.copy(alpha = 0.88f),
            modifier = Modifier.size(20.dp),
          )
        }
      }

      AnimatedVisibility(
        visible = expanded,
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut(),
      ) {
        FlowRow(
          modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp, bottom = 4.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          items.forEach { item ->
            val bg = if (item.active) {
              Brush.horizontalGradient(listOf(RhythmRed, RhythmRose))
            } else {
              Brush.horizontalGradient(listOf(Color.White.copy(alpha = 0.08f), Color.White.copy(alpha = 0.08f)))
            }
            Box(
              modifier = Modifier
                .clip(CircleShape)
                .background(bg)
                .border(1.dp, Color.White.copy(alpha = if (item.active) 0.3f else 0.12f), CircleShape)
                .clickable {
                  expanded = false
                  item.onClick()
                }
                .padding(horizontal = 13.dp, vertical = 7.dp),
            ) {
              Text(
                text = item.label.uppercase(),
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.6.sp,
              )
            }
          }
        }
      }
    }
  }
}

/**
 * 1:1 port of `components/ui/home-hero-carousel.tsx` + `final_step_183.png`:
 * portrait featured center card (`~0.81` aspect ratio) with left & right neighbors peeking in,
 * constant `6dp` card spacing, sleek scrim bottom title + artist, and `12`-dot stretched crimson pager indicator.
 */
@Composable
fun HeroMoodCarousel(
  songs: List<SongDto>,
  currentSongKey: String?,
  accentColor: Color,
  resolveUrl: (String?) -> String,
  onPlaySong: (SongDto, List<SongDto>) -> Unit,
  modifier: Modifier = Modifier,
) {
  val featured = remember(songs) { songs.take(12) }
  val pagerState = rememberPagerState(pageCount = { featured.size.coerceAtLeast(1) })

  LaunchedEffect(featured.size) {
    if (featured.isNotEmpty() && pagerState.currentPage >= featured.size) {
      pagerState.scrollToPage(0)
    }
  }

  LaunchedEffect(featured.size, pagerState.isScrollInProgress) {
    if (featured.size <= 1 || pagerState.isScrollInProgress) return@LaunchedEffect
    while (true) {
      delay(5000L)
      if (!pagerState.isScrollInProgress && featured.size > 1) {
        pagerState.animateScrollToPage((pagerState.currentPage + 1) % featured.size)
      }
    }
  }

  if (featured.isEmpty()) return

  Column(modifier = modifier.fillMaxWidth()) {
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
      val centerW = (maxWidth * 0.64f).coerceAtMost(274.dp)
      val sidePad = ((maxWidth - centerW) / 2f).coerceAtLeast(36.dp)
      val cardHeight = (centerW * 1.24f).coerceIn(270.dp, 340.dp)

      HorizontalPager(
        state = pagerState,
        contentPadding = PaddingValues(horizontal = sidePad),
        pageSpacing = 6.dp,
        beyondViewportPageCount = 2,
        modifier = Modifier.fillMaxWidth(),
      ) { page ->
        val song = featured[page]
        val isActive = currentSongKey == song.songKey
        val artUrl = resolveUrl(song.imageUrl).takeIf { it.isNotBlank() }

        Box(
          modifier = Modifier
            .width(centerW)
            .height(cardHeight)
            .graphicsLayer {
              val offset = ((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction).absoluteValue
              val clamped = offset.coerceIn(0f, 1f)
              val scale = lerp(1f, 0.92f, clamped)
              scaleX = scale
              scaleY = scale
              alpha = lerp(1f, 0.72f, clamped)
              shape = RoundedCornerShape(24.dp)
              clip = true
            }
            .border(
              width = if (isActive) 1.5.dp else 1.dp,
              color = if (isActive) RhythmRose else Color.White.copy(alpha = 0.14f),
              shape = RoundedCornerShape(24.dp),
            )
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
                  colors = listOf(Color.Transparent, Color.Transparent, Color.Black.copy(alpha = 0.86f)),
                ),
              ),
          )

          Column(
            modifier = Modifier
              .align(Alignment.BottomStart)
              .fillMaxWidth()
              .padding(horizontal = 14.dp, vertical = 14.dp),
          ) {
            Text(
              text = song.cleanTitle,
              color = Color.White,
              fontSize = 15.sp,
              fontWeight = FontWeight.ExtraBold,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
              text = song.resolvedArtist,
              color = Color.White.copy(alpha = 0.75f),
              fontSize = 12.sp,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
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
              .width(if (active) 20.dp else 6.dp)
              .clip(CircleShape)
              .background(if (active) RhythmRose else Color.White.copy(alpha = 0.28f)),
          )
        }
      }
    }
  }
}

private val PRIMARY_NAV_TABS = listOf(
  AppTab.HOME to Icons.Rounded.Home,
  AppTab.SEARCH to Icons.Rounded.Search,
  AppTab.LIBRARY to Icons.Rounded.LibraryMusic,
  AppTab.CREATE to Icons.Rounded.AddCircle,
)

/**
 * 1:1 port of the signature RhythmX Bottom Dock + Mini Player (`music-visualizer.tsx` L5091 & `slide-tabs.tsx`):
 * - Expanded (`collapsed = false`): Mini Player sits directly ABOVE centered `SlideTabs` capsule
 * - Collapsed on scroll (`collapsed = true`): `SlideTabs` shrinks cleanly into a compact circular tab button
 *   on the bottom-left while the Mini Player glides side-by-side (`Row`) right beside it!
 */
@Composable
fun BottomChromesDock(
  activeTab: AppTab,
  isDockCollapsed: Boolean,
  isOffline: Boolean,
  currentSong: SongDto?,
  isPlaying: Boolean,
  isBuffering: Boolean,
  progress: Float,
  isLiked: Boolean,
  likeCount: Int,
  artUrl: String?,
  onSelectTab: (AppTab) -> Unit,
  onExpandDock: () -> Unit,
  onTogglePlay: () -> Unit,
  onPrev: () -> Unit,
  onNext: () -> Unit,
  onToggleLike: () -> Unit,
  onExpandPlayer: () -> Unit,
  onDismissMini: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier
      .fillMaxWidth()
      .navigationBarsPadding()
      .padding(horizontal = 12.dp, vertical = 10.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    AnimatedVisibility(visible = isOffline, enter = fadeIn(), exit = fadeOut()) {
      Row(
        modifier = Modifier
          .padding(bottom = 8.dp)
          .clip(CircleShape)
          .background(Color(0xFF7F1D1D))
          .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape)
          .padding(horizontal = 12.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Icon(Icons.Rounded.WifiOff, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
        Text("Offline Mode • Local Studio Ready", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
      }
    }

    if (isDockCollapsed && currentSong != null) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .animateContentSize(spring(dampingRatio = 0.88f, stiffness = Spring.StiffnessMediumLow)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        SlideTabsCapsule(
          activeTab = activeTab,
          collapsed = true,
          onSelectTab = onSelectTab,
          onExpandClick = onExpandDock,
        )
        MiniPlayerPill(
          song = currentSong,
          isPlaying = isPlaying,
          isBuffering = isBuffering,
          progress = progress,
          isLiked = isLiked,
          likeCount = likeCount,
          compact = true,
          artUrl = artUrl,
          onTogglePlay = onTogglePlay,
          onPrev = onPrev,
          onNext = onNext,
          onToggleLike = onToggleLike,
          onExpand = onExpandPlayer,
          onDismiss = onDismissMini,
          modifier = Modifier.weight(1f),
        )
      }
    } else {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .animateContentSize(spring(dampingRatio = 0.88f, stiffness = Spring.StiffnessMediumLow)),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        if (currentSong != null) {
          MiniPlayerPill(
            song = currentSong,
            isPlaying = isPlaying,
            isBuffering = isBuffering,
            progress = progress,
            isLiked = isLiked,
            likeCount = likeCount,
            compact = false,
            artUrl = artUrl,
            onTogglePlay = onTogglePlay,
            onPrev = onPrev,
            onNext = onNext,
            onToggleLike = onToggleLike,
            onExpand = onExpandPlayer,
            onDismiss = onDismissMini,
            modifier = Modifier.fillMaxWidth(),
          )
        }

        SlideTabsCapsule(
          activeTab = activeTab,
          collapsed = isDockCollapsed,
          onSelectTab = onSelectTab,
          onExpandClick = onExpandDock,
        )
      }
    }
  }
}

@Composable
private fun SlideTabsCapsule(
  activeTab: AppTab,
  collapsed: Boolean,
  onSelectTab: (AppTab) -> Unit,
  onExpandClick: () -> Unit,
) {
  val effectiveActive = if (activeTab == AppTab.LIKED) AppTab.LIBRARY else activeTab

  Row(
    modifier = Modifier
      .animateContentSize(spring(dampingRatio = 0.88f, stiffness = Spring.StiffnessMediumLow))
      .clip(CircleShape)
      .background(RhythmSurfaceGlass)
      .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape)
      .padding(6.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(2.dp),
  ) {
    PRIMARY_NAV_TABS.forEach { (tab, icon) ->
      val selected = tab == effectiveActive
      if (collapsed && !selected) return@forEach

      val itemBg = if (selected) {
        Brush.horizontalGradient(listOf(RhythmRed, RhythmRose))
      } else {
        Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
      }

      Row(
        modifier = Modifier
          .height(42.dp)
          .clip(CircleShape)
          .background(itemBg)
          .clickable {
            if (collapsed) onExpandClick() else onSelectTab(tab)
          }
          .padding(horizontal = if (selected && !collapsed) 14.dp else 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Icon(
          imageVector = icon,
          contentDescription = tab.label,
          tint = if (selected) Color.White else Color.White.copy(alpha = 0.65f),
          modifier = Modifier.size(19.dp),
        )
        if (selected && !collapsed) {
          Text(
            text = tab.label,
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
          )
        }
      }
    }
  }
}

@Composable
private fun MiniPlayerPill(
  song: SongDto,
  isPlaying: Boolean,
  isBuffering: Boolean,
  progress: Float,
  isLiked: Boolean,
  likeCount: Int,
  compact: Boolean,
  artUrl: String?,
  onTogglePlay: () -> Unit,
  onPrev: () -> Unit,
  onNext: () -> Unit,
  onToggleLike: () -> Unit,
  onExpand: () -> Unit,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var dragOffsetY by remember { mutableFloatStateOf(0f) }
  val animY by animateFloatAsState(
    targetValue = dragOffsetY,
    animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
    label = "miniDrag",
  )
  val haptics = LocalHapticFeedback.current

  Box(
    modifier = modifier
      .height(if (compact) 56.dp else 64.dp)
      .graphicsLayer {
        translationY = animY
        alpha = (1f - (animY / 220f)).coerceIn(0.25f, 1f)
      }
      .pointerInput(Unit) {
        detectVerticalDragGestures(
          onDragEnd = {
            if (dragOffsetY > 90f) {
              haptics.performHapticFeedback(HapticFeedbackType.LongPress)
              dragOffsetY = 0f
              onDismiss()
            } else {
              dragOffsetY = 0f
            }
          },
          onDragCancel = { dragOffsetY = 0f },
        ) { _, dragAmount ->
          dragOffsetY = (dragOffsetY + dragAmount * 0.85f).coerceIn(-12f, 160f)
        }
      }
      .clip(CircleShape)
      .background(Color(0xE0160208))
      .border(1.dp, Color.White.copy(alpha = 0.18f), CircleShape)
      .clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = null,
        onClick = onExpand,
      )
      .padding(horizontal = 10.dp),
  ) {
    // Subtle drag handle grip matching line 5224
    Box(
      modifier = Modifier
        .align(Alignment.TopCenter)
        .padding(top = 4.dp)
        .width(24.dp)
        .height(2.dp)
        .clip(CircleShape)
        .background(Color.White.copy(alpha = 0.22f)),
    )

    Row(
      modifier = Modifier.fillMaxSize(),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(
        modifier = Modifier.size(if (compact) 40.dp else 44.dp),
        contentAlignment = Alignment.Center,
      ) {
        RhythmArtwork(
          imageUrl = artUrl,
          title = song.cleanTitle,
          accentColor = RhythmHeart,
          modifier = Modifier
            .size(if (compact) 32.dp else 36.dp)
            .clip(CircleShape),
        )
        Canvas(modifier = Modifier.fillMaxSize()) {
          val stroke = 2.4.dp.toPx()
          drawArc(
            color = Color.White.copy(alpha = 0.16f),
            startAngle = 0f,
            sweepAngle = 360f,
            useCenter = false,
            style = Stroke(width = stroke),
          )
          drawArc(
            color = RhythmHeart,
            startAngle = -90f,
            sweepAngle = 360f * progress.coerceIn(0f, 1f),
            useCenter = false,
            style = Stroke(width = stroke, cap = StrokeCap.Round),
          )
        }
      }

      Spacer(Modifier.width(10.dp))

      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = song.cleanTitle,
          color = Color.White,
          fontSize = 13.sp,
          fontWeight = FontWeight.Bold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = song.subtitle,
          color = Color.White.copy(alpha = 0.65f),
          fontSize = 11.sp,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }

      if (!compact && !song.isLocal) {
        Row(
          modifier = Modifier
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.1f))
            .clickable(onClick = onToggleLike)
            .padding(horizontal = 8.dp, vertical = 5.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Icon(
            imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
            contentDescription = "Like",
            tint = if (isLiked) RhythmHeart else Color.White.copy(alpha = 0.78f),
            modifier = Modifier.size(14.dp),
          )
          Text(
            text = likeCount.toString(),
            color = Color.White,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
          )
        }
      }

      IconButton(onClick = onPrev, modifier = Modifier.size(30.dp)) {
        Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(18.dp))
      }

      ScallopedRosettePlayButton(
        isPlaying = isPlaying,
        isBuffering = isBuffering,
        containerColor = Color.White,
        iconColor = RhythmDarkInk,
        onClick = onTogglePlay,
        size = if (compact) 36.dp else 40.dp,
      )

      IconButton(onClick = onNext, modifier = Modifier.size(30.dp)) {
        Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(18.dp))
      }

      if (!compact) {
        IconButton(onClick = onExpand, modifier = Modifier.size(26.dp)) {
          Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = "Expand", tint = Color.White.copy(alpha = 0.72f), modifier = Modifier.size(18.dp))
        }
      }
    }
  }
}
