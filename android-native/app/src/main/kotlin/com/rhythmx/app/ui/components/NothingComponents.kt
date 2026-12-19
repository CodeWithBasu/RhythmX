package com.rhythmx.app.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

object NothingTokens {
  val NothingRed = Color(0xFFD71921)

  val DarkCanvas = Color(0xFF000000)
  val DarkSurface1 = Color(0xFF111111)
  val DarkSurface2 = Color(0xFF1C1C1E)
  val DarkBorder = Color(0xFF2A2A2D)
  val DarkTextPrimary = Color(0xFFFFFFFF)
  val DarkTextSecondary = Color(0xFF8E8E93)
  val DarkTextMuted = Color(0xFF48484A)

  val LightCanvas = Color(0xFFF4F4F4)
  val LightSurface1 = Color(0xFFFFFFFF)
  val LightSurface2 = Color(0xFFE8E8EA)
  val LightBorder = Color(0xFFD4D4D8)
  val LightTextPrimary = Color(0xFF000000)
  val LightTextSecondary = Color(0xFF52525B)
  val LightTextMuted = Color(0xFFA1A1AA)

  fun colors(isDark: Boolean): NothingColorSet = if (isDark) {
    NothingColorSet(
      canvas = DarkCanvas,
      surface1 = DarkSurface1,
      surface2 = DarkSurface2,
      hairline = DarkBorder,
      textPrimary = DarkTextPrimary,
      textSecondary = DarkTextSecondary,
      textMuted = DarkTextMuted,
      accent = NothingRed,
    )
  } else {
    NothingColorSet(
      canvas = LightCanvas,
      surface1 = LightSurface1,
      surface2 = LightSurface2,
      hairline = LightBorder,
      textPrimary = LightTextPrimary,
      textSecondary = LightTextSecondary,
      textMuted = LightTextMuted,
      accent = NothingRed,
    )
  }
}

@Immutable
data class NothingColorSet(
  val canvas: Color,
  val surface1: Color,
  val surface2: Color,
  val hairline: Color,
  val textPrimary: Color,
  val textSecondary: Color,
  val textMuted: Color,
  val accent: Color,
)

/** Uppercase wide-tracked monospace display style mirroring DotGothic16 hardware headers. */
fun nothingDisplayStyle(size: TextUnit = 13.sp, color: Color = Color.White): TextStyle = TextStyle(
  fontFamily = FontFamily.Monospace,
  fontWeight = FontWeight.Bold,
  fontSize = size,
  letterSpacing = 0.08.em,
  color = color,
)

/** Tabular monospace style (`tnum`) for durations, codec badges, and zero-padded indices. */
fun nothingMonoStyle(size: TextUnit = 11.sp, color: Color = Color.White): TextStyle = TextStyle(
  fontFamily = FontFamily.Monospace,
  fontWeight = FontWeight.Medium,
  fontSize = size,
  fontFeatureSettings = "tnum",
  color = color,
)

/** Signature Nothing OS dotted divider (`· · · · ·`). */
@Composable
fun NothingDottedDivider(
  color: Color = Color(0xFF2A2A2D),
  dotRadius: Dp = 1.25.dp,
  spacing: Dp = 7.dp,
  modifier: Modifier = Modifier.fillMaxWidth().height(4.dp),
) {
  Canvas(modifier = modifier) {
    val r = dotRadius.toPx()
    val step = spacing.toPx().coerceAtLeast(r * 3f)
    val cy = size.height / 2f
    var x = r
    while (x <= size.width - r) {
      drawCircle(color = color, radius = r, center = Offset(x, cy))
      x += step
    }
  }
}

/**
 * Nothing OS dotted seekbar/volume control:
 * solid elapsed line, Nothing Red circular thumb, dotted remaining track.
 */
@Composable
fun NothingDottedSeekbar(
  progress: Float,
  onSeek: (Float) -> Unit,
  onSeekEnd: (Float) -> Unit = {},
  elapsedColor: Color = Color.White,
  dotColor: Color = Color(0xFF48484A),
  thumbColor: Color = NothingTokens.NothingRed,
  modifier: Modifier = Modifier.fillMaxWidth().height(28.dp),
) {
  val clamped = progress.coerceIn(0f, 1f)
  var dragProgress by remember { mutableFloatStateOf(-1f) }
  val displayed = if (dragProgress >= 0f) dragProgress else clamped

  Box(
    modifier = modifier
      .pointerInput(Unit) {
        detectTapGestures { offset ->
          val frac = (offset.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
          onSeek(frac)
          onSeekEnd(frac)
        }
      }
      .pointerInput(Unit) {
        detectHorizontalDragGestures(
          onDragStart = { offset ->
            val frac = (offset.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
            dragProgress = frac
            onSeek(frac)
          },
          onHorizontalDrag = { change, _ ->
            change.consume()
            val frac = (change.position.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
            dragProgress = frac
            onSeek(frac)
          },
          onDragEnd = {
            if (dragProgress >= 0f) onSeekEnd(dragProgress)
            dragProgress = -1f
          },
          onDragCancel = { dragProgress = -1f },
        )
      },
    contentAlignment = Alignment.Center,
  ) {
    Canvas(modifier = Modifier.fillMaxWidth().height(20.dp)) {
      val cy = size.height / 2f
      val thumbR = 6.dp.toPx()
      val usableW = (size.width - thumbR * 2f).coerceAtLeast(1f)
      val thumbX = thumbR + displayed * usableW

      // Elapsed solid segment
      drawLine(
        color = elapsedColor,
        start = Offset(thumbR, cy),
        end = Offset(thumbX, cy),
        strokeWidth = 2.dp.toPx(),
        cap = StrokeCap.Round,
      )

      // Remaining dotted track
      val dotR = 1.4.dp.toPx()
      val step = 6.dp.toPx()
      var dx = thumbX + thumbR + 4.dp.toPx()
      while (dx <= size.width - thumbR) {
        drawCircle(color = dotColor, radius = dotR, center = Offset(dx, cy))
        dx += step
      }

      // Signature Nothing Red thumb with subtle dark center ring
      drawCircle(color = thumbColor, radius = thumbR, center = Offset(thumbX, cy))
      drawCircle(color = Color.White.copy(alpha = 0.25f), radius = 2.dp.toPx(), center = Offset(thumbX, cy))
    }
  }
}

/** Dot-matrix animated equalizer using Nothing monochrome dots + red peak dot. */
@Composable
fun NothingDotEqualizer(
  isPlaying: Boolean,
  columns: Int = 5,
  rows: Int = 6,
  dotColor: Color = Color.White,
  peakColor: Color = NothingTokens.NothingRed,
  modifier: Modifier = Modifier,
) {
  val phase = if (isPlaying) {
    val inf = rememberInfiniteTransition(label = "nothing_eq")
    val p by inf.animateFloat(
      initialValue = 0f,
      targetValue = (2f * PI).toFloat(),
      animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Restart),
      label = "nothing_eq_phase",
    )
    p
  } else {
    0f
  }

  Row(
    modifier = modifier,
    horizontalArrangement = Arrangement.spacedBy(3.dp),
    verticalAlignment = Alignment.Bottom,
  ) {
    Canvas(modifier = Modifier.size(width = (columns * 6).dp, height = (rows * 5).dp)) {
      val cellW = size.width / columns.toFloat()
      val cellH = size.height / rows.toFloat()
      val r = (minOf(cellW, cellH) * 0.34f).coerceAtLeast(1.2f)
      for (c in 0 until columns) {
        val level = if (isPlaying) {
          val wave = 0.5f + 0.5f * sin(phase + c * 1.15f)
          (1 + (wave * (rows - 1)).toInt()).coerceIn(1, rows)
        } else {
          1
        }
        val cx = c * cellW + cellW / 2f
        for (row in 0 until rows) {
          val active = row < level
          val cy = size.height - (row * cellH + cellH / 2f)
          val color = when {
            !active -> dotColor.copy(alpha = 0.14f)
            row == level - 1 && isPlaying -> peakColor
            else -> dotColor
          }
          drawCircle(color = color, radius = r, center = Offset(cx, cy))
        }
      }
    }
  }
}

/** Hardware viewfinder crop-mark frame wrapping album artwork in Nothing OS theme. */
@Composable
fun NothingArtworkFrame(
  borderColor: Color = NothingTokens.DarkBorder,
  markColor: Color = NothingTokens.NothingRed,
  cornerRadius: Dp = 20.dp,
  modifier: Modifier = Modifier,
  content: @Composable BoxScope.() -> Unit,
) {
  Box(
    modifier = modifier
      .clip(RoundedCornerShape(cornerRadius))
      .border(1.dp, borderColor, RoundedCornerShape(cornerRadius)),
  ) {
    content()
    Canvas(modifier = Modifier.matchParentSize().padding(6.dp)) {
      val len = 10.dp.toPx()
      val stroke = 1.5.dp.toPx()
      // Top-left L
      drawLine(markColor, Offset(0f, 0f), Offset(len, 0f), stroke)
      drawLine(markColor, Offset(0f, 0f), Offset(0f, len), stroke)
      // Top-right L
      drawLine(markColor, Offset(size.width - len, 0f), Offset(size.width, 0f), stroke)
      drawLine(markColor, Offset(size.width, 0f), Offset(size.width, len), stroke)
      // Bottom-left L
      drawLine(markColor, Offset(0f, size.height), Offset(len, size.height), stroke)
      drawLine(markColor, Offset(0f, size.height - len), Offset(0f, size.height), stroke)
      // Bottom-right L
      drawLine(markColor, Offset(size.width - len, size.height), Offset(size.width, size.height), stroke)
      drawLine(markColor, Offset(size.width, size.height - len), Offset(size.width, size.height), stroke)
    }
  }
}

/** Circular mini-player artwork progress ring with red tip dot. */
@Composable
fun NothingCircularProgressArtwork(
  progress: Float,
  ringColor: Color = NothingTokens.DarkBorder,
  activeColor: Color = NothingTokens.NothingRed,
  size: Dp = 44.dp,
  strokeWidth: Dp = 2.5.dp,
  modifier: Modifier = Modifier,
  content: @Composable BoxScope.() -> Unit,
) {
  val clamped = progress.coerceIn(0f, 1f)
  Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
    Box(
      modifier = Modifier
        .size(size - strokeWidth * 2.5f)
        .clip(CircleShape)
        .background(Color.Black),
      contentAlignment = Alignment.Center,
      content = content,
    )
    Canvas(modifier = Modifier.size(size)) {
      val sw = strokeWidth.toPx()
      val pad = sw / 2f
      val arcSize = Size(this.size.width - sw, this.size.height - sw)
      drawArc(
        color = ringColor,
        startAngle = 0f,
        sweepAngle = 360f,
        useCenter = false,
        topLeft = Offset(pad, pad),
        size = arcSize,
        style = Stroke(width = sw),
      )
      val sweep = clamped * 360f
      drawArc(
        color = activeColor,
        startAngle = -90f,
        sweepAngle = sweep,
        useCenter = false,
        topLeft = Offset(pad, pad),
        size = arcSize,
        style = Stroke(width = sw, cap = StrokeCap.Round),
      )
      val rad = Math.toRadians((-90f + sweep).toDouble())
      val radius = arcSize.width / 2f
      val dotX = (this.size.width / 2f) + (cos(rad) * radius).toFloat()
      val dotY = (this.size.height / 2f) + (sin(rad) * radius).toFloat()
      drawCircle(color = activeColor, radius = sw * 1.15f, center = Offset(dotX, dotY))
    }
  }
}
