package com.rhythmx.app.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import com.rhythmx.app.audio.PlaybackService
import com.rhythmx.app.audio.SpectrumAnd8DAudioProcessor
import com.rhythmx.app.data.RhythmXApi
import com.rhythmx.app.model.VisualizerTheme
import com.rhythmx.app.ui.theme.RhythmRed
import com.rhythmx.app.ui.theme.RhythmRose
import com.rhythmx.app.ui.theme.hslToRgb
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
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

  val scale by animateFloatAsState(
    targetValue = if (pressed) 0.92f else 1f,
    animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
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
      val lobes = 10
      val steps = 120
      path.reset()
      for (i in 0..steps) {
        val theta = (i.toFloat() / steps) * (2f * PI.toFloat())
        val r = outerR * (0.885f + 0.115f * cos(lobes * theta))
        val px = cx + r * cos(theta)
        val py = cy + r * sin(theta)
        if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
      }
      path.close()
      drawPath(path = path, color = containerColor)
    }

    if (isBuffering) {
      CircularProgressIndicator(
        modifier = Modifier.size(size * 0.36f),
        strokeWidth = 2.5.dp,
        color = RhythmRose,
      )
    } else {
      Icon(
        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
        contentDescription = if (isPlaying) "Pause" else "Play",
        tint = iconColor,
        modifier = Modifier.size(size * 0.42f),
      )
    }
  }
}

/**
 * 1:1 port of `TiltedArtwork3D`: rounded-24dp glass sleeve, `1dp white/20%` border,
 * vivid colored drop glow halo, reactive specular highlight glare, and crimson `8D` badge.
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
) {
  var targetRotX by remember { mutableFloatStateOf(0f) }
  var targetRotY by remember { mutableFloatStateOf(0f) }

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
        rotationX = rotX
        rotationY = rotY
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
      .pointerInput(Unit) {
        detectDragGestures(
          onDragEnd = {
            targetRotX = 0f
            targetRotY = 0f
          },
          onDragCancel = {
            targetRotX = 0f
            targetRotY = 0f
          },
        ) { change, _ ->
          change.consume()
          val nx = ((change.position.x / size.width.coerceAtLeast(1)) - 0.5f) * 2f
          val ny = ((change.position.y / size.height.coerceAtLeast(1)) - 0.5f) * 2f
          targetRotY = (nx * 16f).coerceIn(-18f, 18f)
          targetRotX = (-ny * 16f).coerceIn(-18f, 18f)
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
      Box(
        modifier = Modifier
          .align(Alignment.TopEnd)
          .padding(12.dp)
          .clip(CircleShape)
          .background(RhythmRed.copy(alpha = 0.85f))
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
  }
}

@Composable
fun RhythmArtwork(
  imageUrl: String?,
  title: String,
  accentColor: Color,
  modifier: Modifier = Modifier,
) {
  val initial = remember(imageUrl, title) {
    imageUrl?.takeIf { it.isNotBlank() } ?: RhythmXApi.cachedArtworkForTitle(title)
  }
  var resolvedArt by remember(imageUrl, title) { mutableStateOf(initial) }

  LaunchedEffect(imageUrl, title) {
    if (resolvedArt.isNullOrBlank() && title.isNotBlank()) {
      val fetched = RhythmXApi.lookupArtworkCached(title)
      if (!fetched.isNullOrBlank()) resolvedArt = fetched
    }
  }

  val modelUrl = resolvedArt
  if (modelUrl.isNullOrBlank()) {
    Box(
      modifier = modifier.background(
        Brush.linearGradient(
          colors = listOf(Color(0xFF3A0718), Color(0xFF1C040D), Color(0xFF0A0206)),
        ),
      ),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = Icons.Rounded.Headphones,
        contentDescription = title,
        tint = Color.White.copy(alpha = 0.45f),
        modifier = Modifier.size(30.dp),
      )
    }
  } else {
    SubcomposeAsyncImage(
      model = modelUrl,
      contentDescription = title,
      contentScale = ContentScale.Crop,
      modifier = modifier,
      loading = {
        Box(modifier = Modifier.fillMaxSize().background(Color(0xFF22050B)))
      },
      error = {
        Box(
          modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF22050B)),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Rounded.Headphones,
            contentDescription = title,
            tint = accentColor.copy(alpha = 0.65f),
          )
        }
      },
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
  val bands = remember { FloatArray(SpectrumAnd8DAudioProcessor.BAND_COUNT) }
  var frameTick by remember { mutableIntStateOf(0) }

  LaunchedEffect(isPlaying) {
    while (true) {
      withFrameNanos {
        if (isPlaying) {
          PlaybackService.audioProcessor.copyBandsInto(bands)
        } else {
          PlaybackService.audioProcessor.decayIdle()
          PlaybackService.audioProcessor.copyBandsInto(bands)
        }
        frameTick++
      }
      if (!isPlaying && bands.all { it < 0.004f }) break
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
      lerp(stops[i0], stops[i1], scaled - i0)
    }
  }

  Canvas(
    modifier = modifier
      .fillMaxWidth()
      .height(276.dp),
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
        color = columnColors[i].copy(alpha = 0.96f * alphaMultiplier),
        topLeft = Offset(x, bottomY - barH),
        size = Size(barW, barH),
        cornerRadius = corner,
      )
    }
  }
}

/**
 * 3 tiny crimson equalizer bars animated inside the currently playing track row.
 */
@Composable
fun PulsingEqBars(modifier: Modifier = Modifier) {
  val t = rememberInfiniteTransition(label = "rowEq")
  val p by t.animateFloat(
    initialValue = 0.25f,
    targetValue = 1f,
    animationSpec = infiniteRepeatable(tween(420, easing = FastOutSlowInEasing), RepeatMode.Reverse),
    label = "eqH",
  )
  Row(
    modifier = modifier.height(12.dp),
    horizontalArrangement = Arrangement.spacedBy(2.dp),
    verticalAlignment = Alignment.Bottom,
  ) {
    Box(Modifier.width(2.dp).height((6f + 6f * p).dp).clip(CircleShape).background(Color(0xFFF87171)))
    Box(Modifier.width(2.dp).height((12f - 5f * p).dp).clip(CircleShape).background(RhythmRose))
    Box(Modifier.width(2.dp).height((4f + 7f * p).dp).clip(CircleShape).background(RhythmRed))
  }
}
