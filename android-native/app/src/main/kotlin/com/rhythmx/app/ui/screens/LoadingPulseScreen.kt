package com.rhythmx.app.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rhythmx.app.ui.theme.PixerFontFamily
import com.rhythmx.app.ui.theme.RhythmRed
import com.rhythmx.app.ui.theme.RhythmRose
import com.rhythmx.app.ui.theme.RhythmTheme

private val EQ_HEIGHTS = listOf(20f, 32f, 25f, 34f, 18f)

@Composable
fun LoadingPulseScreen(accentColor: Color = RhythmRose) {
  val transition = rememberInfiniteTransition(label = "bootLoader")
  val ripple by transition.animateFloat(
    initialValue = 0.94f,
    targetValue = 1.24f,
    animationSpec = infiniteRepeatable(
      animation = tween(2200, easing = FastOutSlowInEasing),
      repeatMode = RepeatMode.Restart,
    ),
    label = "rippleScale",
  )
  val eqWave by transition.animateFloat(
    initialValue = 0f,
    targetValue = 1f,
    animationSpec = infiniteRepeatable(
      animation = tween(1150, easing = FastOutSlowInEasing),
      repeatMode = RepeatMode.Reverse,
    ),
    label = "eqPhase",
  )
  val filamentShift by transition.animateFloat(
    initialValue = -0.35f,
    targetValue = 1.15f,
    animationSpec = infiniteRepeatable(
      animation = tween(1400, easing = FastOutSlowInEasing),
      repeatMode = RepeatMode.Restart,
    ),
    label = "filamentShift",
  )

  val palette = RhythmTheme
  val resolvedAccent = if (accentColor == RhythmRose && !palette.isDefaultCrimsonDark) palette.accent else accentColor

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(
        Brush.radialGradient(
          colors = palette.loadingRadialStops,
        ),
      ),
    contentAlignment = Alignment.Center,
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
      modifier = Modifier.padding(horizontal = 24.dp),
    ) {
      Box(contentAlignment = Alignment.Center) {
        // Subtle outer accent ripple ring matching `rhythmx-loader.tsx`
        Box(
          modifier = Modifier
            .size(84.dp)
            .graphicsLayer {
              scaleX = ripple
              scaleY = ripple
              alpha = (1.24f - ripple).coerceIn(0f, 0.4f) * 2f
            }
            .border(1.dp, palette.accentSoft, CircleShape),
        )

        // Central frosted acoustic orb with 5 vertical equalizer bars
        Box(
          modifier = Modifier
            .size(80.dp)
            .clip(CircleShape)
            .background(if (palette.isDark) Color.White.copy(alpha = 0.055f) else palette.surfaceElevated)
            .border(1.dp, palette.rowBorder.copy(alpha = if (palette.isDark) 0.85f else 0.7f), CircleShape),
          contentAlignment = Alignment.Center,
        ) {
          Row(
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.height(38.dp),
          ) {
            EQ_HEIGHTS.forEachIndexed { idx, baseH ->
              val frac = ((eqWave + idx * 0.22f) % 1f).let { p ->
                val tri = if (p < 0.5f) p * 2f else (1f - p) * 2f
                0.45f + 0.55f * tri
              }
              Box(
                modifier = Modifier
                  .width(3.5.dp)
                  .height(baseH.dp)
                  .graphicsLayer { scaleY = frac }
                  .clip(CircleShape)
                  .background(
                    Brush.verticalGradient(
                      colors = listOf(palette.accentSoft, resolvedAccent, palette.accentStrong),
                    ),
                  ),
              )
            }
          }
        }
      }

      Spacer(Modifier.height(26.dp))

      Text(
        text = buildAnnotatedString {
          withStyle(SpanStyle(color = palette.loadingPrimaryText, fontWeight = FontWeight.Bold)) {
            append("Rhythm")
          }
          withStyle(
            SpanStyle(
              brush = Brush.linearGradient(listOf(palette.accentSoft, resolvedAccent, palette.accentStrong)),
              fontWeight = FontWeight.Black,
            ),
          ) {
            append("X")
          }
        },
        fontFamily = PixerFontFamily,
        fontSize = 26.sp,
        letterSpacing = 0.5.sp,
      )

      Spacer(Modifier.height(16.dp))

      // Hairline accent filament progress track
      Canvas(
        modifier = Modifier
          .width(142.dp)
          .height(2.5.dp)
          .clip(CircleShape),
      ) {
        drawRoundRect(
          color = palette.loadingBarTrack,
          size = size,
          cornerRadius = CornerRadius(size.height / 2f, size.height / 2f),
        )
        drawRoundRect(
          brush = Brush.horizontalGradient(listOf(palette.accentStrong, resolvedAccent, palette.accentSoft)),
          size = Size(size.width * 0.72f, size.height),
          cornerRadius = CornerRadius(size.height / 2f, size.height / 2f),
        )
        val sx = filamentShift * size.width
        drawRoundRect(
          brush = Brush.horizontalGradient(
            colors = listOf(
              Color.Transparent,
              (if (palette.isDark) Color.White else palette.accent).copy(alpha = 0.65f),
              Color.Transparent,
            ),
            startX = sx,
            endX = sx + size.width * 0.35f,
          ),
          topLeft = Offset(sx, 0f),
          size = Size(size.width * 0.35f, size.height),
        )
      }
    }
  }
}
