package com.rhythmx.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Size as CoilSize
import com.rhythmx.app.audio.PlaybackService
import com.rhythmx.app.audio.SpectrumAnd8DAudioProcessor
import com.rhythmx.app.data.RhythmXApi
import com.rhythmx.app.model.VisualizerTheme
import com.rhythmx.app.ui.theme.RhythmRed
import com.rhythmx.app.ui.theme.RhythmRose
import com.rhythmx.app.ui.theme.RhythmTheme
import com.rhythmx.app.ui.theme.hslToRgb
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

fun formatTimeSec(totalSeconds: Long): String {
  val safe = totalSeconds.coerceAtLeast(0L)
  return "%d:%02d".format(safe / 60L, safe % 60L)
}

/**
 * 1:1 Kotlin port of `components/ui/wavy-scrubber.tsx`:
 * side-by-side tabular timestamps (left/right), glowing active sine filament up to `playedEndX`,
 * gap around the crisp vertical capsule thumb, and straight track ahead of the playhead.
 */
@Composable
fun WavyScrubber(
  positionMs: Long,
  durationMs: Long,
  isPlaying: Boolean,
  accentColor: Color = Color.White.copy(alpha = 0.94f),
  onSeekToMs: (Long) -> Unit,
  modifier: Modifier = Modifier,
) {
  val safeDuration = durationMs.coerceAtLeast(1L)
  val baseProgress = (positionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)

  var isDragging by remember { mutableStateOf(false) }
  var dragProgress by remember { mutableFloatStateOf(baseProgress) }
  var wavePhase by remember { mutableFloatStateOf(0f) }

  val amplitude by animateFloatAsState(
    targetValue = if (isPlaying && !isDragging) 1f else 0f,
    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
    label = "waveAmp",
  )

  LaunchedEffect(isPlaying) {
    if (!isPlaying) return@LaunchedEffect
    var lastNs = 0L
    while (true) {
      withFrameNanos { now ->
        if (lastNs != 0L) {
          val dt = (now - lastNs) / 1_000_000_000f
          wavePhase = (wavePhase + dt * 5.2f) % (2f * PI.toFloat())
        }
        lastNs = now
      }
    }
  }

  val displayedProgress = if (isDragging) dragProgress else baseProgress
  val shownMs = if (isDragging) (dragProgress * safeDuration).toLong() else positionMs
  val haptics = LocalHapticFeedback.current
  val path = remember { Path() }

  Row(
    modifier = modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Text(
      text = formatTimeSec(shownMs / 1000L),
      fontSize = 12.sp,
      fontWeight = FontWeight.Medium,
      color = Color.White.copy(alpha = 0.78f),
    )

    Box(
      modifier = Modifier
        .weight(1f)
        .height(28.dp)
        .pointerInput(safeDuration) {
          detectTapGestures { offset ->
            val f = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onSeekToMs((f * safeDuration).toLong())
          }
        }
        .pointerInput(safeDuration) {
          detectDragGestures(
            onDragStart = { offset ->
              isDragging = true
              dragProgress = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
            },
            onDrag = { change, _ ->
              change.consume()
              dragProgress = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
            },
            onDragEnd = {
              isDragging = false
              onSeekToMs((dragProgress * safeDuration).toLong())
            },
            onDragCancel = { isDragging = false },
          )
        },
      contentAlignment = Alignment.Center,
    ) {
      Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val cy = size.height / 2f
        val thumbX = (w * displayedProgress).coerceIn(4.dp.toPx(), (w - 4.dp.toPx()).coerceAtLeast(4.dp.toPx()))
        val gap = 6.dp.toPx()
        val playedEndX = (thumbX - gap).coerceAtLeast(0f)
        val unplayedStartX = (thumbX + gap).coerceAtMost(w)
        val strokePx = 2.6.dp.toPx()

        if (unplayedStartX < w) {
          drawLine(
            color = Color.White.copy(alpha = 0.28f),
            start = Offset(unplayedStartX, cy),
            end = Offset(w, cy),
            strokeWidth = strokePx,
            cap = StrokeCap.Round,
          )
        }

        if (playedEndX > 2f) {
          path.reset()
          val step = 3.5f
          val ampPx = 3.1.dp.toPx() * amplitude
          val wavelengthPx = 24.dp.toPx()
          val k = (2f * PI.toFloat()) / wavelengthPx
          var x = 0f
          path.moveTo(0f, cy + sin(wavePhase) * ampPx)
          while (x < playedEndX) {
            x = (x + step).coerceAtMost(playedEndX)
            path.lineTo(x, cy + sin(x * k + wavePhase) * ampPx)
          }
          drawPath(
            path = path,
            color = accentColor,
            style = Stroke(width = strokePx, cap = StrokeCap.Round),
          )
        }

        val thumbW = if (isDragging) 4.dp.toPx() else 3.2.dp.toPx()
        val thumbH = if (isDragging) 20.dp.toPx() else 16.dp.toPx()
        drawRoundRect(
          color = Color.White,
          topLeft = Offset(thumbX - thumbW / 2f, cy - thumbH / 2f),
          size = Size(thumbW, thumbH),
          cornerRadius = CornerRadius(thumbW / 2f, thumbW / 2f),
        )
      }
    }

    Text(
      text = formatTimeSec(durationMs / 1000L),
      fontSize = 12.sp,
      fontWeight = FontWeight.Medium,
      color = Color.White.copy(alpha = 0.78f),
    )
  }
}

/**
 * 10-lobed rotating Material 3 Expressive white scalloped rosette Play/Pause button matching
 * `ScallopedRosetteSvg` in `music-visualizer.tsx` (supports both Mini Player 38dp & Expanded 76dp).
 */
/**
 * Morphing Play/Pause button matching the video: rests as a clean crisp circle (`Play`)
 * when paused/off, and smoothly morphs into the gently rotating 10-lobed scalloped rosette (`Pause`)
 * with spring bounce and icon cross-scale animation when playing.
 */
@Composable
fun ScallopedRosettePlayButton(
  isPlaying: Boolean,
  isBuffering: Boolean,
  containerColor: Color = Color.White,
  iconColor: Color = Color(0xFF120408),
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  size: Dp = 76.dp,
) {
  var angleDeg by remember { mutableFloatStateOf(0f) }
  var pressed by remember { mutableStateOf(false) }

  val morphT by animateFloatAsState(
    targetValue = if (isPlaying) 1f else 0f,
    animationSpec = spring(dampingRatio = 0.72f, stiffness = 360f),
    label = "rosetteMorph",
  )
  val scale by animateFloatAsState(
    targetValue = when {
      pressed -> 0.88f
      else -> 1f
    },
    animationSpec = spring(dampingRatio = 0.65f, stiffness = 420f),
    label = "rosetteScale",
  )

  LaunchedEffect(isPlaying) {
    if (!isPlaying) return@LaunchedEffect
    var lastNs = 0L
    while (true) {
      withFrameNanos { now ->
        if (lastNs != 0L) {
          val dt = (now - lastNs) / 1_000_000_000f
          angleDeg = (angleDeg + dt * 26f) % 360f
        }
        lastNs = now
      }
    }
  }

  val path = remember { Path() }
  val haptics = LocalHapticFeedback.current
  val safeMorph = morphT.coerceIn(0f, 1f)
  val fillColor = containerColor.copy(alpha = (containerColor.alpha * (0.90f + 0.10f * safeMorph)).coerceIn(0f, 1f))

  Box(
    modifier = modifier
      .size(size)
      .graphicsLayer {
        scaleX = scale
        scaleY = scale
      }
      .pointerInput(Unit) {
        detectTapGestures(
          onPress = {
            pressed = true
            tryAwaitRelease()
            pressed = false
          },
          onTap = {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            onClick()
          },
        )
      },
    contentAlignment = Alignment.Center,
  ) {
    Canvas(
      modifier = Modifier
        .fillMaxSize()
        .graphicsLayer { rotationZ = angleDeg },
    ) {
      val cx = this.size.width / 2f
      val cy = this.size.height / 2f
      val outerR = minOf(cx, cy) * 0.96f
      val lobeAmp = 0.115f * safeMorph
      val baseScale = 0.94f - 0.055f * safeMorph
      val lobes = 10
      val steps = 120
      path.reset()
      for (i in 0..steps) {
        val theta = (i.toFloat() / steps) * (2f * PI.toFloat())
        val r = outerR * (baseScale + lobeAmp * cos(lobes * theta))
        val px = cx + r * cos(theta)
        val py = cy + r * sin(theta)
        if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
      }
      path.close()
      drawPath(path = path, color = fillColor)
    }

    if (isBuffering) {
      CircularProgressIndicator(
        modifier = Modifier.size(size * 0.36f),
        strokeWidth = 2.5.dp,
        color = RhythmTheme.accent,
      )
    } else {
      AnimatedContent(
        targetState = isPlaying,
        transitionSpec = {
          (scaleIn(spring(dampingRatio = 0.72f, stiffness = 420f), initialScale = 0.55f) + fadeIn(tween(140)))
            .togetherWith(scaleOut(targetScale = 0.55f, animationSpec = tween(110)) + fadeOut(tween(110)))
        },
        label = "playPauseIcon",
      ) { playing ->
        Icon(
          imageVector = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
          contentDescription = if (playing) "Pause" else "Play",
          tint = iconColor,
          modifier = Modifier.size(size * 0.42f),
        )
      }
    }
  }
}

/**
 * 1:1 port of `TiltedArtwork3D` + Echo-Music `Thumbnail`: rounded-24dp glass sleeve, `1dp white/20%` border,
 * vivid colored drop glow halo, reactive specular highlight glare, horizontal swipe-to-skip,
 * tap Play/Pause, double-tap HeartBurst, and crimson `8D` badge.
 */
@Composable
fun TiltedArtwork3D(
  imageUrl: String?,
  title: String,
  isPlaying: Boolean,
  is8DEnabled: Boolean,
  accentColor: Color,
  shadowColor: Color = accentColor,
  modifier: Modifier = Modifier,
  onSkipNext: (() -> Unit)? = null,
  onSkipPrevious: (() -> Unit)? = null,
  onTogglePlayPause: (() -> Unit)? = null,
  onDoubleTapLike: (() -> Unit)? = null,
) {
  val scope = rememberCoroutineScope()
  var targetRotX by remember { mutableFloatStateOf(0f) }
  var targetRotY by remember { mutableFloatStateOf(0f) }
  var swipeDragX by remember { mutableFloatStateOf(0f) }
  val swipeX by animateFloatAsState(
    targetValue = swipeDragX,
    animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium),
    label = "artSwipeX",
  )

  val heartAlpha = remember { Animatable(0f) }
  val heartScale = remember { Animatable(0.4f) }

  val rotX by animateFloatAsState(
    targetValue = targetRotX,
    animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow),
    label = "tiltX",
  )
  val rotY by animateFloatAsState(
    targetValue = targetRotY,
    animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow),
    label = "tiltY",
  )
  val playScale by animateFloatAsState(
    targetValue = if (isPlaying) 1f else 0.94f,
    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
    label = "artPlayScale",
  )

  Box(
    modifier = modifier
      .aspectRatio(1f)
      .graphicsLayer {
        translationX = swipeX
        rotationX = rotX
        rotationY = (rotY + (swipeX * 0.05f)).coerceIn(-22f, 22f)
        scaleX = playScale
        scaleY = playScale
        cameraDistance = 14f * density
        ambientShadowColor = shadowColor
        spotShadowColor = shadowColor
        shadowElevation = if (isPlaying) 32.dp.toPx() else 14.dp.toPx()
        shape = RoundedCornerShape(24.dp)
        clip = true
      }
      .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(24.dp))
      .pointerInput(onTogglePlayPause, onDoubleTapLike) {
        if (onTogglePlayPause != null || onDoubleTapLike != null) {
          detectTapGestures(
            onTap = { onTogglePlayPause?.invoke() },
            onDoubleTap = {
              onDoubleTapLike?.invoke()
              scope.launch {
                heartScale.snapTo(0.45f)
                heartAlpha.snapTo(1f)
                heartScale.animateTo(1.18f, spring(dampingRatio = 0.55f, stiffness = 420f))
                heartAlpha.animateTo(0f, tween(340))
              }
            },
          )
        }
      }
      .pointerInput(onSkipNext, onSkipPrevious) {
        awaitEachGesture {
          val down = awaitFirstDown(requireUnconsumed = false)
          var decidedMode = 0 // 0 = undecided, 1 = horizontal/3d tilt, 2 = pass to vertical swipe minimize
          val startX = down.position.x
          val startY = down.position.y
          while (true) {
            val event = awaitPointerEvent()
            val change = event.changes.firstOrNull { it.id == down.id } ?: break
            if (!change.pressed) {
              val dx = change.position.x - startX
              if (decidedMode == 1) {
                if (dx <= -95f && onSkipNext != null) {
                  onSkipNext()
                } else if (dx >= 95f && onSkipPrevious != null) {
                  onSkipPrevious()
                }
              }
              swipeDragX = 0f
              targetRotX = 0f
              targetRotY = 0f
              break
            }
            val dx = change.position.x - startX
            val dy = change.position.y - startY
            if (decidedMode == 0) {
              if (abs(dx) > 12f || abs(dy) > 12f) {
                decidedMode = if (abs(dy) > abs(dx) * 1.05f) 2 else 1
              }
            }
            if (decidedMode == 2) {
              swipeDragX = 0f
              targetRotX = 0f
              targetRotY = 0f
              break
            }
            if (decidedMode == 1) {
              change.consume()
              if (onSkipNext != null || onSkipPrevious != null) {
                swipeDragX = dx.coerceIn(-160f, 160f)
              }
              val nx = ((change.position.x / size.width.coerceAtLeast(1)) - 0.5f) * 2f
              val ny = ((change.position.y / size.height.coerceAtLeast(1)) - 0.5f) * 2f
              targetRotY = (nx * 14f).coerceIn(-16f, 16f)
              targetRotX = (-ny * 14f).coerceIn(-16f, 16f)
            }
          }
          swipeDragX = 0f
          targetRotX = 0f
          targetRotY = 0f
        }
      },
  ) {
    RhythmArtwork(
      imageUrl = imageUrl,
      title = title,
      accentColor = accentColor,
      modifier = Modifier.fillMaxSize(),
    )

    Box(
      modifier = Modifier
        .fillMaxSize()
        .background(
          Brush.linearGradient(
            colors = listOf(
              Color.White.copy(alpha = (0.06f + abs(rotY) * 0.008f).coerceAtMost(0.22f)),
              Color.Transparent,
              Color.Black.copy(alpha = 0.2f),
            ),
          ),
        ),
    )

    if (is8DEnabled) {
      val palette = RhythmTheme
      Box(
        modifier = Modifier
          .align(Alignment.TopEnd)
          .padding(12.dp)
          .clip(CircleShape)
          .background(palette.accentStrong.copy(alpha = 0.85f))
          .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape)
          .padding(horizontal = 10.dp, vertical = 3.dp),
      ) {
        Text(
          text = "8D",
          color = Color.White,
          fontSize = 10.sp,
          fontWeight = FontWeight.Black,
          letterSpacing = 1.sp,
        )
      }
    }

    if (heartAlpha.value > 0.01f) {
      Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = Icons.Rounded.Favorite,
          contentDescription = null,
          tint = Color(0xFFFF3864).copy(alpha = heartAlpha.value),
          modifier = Modifier
            .size(72.dp)
            .graphicsLayer {
              scaleX = heartScale.value
              scaleY = heartScale.value
            },
        )
      }
    }
  }
}

@Composable
fun RhythmArtwork(
  imageUrl: String?,
  title: String,
  accentColor: Color,
  modifier: Modifier = Modifier,
  artistHint: String = "",
  decodeSizePx: Int = 360,
) {
  val context = LocalContext.current
  val initial = remember(imageUrl, title, artistHint) {
    imageUrl?.takeIf { it.isNotBlank() } ?: RhythmXApi.cachedArtworkForTitle(title, artistHint)
  }
  var resolvedArt by remember(imageUrl, title, artistHint) { mutableStateOf(initial) }

  LaunchedEffect(imageUrl, title, artistHint) {
    if (resolvedArt.isNullOrBlank() && title.isNotBlank()) {
      val fetched = RhythmXApi.lookupArtworkCached(title, artistHint)
      if (!fetched.isNullOrBlank()) resolvedArt = fetched
    }
  }

  val palette = RhythmTheme
  val modelUrl = resolvedArt
  if (modelUrl.isNullOrBlank()) {
    Box(
      modifier = modifier.background(
        Brush.linearGradient(
          colors = palette.artworkPlaceholderStops,
        ),
      ),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = Icons.Rounded.Headphones,
        contentDescription = title,
        tint = palette.textSecondary.copy(alpha = 0.65f),
        modifier = Modifier.size(30.dp),
      )
    }
  } else {
    val cappedPx = decodeSizePx.coerceIn(120, 720)
    val request = remember(modelUrl, cappedPx) {
      ImageRequest.Builder(context)
        .data(modelUrl)
        .size(CoilSize(cappedPx, cappedPx))
        .crossfade(100)
        .build()
    }
    val placeholderPainter = remember(palette.artworkPlaceholderSolid) {
      ColorPainter(palette.artworkPlaceholderSolid)
    }
    AsyncImage(
      model = request,
      contentDescription = title,
      placeholder = placeholderPainter,
      error = placeholderPainter,
      fallback = placeholderPainter,
      contentScale = ContentScale.Crop,
      modifier = modifier,
    )
  }
}

/**
 * Exact 64-band transparent Canvas spectrum matching the web Visualizer gradients:
 * - NEON: full horizontal rainbow violet -> blue -> cyan -> green -> lime -> warm orange
 * - SYNTHWAVE: magenta -> coral -> gold
 * - MATRIX: emerald greens
 * - OCEAN: cobalt -> turquoise -> mint
 */
@Composable
fun SpectrumVisualizerCanvas(
  isPlaying: Boolean,
  theme: VisualizerTheme,
  alphaMultiplier: Float = 1f,
  modifier: Modifier = Modifier,
) {
  val bands = remember { FloatArray(SpectrumAnd8DAudioProcessor.BAND_COUNT) { 0.02f } }
  val targetBands = remember { FloatArray(SpectrumAnd8DAudioProcessor.BAND_COUNT) { 0.02f } }
  var frameTick by remember { mutableIntStateOf(0) }
  val currentIsPlaying by rememberUpdatedState(isPlaying)
  val alphaState = rememberUpdatedState(alphaMultiplier)

  LaunchedEffect(Unit) {
    while (isActive) {
      if (!currentIsPlaying && bands.all { it <= 0.021f }) {
        snapshotFlow { currentIsPlaying }.first { it }
      }
      var lastFrameNs = 0L
      while (isActive) {
        var shouldPauseLoop = false
        withFrameNanos { frameTimeNs ->
          val dtMs = if (lastFrameNs == 0L) 16.667f else ((frameTimeNs - lastFrameNs) / 1_000_000f).coerceIn(4f, 50f)
          lastFrameNs = frameTimeNs
          val dtFactor = (dtMs / 16.667f).coerceIn(0.35f, 2.5f)
          val attackAlpha = 1f - (1f - 0.76f).pow(dtFactor)
          val releaseAlpha = 1f - (1f - 0.25f).pow(dtFactor)

          val playingNow = currentIsPlaying
          if (playingNow) {
            val hasLiveAudio = PlaybackService.audioProcessor.readTargetBandsAt(System.nanoTime(), targetBands)
            if (!hasLiveAudio) {
              for (i in targetBands.indices) {
                targetBands[i] = maxOf(0.02f, bands[i] * 0.92f)
              }
            }
          } else {
            PlaybackService.audioProcessor.decayIdle()
            for (i in targetBands.indices) {
              targetBands[i] = maxOf(0.02f, targetBands[i] * 0.88f)
            }
          }
          var maxEnergy = 0f
          for (i in bands.indices) {
            val cur = bands[i]
            val tgt = targetBands[i]
            val alpha = if (tgt > cur) attackAlpha else releaseAlpha
            val nextVal = (cur + (tgt - cur) * alpha).coerceIn(0.02f, 0.98f)
            bands[i] = nextVal
            if (nextVal > maxEnergy) maxEnergy = nextVal
          }
          frameTick++
          if (!playingNow && maxEnergy <= 0.021f) {
            shouldPauseLoop = true
          }
        }
        if (shouldPauseLoop) break
      }
    }
  }

  val columnColors = remember(theme) {
    val stops = when (theme) {
      VisualizerTheme.NEON -> listOf(
        hslToRgb(280f, 92f, 62f).toColor(),
        hslToRgb(218f, 92f, 62f).toColor(),
        hslToRgb(172f, 92f, 62f).toColor(),
        hslToRgb(125f, 92f, 62f).toColor(),
        hslToRgb(72f, 92f, 62f).toColor(),
        hslToRgb(30f, 92f, 62f).toColor(),
      )
      VisualizerTheme.SYNTHWAVE -> listOf(
        hslToRgb(320f, 92f, 62f).toColor(),
        hslToRgb(10f, 92f, 62f).toColor(),
        hslToRgb(60f, 92f, 62f).toColor(),
      )
      VisualizerTheme.MATRIX -> listOf(
        hslToRgb(120f, 100f, 52f).toColor(),
        hslToRgb(120f, 100f, 66f).toColor(),
      )
      VisualizerTheme.OCEAN -> listOf(
        hslToRgb(220f, 92f, 60f).toColor(),
        hslToRgb(190f, 92f, 62f).toColor(),
        hslToRgb(160f, 92f, 64f).toColor(),
      )
    }
    Array(SpectrumAnd8DAudioProcessor.BAND_COUNT) { idx ->
      val t = idx.toFloat() / (SpectrumAnd8DAudioProcessor.BAND_COUNT - 1).coerceAtLeast(1)
      val scaled = t * (stops.size - 1)
      val i0 = scaled.toInt().coerceIn(0, stops.lastIndex)
      val i1 = (i0 + 1).coerceAtMost(stops.lastIndex)
      lerp(stops[i0], stops[i1], scaled - i0).copy(alpha = 0.96f)
    }
  }

  Canvas(
    modifier = modifier
      .fillMaxWidth()
      .height(276.dp)
      .graphicsLayer { alpha = alphaState.value },
  ) {
    @Suppress("UNUSED_EXPRESSION")
    frameTick

    val count = bands.size
    val padH = 6.dp.toPx()
    val usableW = (size.width - padH * 2f).coerceAtLeast(10f)
    val slotW = usableW / count
    val barW = (slotW * 0.56f).coerceAtLeast(2.dp.toPx())
    val bottomY = size.height * 0.94f
    val maxBarH = size.height * 0.88f
    val minDotH = barW * 1.1f
    val corner = CornerRadius(barW / 2f, barW / 2f)

    for (i in 0 until count) {
      val amp = bands[i].coerceIn(0f, 1f)
      val barH = maxOf(minDotH, maxBarH * amp)
      val x = padH + i * slotW + (slotW - barW) / 2f
      drawRoundRect(
        color = columnColors[i],
        topLeft = Offset(x, bottomY - barH),
        size = Size(barW, barH),
        cornerRadius = corner,
      )
    }
  }
}

/**
 * 3 organic asymmetric-speed equalizer bars (ported from Echo-Music `PlayingIndicator`),
 * smoothly animated inside the currently active track row or hero card.
 */
@Composable
fun PulsingEqBars(
  modifier: Modifier = Modifier,
  color: Color = RhythmRose,
  isPlaying: Boolean = true,
) {
  val s1: Float
  val s2: Float
  val s3: Float
  if (isPlaying) {
    val t = rememberInfiniteTransition(label = "rowEq")
    val b1 by t.animateFloat(
      initialValue = 0.28f,
      targetValue = 1.0f,
      animationSpec = infiniteRepeatable(tween(430, easing = FastOutSlowInEasing), RepeatMode.Reverse),
      label = "eqB1",
    )
    val b2 by t.animateFloat(
      initialValue = 0.96f,
      targetValue = 0.30f,
      animationSpec = infiniteRepeatable(tween(560, easing = FastOutSlowInEasing), RepeatMode.Reverse),
      label = "eqB2",
    )
    val b3 by t.animateFloat(
      initialValue = 0.35f,
      targetValue = 0.92f,
      animationSpec = infiniteRepeatable(tween(370, easing = FastOutSlowInEasing), RepeatMode.Reverse),
      label = "eqB3",
    )
    s1 = 0.33f + 0.67f * b1
    s2 = 0.33f + 0.67f * b2
    s3 = 0.33f + 0.67f * b3
  } else {
    s1 = 0.34f
    s2 = 0.50f
    s3 = 0.34f
  }

  Row(
    modifier = modifier.height(13.dp),
    horizontalArrangement = Arrangement.spacedBy(2.dp),
    verticalAlignment = Alignment.Bottom,
  ) {
    Box(
      Modifier
        .width(2.5.dp)
        .height(12.dp)
        .graphicsLayer {
          scaleY = s1
          transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 1f)
        }
        .clip(CircleShape)
        .background(color.copy(alpha = 0.88f)),
    )
    Box(
      Modifier
        .width(2.5.dp)
        .height(12.dp)
        .graphicsLayer {
          scaleY = s2
          transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 1f)
        }
        .clip(CircleShape)
        .background(color),
    )
    Box(
      Modifier
        .width(2.5.dp)
        .height(12.dp)
        .graphicsLayer {
          scaleY = s3
          transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 1f)
        }
        .clip(CircleShape)
        .background(color.copy(alpha = 0.80f)),
    )
  }
}
