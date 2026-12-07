package com.rhythmx.app.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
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
import com.rhythmx.app.model.VisualizerTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

fun formatTimeSec(totalSeconds: Long): String {
  val safe = totalSeconds.coerceAtLeast(0L)
  val mins = safe / 60L
  val secs = safe % 60L
  return "%d:%02d".format(mins, secs)
}

/**
 * Material 3 Expressive animated wavy progress scrubber matching Echo Music:
 * active region gently ripples while playing, inactive region stays crisp and flat,
 * and drag gestures scrub smoothly without stalling frames.
 */
@Composable
fun WavyScrubber(
  positionMs: Long,
  durationMs: Long,
  isPlaying: Boolean,
  accentColor: Color,
  onSeekToMs: (Long) -> Unit,
  modifier: Modifier = Modifier,
) {
  val safeDuration = durationMs.coerceAtLeast(1L)
  val baseProgress = (positionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)

  var isDragging by remember { mutableStateOf(false) }
  var dragProgress by remember { mutableFloatStateOf(baseProgress) }
  var wavePhase by remember { mutableFloatStateOf(0f) }

  val amplitude by animateFloatAsState(
    targetValue = if (isPlaying && !isDragging) 1f else 0.15f,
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
  val haptics = LocalHapticFeedback.current
  val path = remember { Path() }

  Column(modifier = modifier.fillMaxWidth()) {
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .height(34.dp)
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
        val inactiveColor = Color.White.copy(alpha = 0.2f)
        val strokePx = 4.dp.toPx()

        // Flat inactive segment ahead of the playhead.
        drawLine(
          color = inactiveColor,
          start = Offset(thumbX, cy),
          end = Offset(w, cy),
          strokeWidth = strokePx,
          cap = StrokeCap.Round,
        )

        // Wavy active track up to the playhead.
        if (thumbX > 2f) {
          path.reset()
          val step = 5f
          val ampPx = 3.2.dp.toPx() * amplitude
          val freq = 0.09f
          var x = 0f
          path.moveTo(0f, cy + sin(wavePhase) * ampPx)
          while (x < thumbX) {
            x = (x + step).coerceAtMost(thumbX)
            val taper = if (x > thumbX - 10f) ((thumbX - x) / 10f).coerceIn(0f, 1f) else 1f
            val y = cy + sin(x * freq + wavePhase) * ampPx * taper
            path.lineTo(x, y)
          }
          drawPath(
            path = path,
            color = accentColor,
            style = Stroke(width = strokePx, cap = StrokeCap.Round),
          )
        }

        // Expressive vertical pill thumb.
        val thumbW = if (isDragging) 6.dp.toPx() else 4.5.dp.toPx()
        val thumbH = if (isDragging) 22.dp.toPx() else 18.dp.toPx()
        drawRoundRect(
          color = Color.White,
          topLeft = Offset(thumbX - thumbW / 2f, cy - thumbH / 2f),
          size = Size(thumbW, thumbH),
          cornerRadius = CornerRadius(thumbW / 2f, thumbW / 2f),
        )
      }
    }

    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(top = 2.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      val shownMs = if (isDragging) (dragProgress * safeDuration).toLong() else positionMs
      Text(
        text = formatTimeSec(shownMs / 1000L),
        fontSize = 11.sp,
        fontWeight = FontWeight.Medium,
        color = Color.White.copy(alpha = 0.65f),
      )
      Text(
        text = formatTimeSec(durationMs / 1000L),
        fontSize = 11.sp,
        fontWeight = FontWeight.Medium,
        color = Color.White.copy(alpha = 0.65f),
      )
    }
  }
}

/**
 * Rotating 10-lobed Material 3 Expressive scalloped rosette button that preserves rotation phase
 * smoothly across play/pause transitions via `withFrameNanos`.
 */
@Composable
fun ScallopedRosettePlayButton(
  isPlaying: Boolean,
  isBuffering: Boolean,
  containerColor: Color,
  iconColor: Color,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  size: Dp = 78.dp,
) {
  var angleDeg by remember { mutableFloatStateOf(0f) }
  var pressed by remember { mutableStateOf(false) }

  val scale by animateFloatAsState(
    targetValue = if (pressed) 0.91f else 1f,
    animationSpec = spring(
      dampingRatio = Spring.DampingRatioMediumBouncy,
      stiffness = Spring.StiffnessMedium,
    ),
    label = "rosettePress",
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
        modifier = Modifier.size(size * 0.38f),
        strokeWidth = 3.dp,
        color = iconColor,
      )
    } else {
      Icon(
        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
        contentDescription = if (isPlaying) "Pause" else "Play",
        tint = iconColor,
        modifier = Modifier.size(size * 0.44f),
      )
    }
  }
}

/**
 * Interactive 3D album sleeve reacting to finger drag / tilt with GPU hardware layers and
 * spring-damped return, paired with crisp typography fallback when artwork is unavailable.
 */
@Composable
fun TiltedArtwork3D(
  imageUrl: String?,
  title: String,
  isPlaying: Boolean,
  is8DEnabled: Boolean,
  accentColor: Color,
  modifier: Modifier = Modifier,
) {
  var targetRotX by remember { mutableFloatStateOf(0f) }
  var targetRotY by remember { mutableFloatStateOf(0f) }

  val rotX by animateFloatAsState(
    targetValue = targetRotX,
    animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow),
    label = "artRotX",
  )
  val rotY by animateFloatAsState(
    targetValue = targetRotY,
    animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow),
    label = "artRotY",
  )
  val playScale by animateFloatAsState(
    targetValue = if (isPlaying) 1f else 0.93f,
    animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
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
        shadowElevation = if (isPlaying) 32.dp.toPx() else 14.dp.toPx()
        shape = RoundedCornerShape(28.dp)
        clip = true
      }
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
          targetRotY = (nx * 14f).coerceIn(-16f, 16f)
          targetRotX = (-ny * 14f).coerceIn(-16f, 16f)
        }
      },
  ) {
    RhythmArtwork(
      imageUrl = imageUrl,
      title = title,
      accentColor = accentColor,
      modifier = Modifier.fillMaxSize(),
    )

    // Subtle oblique specular sheen tracking 3D tilt angle.
    Box(
      modifier = Modifier
        .fillMaxSize()
        .background(
          Brush.linearGradient(
            colors = listOf(
              Color.White.copy(alpha = (0.04f + abs(rotY) * 0.006f).coerceAtMost(0.16f)),
              Color.Transparent,
              Color.Black.copy(alpha = 0.25f),
            ),
          ),
        ),
    )

    if (is8DEnabled) {
      Box(
        modifier = Modifier
          .align(Alignment.TopEnd)
          .padding(14.dp)
          .clip(RoundedCornerShape(50))
          .background(Color.Black.copy(alpha = 0.65f))
          .border(1.dp, accentColor.copy(alpha = 0.7f), RoundedCornerShape(50))
          .padding(horizontal = 10.dp, vertical = 4.dp),
      ) {
        Text(
          text = "8D AUDIO",
          color = accentColor,
          fontSize = 10.sp,
          fontWeight = FontWeight.Black,
          letterSpacing = 0.8.sp,
        )
      }
    }
  }
}

/**
 * Shared artwork composable with gradient+monogram fallback so no separate copies are duplicated across screens.
 */
@Composable
fun RhythmArtwork(
  imageUrl: String?,
  title: String,
  accentColor: Color,
  modifier: Modifier = Modifier,
) {
  if (imageUrl.isNullOrBlank()) {
    Box(
      modifier = modifier.background(
        Brush.linearGradient(
          colors = listOf(
            accentColor.copy(alpha = 0.35f),
            Color(0xFF14141D),
          ),
        ),
      ),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = Icons.Rounded.MusicNote,
        contentDescription = title,
        tint = Color.White.copy(alpha = 0.75f),
        modifier = Modifier.size(34.dp),
      )
    }
  } else {
    SubcomposeAsyncImage(
      model = imageUrl,
      contentDescription = title,
      contentScale = ContentScale.Crop,
      modifier = modifier,
      loading = {
        Box(
          modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF181821)),
        )
      },
      error = {
        Box(
          modifier = Modifier
            .fillMaxSize()
            .background(accentColor.copy(alpha = 0.22f)),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Rounded.MusicNote,
            contentDescription = title,
            tint = Color.White.copy(alpha = 0.75f),
          )
        }
      },
    )
  }
}

/**
 * 120Hz Compose Canvas spectrum directly fueled by real decoded 16-bit PCM FFT bins from
 * `PlaybackService.audioProcessor`. Zero memory allocations inside draw pass.
 */
@Composable
fun SpectrumVisualizerCanvas(
  isPlaying: Boolean,
  theme: VisualizerTheme,
  accentColor: Color,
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

  val palette = remember(theme, accentColor) {
    when (theme) {
      VisualizerTheme.NEON -> listOf(accentColor, Color(0xFF38BDF8), Color(0xFFA855F7))
      VisualizerTheme.SYNTHWAVE -> listOf(Color(0xFFFF2A85), Color(0xFFFF8C42), Color(0xFF9333EA))
      VisualizerTheme.MATRIX -> listOf(Color(0xFF22C55E), Color(0xFF4ADE80), Color(0xFF15803D))
      VisualizerTheme.OCEAN -> listOf(Color(0xFF06B6D4), Color(0xFF3B82F6), Color(0xFF818CF8))
    }
  }

  Canvas(
    modifier = modifier
      .fillMaxWidth()
      .height(230.dp)
      .clip(RoundedCornerShape(28.dp))
      .background(Color(0xFF0B0B10))
      .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(28.dp)),
  ) {
    // Consume frameTick so Compose invalidates draw cleanly at vsync cadence.
    @Suppress("UNUSED_EXPRESSION")
    frameTick

    val count = bands.size
    val padH = 16.dp.toPx()
    val usableW = (size.width - padH * 2f).coerceAtLeast(10f)
    val slotW = usableW / count
    val barW = (slotW * 0.62f).coerceAtLeast(2.dp.toPx())
    val baseY = size.height * 0.80f
    val maxBarH = size.height * 0.64f
    val corner = CornerRadius(barW / 2f, barW / 2f)

    for (i in 0 until count) {
      val amp = bands[i].coerceIn(0.03f, 1f)
      val barH = maxBarH * amp
      val x = padH + i * slotW + (slotW - barW) / 2f
      val color = palette[(i * palette.size / count).coerceIn(0, palette.lastIndex)]

      // Soft reflection halo beneath baseline.
      drawRoundRect(
        color = color.copy(alpha = 0.18f),
        topLeft = Offset(x, baseY + 3.dp.toPx()),
        size = Size(barW, barH * 0.22f),
        cornerRadius = corner,
      )

      // Crisp main frequency column.
      drawRoundRect(
        color = color.copy(alpha = 0.92f),
        topLeft = Offset(x, baseY - barH),
        size = Size(barW, barH),
        cornerRadius = corner,
      )
    }
  }
}

private fun abs(v: Float): Float = if (v < 0f) -v else v
