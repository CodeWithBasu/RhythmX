package com.rhythmx.app.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rhythmx.app.ui.theme.RhythmBackground

@Composable
fun LoadingPulseScreen(accentColor: Color) {
  val transition = rememberInfiniteTransition(label = "bootPulse")
  val pulseScale by transition.animateFloat(
    initialValue = 0.92f,
    targetValue = 1.12f,
    animationSpec = infiniteRepeatable(
      animation = tween(1050, easing = FastOutSlowInEasing),
      repeatMode = RepeatMode.Reverse,
    ),
    label = "pulseScale",
  )

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(
        Brush.radialGradient(
          colors = listOf(accentColor.copy(alpha = 0.24f), RhythmBackground),
        ),
      ),
    contentAlignment = Alignment.Center,
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
    ) {
      Box(
        modifier = Modifier
          .size(102.dp)
          .graphicsLayer {
            scaleX = pulseScale
            scaleY = pulseScale
          }
          .clip(CircleShape)
          .background(accentColor.copy(alpha = 0.16f))
          .border(1.5.dp, accentColor.copy(alpha = 0.55f), CircleShape),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = Icons.Rounded.GraphicEq,
          contentDescription = "RhythmX",
          tint = accentColor,
          modifier = Modifier.size(46.dp),
        )
      }
      Spacer(Modifier.height(22.dp))
      Text(
        text = "RhythmX",
        color = Color.White,
        fontSize = 28.sp,
        fontWeight = FontWeight.Black,
        letterSpacing = (-0.6).sp,
      )
      Spacer(Modifier.height(6.dp))
      Text(
        text = "Tuning native audio engine...",
        color = Color.White.copy(alpha = 0.58f),
        fontSize = 13.sp,
        fontWeight = FontWeight.Medium,
      )
    }
  }
}
