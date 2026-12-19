package com.rhythmx.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.rhythmx.app.model.AppTab
import com.rhythmx.app.model.SongDto
import com.rhythmx.app.ui.theme.RhythmTheme
import com.rhythmx.app.ui.theme.rhythmGlassSurface
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

data class FloatingMenuTileSpec(
  val label: String,
  val active: Boolean,
  val onClick: () -> Unit,
)

/**
 * 1:1 port of `components/ui/floating-menu.tsx` backed by Haze Liquid Glass (`rhythmGlassSurface`):
 * centers top-screen with translucent refraction over scrolling content and expands smoothly on tap.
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
  externalExpanded: Boolean? = null,
  onExpandedChange: ((Boolean) -> Unit)? = null,
) {
  var internalExpanded by remember { mutableStateOf(false) }
  val expanded = externalExpanded ?: internalExpanded
  val setExpanded: (Boolean) -> Unit = { next ->
    internalExpanded = next
    onExpandedChange?.invoke(next)
  }

  val palette = RhythmTheme
  Column(
    modifier = modifier
      .fillMaxWidth()
      .statusBarsPadding()
      .padding(top = 10.dp, start = 16.dp, end = 16.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Column(
      modifier = Modifier
        .rhythmGlassSurface(shape = RoundedCornerShape(26.dp), tintColor = palette.islandTint, borderAlpha = if (palette.isDark) 0.36f else 0.25f)
        .padding(horizontal = 16.dp, vertical = 9.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        if (currentSong != null) {
          Row(
            modifier = Modifier
              .widthIn(max = 210.dp)
              .clip(CircleShape)
              .clickable {
                setExpanded(false)
                onExpandPlayer()
              },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            RhythmArtwork(
              imageUrl = artUrl,
              title = currentSong.cleanTitle,
              accentColor = palette.accent,
              decodeSizePx = 140,
              modifier = Modifier
                .size(26.dp)
                .clip(CircleShape),
            )
            Text(
              text = currentSong.cleanTitle,
              color = palette.textPrimary,
              fontSize = 13.sp,
              fontWeight = FontWeight.Bold,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f, fill = false),
            )
            if (isPlaying) PulsingEqBars(color = palette.accent)
          }
        } else {
          Text(
            text = title,
            color = palette.textPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
              .clickable { setExpanded(!expanded) }
              .padding(horizontal = 8.dp),
          )
        }

        IconButton(
          onClick = { setExpanded(!expanded) },
          modifier = Modifier.size(28.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.DragHandle,
            contentDescription = "Toggle menu",
            tint = palette.textPrimary.copy(alpha = 0.9f),
            modifier = Modifier.size(20.dp),
          )
        }
      }

      AnimatedVisibility(
        visible = expanded,
        enter = expandVertically(spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)) + fadeIn(),
        exit = shrinkVertically(spring(dampingRatio = 0.88f, stiffness = Spring.StiffnessMedium)) + fadeOut(),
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
              Brush.horizontalGradient(listOf(palette.accentStrong, palette.accent))
            } else {
              Brush.horizontalGradient(listOf(palette.inactiveButtonFill, palette.inactiveButtonFill))
            }
            Box(
              modifier = Modifier
                .clip(CircleShape)
                .background(bg)
                .border(1.dp, if (item.active) palette.accent.copy(alpha = 0.45f) else palette.chipBorder, CircleShape)
                .clickable {
                  setExpanded(false)
                  item.onClick()
                }
                .padding(horizontal = 13.dp, vertical = 7.dp),
            ) {
              Text(
                text = item.label.uppercase(),
                color = if (item.active) palette.onAccent else palette.textPrimary,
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
 * 1:1 Kotlin port of `components/ui/home-hero-carousel.tsx`:
 * constant `5dp` edge-to-edge card spacing, smooth width accordion (`centerW` -> `peekW` -> `outerW`),
 * equal card height across slots, soft side-card dimming scrim, spring drag/fling physics, and
 * seamless continuous forward 5-second auto-advance loop.
 */
@Composable
fun HeroMoodCarousel(
  songs: List<SongDto>,
  currentSongKey: String?,
  isMuted: Boolean = false,
  accentColor: Color,
  resolveUrl: (String?) -> String,
  onPlaySong: (SongDto, List<SongDto>) -> Unit,
  onToggleMute: (() -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  val featured = remember(songs) { songs.take(20) }
  if (featured.isEmpty()) return

  val count = featured.size
  val playhead = remember { Animatable(0f) }
  val scope = rememberCoroutineScope()
  var isDragging by remember { mutableStateOf(false) }
  var lastInteractionAtMs by remember { mutableStateOf(System.currentTimeMillis()) }

  LaunchedEffect(count, featured.firstOrNull()?.songKey) {
    playhead.snapTo(0f)
  }

  LaunchedEffect(count, isDragging) {
    if (count <= 1 || isDragging) return@LaunchedEffect
    while (true) {
      delay(300L)
      if (!isDragging && System.currentTimeMillis() - lastInteractionAtMs >= 5000L) {
        lastInteractionAtMs = System.currentTimeMillis()
        val nextTarget = playhead.value.roundToInt() + 1f
        playhead.animateTo(
          targetValue = nextTarget,
          animationSpec = spring(dampingRatio = 0.86f, stiffness = 205f),
        )
      }
    }
  }

  Column(modifier = modifier.fillMaxWidth()) {
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
      val density = LocalDensity.current
      val containerW = maxWidth
      val containerWPx = with(density) { containerW.toPx() }
      val centerW = (containerW * 0.64f).coerceAtMost(274.dp)
      val peekW = ((containerW - centerW) * 0.45f).coerceAtLeast(80.dp)
      val outerW = 54.dp
      val gapDp = 5.dp
      val cardHeight = (centerW * 1.24f).coerceIn(274.dp, 338.dp)

      val centerPx = with(density) { centerW.toPx() }
      val peekPx = with(density) { peekW.toPx() }
      val outerPx = with(density) { outerW.toPx() }
      val gapPx = with(density) { gapDp.toPx() }
      val slotStepPx = (centerPx + peekPx) * 0.5f + gapPx

      fun widthAtDistPx(dist: Float): Float {
        val d = abs(dist)
        return when {
          d <= 1f -> centerPx + (peekPx - centerPx) * d
          d <= 2f -> peekPx + (outerPx - peekPx) * (d - 1f)
          else -> (outerPx - (d - 2f) * outerPx * 0.5f).coerceAtLeast(36f)
        }
      }

      val pVal = playhead.value
      val base = pVal.roundToInt()
      val s = pVal - base
      val maxOff = if (count <= 1) 0 else 2

      val widthsPx = HashMap<Int, Float>(7)
      val centersPx = HashMap<Int, Float>(7)
      for (k in -maxOff..maxOff) {
        widthsPx[k] = widthAtDistPx(k - s)
      }
      centersPx[0] = -s * slotStepPx
      for (k in 1..maxOff) {
        centersPx[k] = (centersPx[k - 1] ?: 0f) + (widthsPx[k - 1] ?: centerPx) * 0.5f + gapPx + (widthsPx[k] ?: peekPx) * 0.5f
      }
      for (k in -1 downTo -maxOff) {
        centersPx[k] = (centersPx[k + 1] ?: 0f) - (widthsPx[k + 1] ?: centerPx) * 0.5f - gapPx - (widthsPx[k] ?: peekPx) * 0.5f
      }

      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(cardHeight)
          .systemGestureExclusion()
          .pointerInput(count, slotStepPx) {
            if (count <= 1) return@pointerInput
            val tracker = VelocityTracker()
            detectHorizontalDragGestures(
              onDragStart = {
                isDragging = true
                tracker.resetTracking()
                lastInteractionAtMs = System.currentTimeMillis()
                scope.launch { playhead.stop() }
              },
              onDragEnd = {
                isDragging = false
                lastInteractionAtMs = System.currentTimeMillis()
                val vx = tracker.calculateVelocity().x
                val cur = playhead.value
                val snapTarget = when {
                  vx < -480f -> kotlin.math.ceil(cur)
                  vx > 480f -> kotlin.math.floor(cur)
                  else -> cur.roundToInt().toFloat()
                }
                scope.launch {
                  playhead.animateTo(
                    targetValue = snapTarget,
                    animationSpec = spring(dampingRatio = 0.86f, stiffness = 220f),
                  )
                }
              },
              onDragCancel = {
                isDragging = false
                lastInteractionAtMs = System.currentTimeMillis()
                scope.launch {
                  playhead.animateTo(
                    targetValue = playhead.value.roundToInt().toFloat(),
                    animationSpec = spring(dampingRatio = 0.86f, stiffness = 220f),
                  )
                }
              },
            ) { change, dragAmount ->
              change.consume()
              tracker.addPosition(change.uptimeMillis, change.position)
              lastInteractionAtMs = System.currentTimeMillis()
              scope.launch { playhead.snapTo(playhead.value - dragAmount / slotStepPx.coerceAtLeast(1f)) }
            }
          },
      ) {
        for (k in -maxOff..maxOff) {
          val absU = abs(k - s)
          val wPx = widthsPx[k] ?: centerPx
          val cxFromCenter = centersPx[k] ?: 0f
          val leftPx = (containerWPx * 0.5f) + cxFromCenter - (wPx * 0.5f)
          val itemIdx = ((base + k) % count + count) % count
          val song = featured[itemIdx]
          val isActiveTrack = currentSongKey == song.songKey
          val artUrl = resolveUrl(song.imageUrl).takeIf { it.isNotBlank() }
          val opacity = if (absU <= 1.15f) 1f else (1f - (absU - 1.15f) / 1.15f).coerceIn(0f, 1f)
          val z = if (absU < 0.45f) 20f else (15f - absU * 3f).coerceAtLeast(1f)
          val widthDp = with(density) { wPx.coerceAtLeast(1f).toDp() }

          Box(
            modifier = Modifier
              .offset { IntOffset(leftPx.roundToInt(), 0) }
              .width(widthDp)
              .height(cardHeight)
              .zIndex(z)
              .graphicsLayer {
                alpha = opacity
                shape = RoundedCornerShape(24.dp)
                clip = true
              }
              .border(
                width = if (isActiveTrack) 1.5.dp else 1.dp,
                color = if (isActiveTrack) accentColor else Color.White.copy(alpha = 0.14f),
                shape = RoundedCornerShape(24.dp),
              )
              .clickable {
                if (absU < 0.35f) {
                  onPlaySong(song, featured)
                } else {
                  lastInteractionAtMs = System.currentTimeMillis()
                  scope.launch {
                    playhead.animateTo(
                      targetValue = (base + k).toFloat(),
                      animationSpec = spring(dampingRatio = 0.86f, stiffness = 220f),
                    )
                  }
                }
              },
          ) {
            RhythmArtwork(
              imageUrl = artUrl,
              title = song.cleanTitle,
              accentColor = accentColor,
              decodeSizePx = 720,
              modifier = Modifier.fillMaxSize(),
            )

            // Side-card depth scrim
            val dimAlpha = if (absU < 0.1f) 0f else (absU * 0.12f).coerceAtMost(0.32f)
            if (dimAlpha > 0f) {
              Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = dimAlpha)))
            }

            Box(
              modifier = Modifier
                .fillMaxSize()
                .background(
                  Brush.verticalGradient(
                    colors = listOf(Color.Transparent, Color.Transparent, Color.Black.copy(alpha = 0.86f)),
                  ),
                ),
            )

            if (isActiveTrack) {
              Box(
                modifier = Modifier
                  .align(Alignment.TopStart)
                  .padding(12.dp)
                  .clip(CircleShape)
                  .background(Color(0xAA0C0C10))
                  .border(1.dp, accentColor.copy(alpha = 0.45f), CircleShape)
                  .padding(horizontal = 9.dp, vertical = 5.dp),
                contentAlignment = Alignment.Center,
              ) {
                PulsingEqBars(color = accentColor)
              }
            }

            if (absU < 0.35f && onToggleMute != null) {
              Box(
                modifier = Modifier
                  .align(Alignment.TopEnd)
                  .padding(12.dp)
                  .size(34.dp)
                  .clip(CircleShape)
                  .background(Color(0x990C0C10))
                  .border(1.dp, Color.White.copy(alpha = 0.2f), CircleShape)
                  .clickable(onClick = onToggleMute),
                contentAlignment = Alignment.Center,
              ) {
                Icon(
                  imageVector = if (isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                  contentDescription = if (isMuted) "Unmute" else "Mute",
                  tint = Color.White,
                  modifier = Modifier.size(16.dp),
                )
              }
            }

            Column(
              modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(horizontal = 13.dp, vertical = 14.dp),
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
                color = Color.White.copy(alpha = 0.74f),
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }
      }
    }

    if (count > 1) {
      val paletteDots = RhythmTheme
      val activeDot = ((playhead.value.roundToInt() % count) + count) % count
      val dotActiveColor = paletteDots.accent
      val dotInactiveColor = paletteDots.textPrimary.copy(alpha = 0.24f)
      Canvas(
        modifier = Modifier
          .fillMaxWidth()
          .padding(top = 12.dp, start = 12.dp, end = 12.dp)
          .height(8.dp),
      ) {
        val baseDot = 5.dp.toPx()
        val activeDotW = 16.dp.toPx()
        val gap = 4.dp.toPx()
        val totalW = (count - 1) * baseDot + activeDotW + (count - 1) * gap
        var curX = (size.width - totalW) / 2f
        val cy = (size.height - baseDot) / 2f
        val r = CornerRadius(baseDot / 2f, baseDot / 2f)
        for (index in 0 until count) {
          val w = if (index == activeDot) activeDotW else baseDot
          drawRoundRect(
            color = if (index == activeDot) dotActiveColor else dotInactiveColor,
            topLeft = Offset(curX, cy),
            size = Size(w, baseDot),
            cornerRadius = r,
          )
          curX += w + gap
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
 * 1:1 animated Liquid Glass Bottom Chrome matching `music-visualizer.tsx` L5090 + `slide-tabs.tsx`:
 * - Switching tabs physically slides the red-rose pill from tab to tab with spring physics
 * - Scrolling down shrinks the Home/Search pill smoothly into a compact circle orb AND animates the
 *   Song Mini Player downward smoothly onto the bottom row right next to it!
 */
@Composable
fun BottomChromesDock(
  activeTab: AppTab,
  isDockCollapsed: Boolean,
  isOffline: Boolean,
  currentSong: SongDto?,
  isPlaying: Boolean,
  isBuffering: Boolean,
  positionMsFlow: StateFlow<Long> = MutableStateFlow(0L),
  durationMsFlow: StateFlow<Long> = MutableStateFlow(0L),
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
  val collapseT by animateFloatAsState(
    targetValue = if (isDockCollapsed) 1f else 0f,
    animationSpec = spring(dampingRatio = 0.86f, stiffness = 250f),
    label = "dockCollapse",
  )
  // Clamp spring overshoot so dp lerp never produces negative padding or heights (prevents Compose crashes).
  val safeCollapseT = collapseT.coerceIn(0f, 1f)

  Column(
    modifier = modifier
      .fillMaxWidth()
      .navigationBarsPadding()
      .padding(horizontal = 12.dp, vertical = 10.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    AnimatedVisibility(visible = isOffline, enter = fadeIn(), exit = fadeOut()) {
      val palette = RhythmTheme
      Row(
        modifier = Modifier
          .padding(bottom = 8.dp)
          .clip(CircleShape)
          .background(palette.offlineBannerBg)
          .border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape)
          .padding(horizontal = 12.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Icon(Icons.Rounded.WifiOff, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
        Text("Offline Mode • Local Studio Ready", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
      }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
      val density = LocalDensity.current
      val maxWPx = with(density) { maxWidth.toPx() }
      var measuredTabsWidthPx by remember { mutableFloatStateOf(0f) }

      val totalBoxHeight = if (currentSong != null) {
        lerp(130.dp, 56.dp, safeCollapseT).coerceAtLeast(54.dp)
      } else {
        56.dp
      }

      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(totalBoxHeight),
      ) {
        // 1) Animated Mini Player Song Pill (glides down from top row -> inline right of shrunk tab orb!)
        if (currentSong != null) {
          val liftY = lerp((-64).dp, 0.dp, safeCollapseT)
          val startInset = lerp(0.dp, 62.dp, safeCollapseT).coerceAtLeast(0.dp)
          val pillHeight = lerp(64.dp, 54.dp, safeCollapseT).coerceAtLeast(48.dp)

          MiniPlayerPill(
            song = currentSong,
            isPlaying = isPlaying,
            isBuffering = isBuffering,
            positionMsFlow = positionMsFlow,
            durationMsFlow = durationMsFlow,
            isLiked = isLiked,
            likeCount = likeCount,
            compact = safeCollapseT > 0.45f,
            artUrl = artUrl,
            onTogglePlay = onTogglePlay,
            onPrev = onPrev,
            onNext = onNext,
            onToggleLike = onToggleLike,
            onExpand = onExpandPlayer,
            onDismiss = onDismissMini,
            modifier = Modifier
              .align(Alignment.BottomEnd)
              .padding(start = startInset)
              .fillMaxWidth()
              .height(pillHeight)
              .graphicsLayer {
                translationY = with(density) { liftY.toPx() }
              },
          )
        }

        // 2) Animated SlideTabs Pill (centers horizontally when expanded, shrinks left to orb when scrolled)
        val centeredOffsetPx = ((maxWPx - measuredTabsWidthPx) * 0.5f).coerceAtLeast(0f)
        val targetTabsOffsetX = if (currentSong != null) centeredOffsetPx * (1f - safeCollapseT) else centeredOffsetPx
        val animatedTabsOffsetX by animateFloatAsState(
          targetValue = targetTabsOffsetX,
          animationSpec = spring(dampingRatio = 0.86f, stiffness = 250f),
          label = "tabsShiftX",
        )

        Box(
          modifier = Modifier
            .align(Alignment.BottomStart)
            .graphicsLayer { translationX = animatedTabsOffsetX }
            .onGloballyPositioned { coords ->
              measuredTabsWidthPx = coords.size.width.toFloat()
            },
        ) {
          SlideTabsCapsule(
            activeTab = activeTab,
            collapsed = safeCollapseT > 0.4f,
            onSelectTab = onSelectTab,
            onExpandClick = onExpandDock,
          )
        }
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
  val activeIndex = PRIMARY_NAV_TABS.indexOfFirst { it.first == effectiveActive }.coerceAtLeast(0)
  val density = LocalDensity.current

  val slotBounds = remember { mutableStateMapOf<Int, Pair<Float, Float>>() }
  var rowRootX by remember { mutableFloatStateOf(0f) }
  val activeBounds = slotBounds[activeIndex] ?: (0f to with(density) { 44.dp.toPx() })

  val pillX by animateFloatAsState(
    targetValue = if (collapsed) 0f else activeBounds.first,
    animationSpec = spring(dampingRatio = 0.85f, stiffness = 275f),
    label = "slideTabX",
  )
  val pillW by animateFloatAsState(
    targetValue = activeBounds.second,
    animationSpec = spring(dampingRatio = 0.85f, stiffness = 275f),
    label = "slideTabW",
  )

  val palette = RhythmTheme
  Box(
    modifier = Modifier
      .rhythmGlassSurface(CircleShape, tintColor = palette.slideTabsTint, borderAlpha = if (palette.isDark) 0.36f else 0.24f)
      .padding(6.dp),
  ) {
    // GPU-composited sliding glowing themed pill behind active tab!
    Box(
      modifier = Modifier
        .height(42.dp)
        .width(with(density) { pillW.coerceAtLeast(0f).toDp() })
        .graphicsLayer { translationX = pillX }
        .clip(CircleShape)
        .background(Brush.horizontalGradient(listOf(palette.accentStrong, palette.accent)))
        .border(1.dp, if (palette.isDark) Color.White.copy(alpha = 0.28f) else palette.accentSoft.copy(alpha = 0.35f), CircleShape),
    )

    Row(
      modifier = Modifier
        .animateContentSize(spring(dampingRatio = 0.86f, stiffness = 265f))
        .onGloballyPositioned { coords -> rowRootX = coords.positionInRoot().x },
      verticalAlignment = Alignment.CenterVertically,
    ) {
      PRIMARY_NAV_TABS.forEachIndexed { idx, (tab, icon) ->
        val selected = idx == activeIndex
        AnimatedVisibility(
          visible = !collapsed || selected,
          enter = expandHorizontally(spring(dampingRatio = 0.86f, stiffness = 265f)) + fadeIn(),
          exit = shrinkHorizontally(spring(dampingRatio = 0.86f, stiffness = 265f)) + fadeOut(),
        ) {
          Row(
            modifier = Modifier
              .height(42.dp)
              .onGloballyPositioned { coords ->
                slotBounds[idx] = (coords.positionInRoot().x - rowRootX) to coords.size.width.toFloat()
              }
              .clip(CircleShape)
              .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
              ) {
                if (collapsed) onExpandClick() else onSelectTab(tab)
              }
              .padding(horizontal = if (selected && !collapsed) 14.dp else 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Icon(
              imageVector = icon,
              contentDescription = tab.label,
              tint = if (selected) palette.onAccent else palette.textPrimary.copy(alpha = 0.76f),
              modifier = Modifier.size(19.dp),
            )
            AnimatedVisibility(
              visible = selected && !collapsed,
              enter = expandHorizontally(spring(dampingRatio = 0.86f, stiffness = 265f)) + fadeIn(),
              exit = shrinkHorizontally(spring(dampingRatio = 0.86f, stiffness = 265f)) + fadeOut(),
            ) {
              Text(
                text = tab.label,
                color = palette.onAccent,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
              )
            }
          }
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
  positionMsFlow: StateFlow<Long>,
  durationMsFlow: StateFlow<Long>,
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

  val palette = RhythmTheme
  Box(
    modifier = modifier
      .graphicsLayer {
        translationY = animY
        alpha = (1f - (animY / 220f)).coerceIn(0.25f, 1f)
      }
      .pointerInput(Unit) {
        detectVerticalDragGestures(
          onDragEnd = {
            if (dragOffsetY > 85f) {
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
      .rhythmGlassSurface(CircleShape, tintColor = palette.dockPillTint, borderAlpha = if (palette.isDark) 0.36f else 0.24f)
      .clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = null,
        onClick = onExpand,
      )
      .padding(horizontal = 10.dp),
  ) {
    Box(
      modifier = Modifier
        .align(Alignment.TopCenter)
        .padding(top = 4.dp)
        .width(24.dp)
        .height(2.dp)
        .clip(CircleShape)
        .background(palette.textPrimary.copy(alpha = 0.28f)),
    )

    Row(
      modifier = Modifier.fillMaxSize(),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      MiniPlayerProgressArtwork(
        imageUrl = artUrl,
        title = song.cleanTitle,
        compact = compact,
        isPlaying = isPlaying,
        positionMsFlow = positionMsFlow,
        durationMsFlow = durationMsFlow,
      )

      Spacer(Modifier.width(10.dp))

      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = song.cleanTitle,
          color = palette.textPrimary,
          fontSize = 13.sp,
          fontWeight = FontWeight.Bold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = song.subtitle,
          color = palette.textSecondary,
          fontSize = 11.sp,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }

      if (!compact && !song.isLocal) {
        Row(
          modifier = Modifier
            .clip(CircleShape)
            .background(palette.wellSurface)
            .clickable(onClick = onToggleLike)
            .padding(horizontal = 8.dp, vertical = 5.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Icon(
            imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
            contentDescription = "Like",
            tint = if (isLiked) palette.heart else palette.textSecondary,
            modifier = Modifier.size(14.dp),
          )
          Text(
            text = likeCount.toString(),
            color = palette.textPrimary,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
          )
        }
      }

      IconButton(onClick = onPrev, modifier = Modifier.size(28.dp)) {
        Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", tint = palette.textPrimary.copy(alpha = 0.86f), modifier = Modifier.size(18.dp))
      }

      ScallopedRosettePlayButton(
        isPlaying = isPlaying,
        isBuffering = isBuffering,
        containerColor = palette.playPillBg,
        iconColor = palette.playPillIcon,
        onClick = onTogglePlay,
        size = if (compact) 34.dp else 40.dp,
      )

      IconButton(onClick = onNext, modifier = Modifier.size(28.dp)) {
        Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = palette.textPrimary.copy(alpha = 0.86f), modifier = Modifier.size(18.dp))
      }

      if (!compact) {
        IconButton(onClick = onExpand, modifier = Modifier.size(26.dp)) {
          Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = "Expand", tint = palette.textPrimary.copy(alpha = 0.78f), modifier = Modifier.size(18.dp))
        }
      }
    }
  }
}

@Composable
private fun MiniPlayerProgressArtwork(
  imageUrl: String?,
  title: String,
  compact: Boolean,
  isPlaying: Boolean,
  positionMsFlow: StateFlow<Long>,
  durationMsFlow: StateFlow<Long>,
) {
  val activeGlowAlpha by animateFloatAsState(
    targetValue = if (isPlaying) 1f else 0.34f,
    animationSpec = tween(durationMillis = 320),
    label = "miniRingAlpha",
  )

  val palette = RhythmTheme
  if (palette.isNothing) {
    val posMs by positionMsFlow.collectAsState()
    val durMs by durationMsFlow.collectAsState()
    val progress = (posMs.toFloat() / durMs.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
    NothingCircularProgressArtwork(
      progress = progress,
      ringColor = palette.rowBorder,
      activeColor = NothingTokens.NothingRed,
      size = if (compact) 38.dp else 44.dp,
    ) {
      RhythmArtwork(
        imageUrl = imageUrl,
        title = title,
        accentColor = NothingTokens.NothingRed,
        decodeSizePx = 180,
        modifier = Modifier
          .size(if (compact) 30.dp else 36.dp)
          .clip(CircleShape),
      )
    }
    return
  }
  Box(
    modifier = Modifier.size(if (compact) 38.dp else 44.dp),
    contentAlignment = Alignment.Center,
  ) {
    RhythmArtwork(
      imageUrl = imageUrl,
      title = title,
      accentColor = palette.heart,
      decodeSizePx = 180,
      modifier = Modifier
        .size(if (compact) 30.dp else 36.dp)
        .clip(CircleShape),
    )
    MiniProgressRingCanvas(
      positionMsFlow = positionMsFlow,
      durationMsFlow = durationMsFlow,
      activeGlowAlpha = activeGlowAlpha,
    )
  }
}

@Composable
private fun MiniProgressRingCanvas(
  positionMsFlow: StateFlow<Long>,
  durationMsFlow: StateFlow<Long>,
  activeGlowAlpha: Float,
) {
  val palette = RhythmTheme
  val posMs by positionMsFlow.collectAsState()
  val durMs by durationMsFlow.collectAsState()
  val progress = (posMs.toFloat() / durMs.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
  val trackColor = palette.textPrimary.copy(alpha = 0.14f)
  val progressColor = palette.heart.copy(alpha = activeGlowAlpha)

  Canvas(modifier = Modifier.fillMaxSize()) {
    val stroke = 2.4.dp.toPx()
    drawArc(
      color = trackColor,
      startAngle = 0f,
      sweepAngle = 360f,
      useCenter = false,
      style = Stroke(width = stroke),
    )
    drawArc(
      color = progressColor,
      startAngle = -90f,
      sweepAngle = 360f * progress,
      useCenter = false,
      style = Stroke(width = stroke, cap = StrokeCap.Round),
    )
  }
}
