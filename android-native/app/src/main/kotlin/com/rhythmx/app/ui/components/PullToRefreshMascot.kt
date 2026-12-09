package com.rhythmx.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.exp
import kotlin.math.roundToInt

/**
 * Elastic swipe-down Pull-to-Refresh container that pulls back cleanly from top overscroll,
 * previews an animated RhythmX headphone mascot during drag, and launches a spotlight
 * blinking-mascot refresh stage when released past threshold.
 */
@Composable
fun RhythmPullToRefreshBox(
  isRefreshing: Boolean,
  enabled: Boolean,
  accentColor: Color,
  onRefresh: () -> Unit,
  modifier: Modifier = Modifier,
  content: @Composable () -> Unit,
) {
  val density = LocalDensity.current
  val haptic = LocalHapticFeedback.current
  val thresholdPx = with(density) { 104.dp.toPx() }
  var rawDragPx by remember { mutableFloatStateOf(0f) }
  var crossedThreshold by remember { mutableStateOf(false) }

  val targetRubberPx = remember(rawDragPx, isRefreshing, enabled) {
    if (!enabled || isRefreshing || rawDragPx <= 0f) {
      0f
    } else {
      (thresholdPx * 1.45f) * (1f - exp(-rawDragPx / (thresholdPx * 1.25f)))
    }
  }

  val animatedPullPx by animateFloatAsState(
    targetValue = targetRubberPx,
    animationSpec = spring(
      dampingRatio = Spring.DampingRatioNoBouncy,
      stiffness = if (rawDragPx > 0f) Spring.StiffnessHigh else Spring.StiffnessMediumLow,
    ),
    label = "pullOffset",
  )

  val pullProgress = (targetRubberPx / thresholdPx).coerceIn(0f, 1.35f)

  LaunchedEffect(pullProgress, enabled, isRefreshing) {
    val nowCrossed = enabled && !isRefreshing && pullProgress >= 0.96f
    if (nowCrossed && !crossedThreshold) {
      crossedThreshold = true
      haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    } else if (!nowCrossed && pullProgress < 0.85f) {
      crossedThreshold = false
    }
  }

  LaunchedEffect(enabled) {
    if (!enabled) rawDragPx = 0f
  }

  val pullConnection = remember(enabled, isRefreshing, thresholdPx) {
    object : NestedScrollConnection {
      override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        if (!enabled || isRefreshing) return Offset.Zero
        if (source == NestedScrollSource.UserInput && available.y < 0f && rawDragPx > 0f) {
          val consumed = available.y.coerceAtLeast(-rawDragPx)
          rawDragPx = (rawDragPx + consumed).coerceAtLeast(0f)
          return Offset(0f, consumed)
        }
        return Offset.Zero
      }

      override fun onPostScroll(
        consumed: Offset,
        available: Offset,
        source: NestedScrollSource,
      ): Offset {
        if (!enabled || isRefreshing) return Offset.Zero
        if (source == NestedScrollSource.UserInput && available.y > 0f) {
          val prev = rawDragPx
          rawDragPx = (rawDragPx + available.y * 0.85f).coerceAtMost(thresholdPx * 4f)
          return Offset(0f, rawDragPx - prev)
        }
        return Offset.Zero
      }

      override suspend fun onPreFling(available: Velocity): Velocity {
        if (!enabled || isRefreshing) {
          rawDragPx = 0f
          return Velocity.Zero
        }
        val currentRubber = (thresholdPx * 1.45f) * (1f - exp(-rawDragPx / (thresholdPx * 1.25f)))
        if (currentRubber >= thresholdPx * 0.94f) {
          haptic.performHapticFeedback(HapticFeedbackType.LongPress)
          rawDragPx = 0f
          crossedThreshold = false
          onRefresh()
          return available
        }
        if (rawDragPx > 0f) {
          rawDragPx = 0f
          return available
        }
        return Velocity.Zero
      }
    }
  }

  Box(
    modifier = modifier
      .fillMaxSize()
      .nestedScroll(pullConnection),
  ) {
    // Main screen content glides down cleanly when pulling
    Box(
      modifier = Modifier
        .fillMaxSize()
        .offset { IntOffset(0, animatedPullPx.roundToInt()) },
    ) {
      content()
    }

    // Top rubber-band pull header tray while dragging down
    if (animatedPullPx > 4f && !isRefreshing) {
      val revealAlpha = (animatedPullPx / (thresholdPx * 0.48f)).coerceIn(0f, 1f)
      val ready = pullProgress >= 0.96f
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(with(density) { animatedPullPx.toDp() }.coerceAtLeast(52.dp))
          .statusBarsPadding()
          .alpha(revealAlpha),
        contentAlignment = Alignment.Center,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
          modifier = Modifier
            .clip(RoundedCornerShape(26.dp))
            .background(Color(0xEB140912))
            .border(
              1.dp,
              if (ready) accentColor.copy(alpha = 0.72f) else Color.White.copy(alpha = 0.14f),
              RoundedCornerShape(26.dp),
            )
            .padding(horizontal = 14.dp, vertical = 8.dp),
        ) {
          RhythmHeadphoneBuddy(
            sizeDp = 42,
            accentColor = accentColor,
            isAwake = ready,
            animateLoop = ready,
            tiltDegrees = ((pullProgress - 0.5f) * 8f).coerceIn(-6f, 6f),
          )
          Column {
            Text(
              text = if (ready) "Release to refresh ✨" else "Pull down to refresh",
              color = Color.White,
              fontSize = 12.sp,
              fontWeight = FontWeight.Bold,
            )
            Text(
              text = if (ready) "Syncing catalog & fresh mix" else "Swipe for new hits & vibe",
              color = if (ready) accentColor else Color.White.copy(alpha = 0.56f),
              fontSize = 10.sp,
            )
          }
        }
      }
    }

    // Full-screen spotlight animated mascot loader after releasing swipe-down
    AnimatedVisibility(
      visible = isRefreshing,
      enter = fadeIn(tween(240)) + scaleIn(initialScale = 0.94f, animationSpec = tween(260)),
      exit = fadeOut(tween(260)) + scaleOut(targetScale = 0.96f, animationSpec = tween(240)),
      modifier = Modifier.fillMaxSize(),
    ) {
      RhythmFullScreenMascotLoader(accentColor = accentColor)
    }
  }
}

@Composable
fun RhythmFullScreenMascotLoader(accentColor: Color) {
  val inf = rememberInfiniteTransition(label = "mascotLoaderStage")
  val lightShift by inf.animateFloat(
    initialValue = -0.3f,
    targetValue = 1.3f,
    animationSpec = infiniteRepeatable(
      animation = tween(3800, easing = LinearEasing),
      repeatMode = RepeatMode.Restart,
    ),
    label = "shadowSweep",
  )
  val pulseScale by inf.animateFloat(
    initialValue = 0.92f,
    targetValue = 1.18f,
    animationSpec = infiniteRepeatable(
      animation = tween(1500, easing = FastOutSlowInEasing),
      repeatMode = RepeatMode.Reverse,
    ),
    label = "auraRing",
  )
  val wavePhase by inf.animateFloat(
    initialValue = 0f,
    targetValue = 1f,
    animationSpec = infiniteRepeatable(
      animation = tween(950, easing = FastOutSlowInEasing),
      repeatMode = RepeatMode.Reverse,
    ),
    label = "miniWave",
  )

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(
        Brush.verticalGradient(
          colors = listOf(
            Color(0xF214060E),
            Color(0xF50A060B),
            Color(0xF7050407),
          ),
        ),
      ),
    contentAlignment = Alignment.Center,
  ) {
    // Atmospheric soft diagonal window-light backdrop matching the video's mood
    Canvas(modifier = Modifier.fillMaxSize()) {
      val stripeW = size.width * 0.22f
      val offsetX = lightShift * size.width
      rotate(degrees = -28f, pivot = center) {
        drawRect(
          brush = Brush.horizontalGradient(
            listOf(Color.Transparent, Color.White.copy(alpha = 0.035f), Color.Transparent),
          ),
          topLeft = Offset(offsetX - size.width * 0.5f, -size.height * 0.4f),
          size = Size(stripeW, size.height * 1.8f),
        )
        drawRect(
          brush = Brush.horizontalGradient(
            listOf(Color.Transparent, accentColor.copy(alpha = 0.045f), Color.Transparent),
          ),
          topLeft = Offset(offsetX - size.width * 0.12f, -size.height * 0.4f),
          size = Size(stripeW * 1.25f, size.height * 1.8f),
        )
      }
    }

    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
      modifier = Modifier.padding(horizontal = 32.dp),
    ) {
      Box(contentAlignment = Alignment.Center) {
        // Pulsing acoustic ring around the cute headphone mascot
        Box(
          modifier = Modifier
            .size(164.dp)
            .graphicsLayer {
              scaleX = pulseScale
              scaleY = pulseScale
            }
            .clip(CircleShape)
            .background(
              Brush.radialGradient(
                listOf(accentColor.copy(alpha = 0.22f), Color.Transparent),
              ),
            ),
        )

        RhythmHeadphoneBuddy(
          sizeDp = 136,
          accentColor = accentColor,
          isAwake = true,
          animateLoop = true,
        )
      }

      Spacer(Modifier.height(22.dp))

      Text(
        text = "Refreshing your vibe...",
        color = Color.White,
        fontSize = 18.sp,
        fontWeight = FontWeight.Black,
        letterSpacing = (-0.2).sp,
      )
      Spacer(Modifier.height(6.dp))
      Text(
        text = "Updating Trending hits, mixes & Sync room ready",
        color = Color.White.copy(alpha = 0.62f),
        fontSize = 12.sp,
      )

      Spacer(Modifier.height(16.dp))

      // Crisp 5-bar rhythm wave pill
      Row(
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
          .clip(CircleShape)
          .background(Color.White.copy(alpha = 0.07f))
          .border(1.dp, accentColor.copy(alpha = 0.35f), CircleShape)
          .padding(horizontal = 14.dp, vertical = 8.dp),
      ) {
        listOf(10f, 18f, 14f, 20f, 11f).forEachIndexed { idx, h ->
          val t = ((wavePhase + idx * 0.21f) % 1f).let { p ->
            val tri = if (p < 0.5f) p * 2f else (1f - p) * 2f
            0.42f + 0.58f * tri
          }
          Box(
            modifier = Modifier
              .width(3.5.dp)
              .height((h * t).dp)
              .clip(CircleShape)
              .background(Brush.verticalGradient(listOf(Color.White, accentColor))),
          )
        }
      }
    }
  }
}

/**
 * Custom RhythmX cute headphone mascot painted in pure vector Compose Canvas:
 * - Soft rounded white spirit/orb body with crisp dark ink outline
 * - Lavender-to-Rose glowing rounded headphone band + cushioned earcups
 * - Expressive eyes that switch from relaxed curved arcs (`︶ ︶`) to bright oval eyes
 *   with white sparkles + rhythmic blinking + head bobbing when refreshing.
 */
@Composable
fun RhythmHeadphoneBuddy(
  sizeDp: Int,
  accentColor: Color,
  isAwake: Boolean,
  animateLoop: Boolean,
  tiltDegrees: Float = 0f,
) {
  val inf = rememberInfiniteTransition(label = "buddyMotion")
  val bobFraction by inf.animateFloat(
    initialValue = 0f,
    targetValue = 1f,
    animationSpec = infiniteRepeatable(
      animation = tween(720, easing = FastOutSlowInEasing),
      repeatMode = RepeatMode.Reverse,
    ),
    label = "bob",
  )

  // Periodic natural eye blink: open -> crisp blink close -> open again
  val eyeOpenProgress by inf.animateFloat(
    initialValue = 1f,
    targetValue = 1f,
    animationSpec = infiniteRepeatable(
      animation = keyframes {
        durationMillis = 2200
        0f at 0
        1f at 260
        1f at 1380
        0f at 1520
        1f at 1660
        0f at 1800
        1f at 1960
        1f at 2200
      },
      repeatMode = RepeatMode.Restart,
    ),
    label = "blink",
  )

  val bobOffsetY = if (animateLoop) (bobFraction - 0.5f) * 8f else 0f
  val squashX = if (animateLoop) 1f + (0.5f - bobFraction) * 0.045f else 1f
  val squashY = if (animateLoop) 1f - (0.5f - bobFraction) * 0.045f else 1f
  val rockTilt = if (animateLoop) (bobFraction - 0.5f) * 5f else tiltDegrees
  val openAmt = if (!isAwake) 0f else if (animateLoop) eyeOpenProgress else 1f

  Canvas(
    modifier = Modifier
      .size(sizeDp.dp)
      .graphicsLayer {
        translationY = bobOffsetY
        scaleX = squashX
        scaleY = squashY
        rotationZ = rockTilt
      },
  ) {
    val w = size.width
    val h = size.height
    val ink = Color(0xFF0A090F)
    val bandGlow = Color(0xFFC4B5FD)
    val blushColor = Color(0xFFA78BFA).copy(alpha = 0.62f)
    val outlineW = w * 0.048f

    // 1. Soft drop shadow beneath mascot
    drawOval(
      color = Color.Black.copy(alpha = 0.35f),
      topLeft = Offset(w * 0.22f, h * 0.87f),
      size = Size(w * 0.56f, h * 0.09f),
    )

    // 2. Curved over-ear headphone band
    val bandPath = Path().apply {
      moveTo(w * 0.16f, h * 0.52f)
      cubicTo(w * 0.15f, h * 0.10f, w * 0.85f, h * 0.10f, w * 0.84f, h * 0.52f)
    }
    drawPath(
      path = bandPath,
      color = ink,
      style = Stroke(width = w * 0.095f, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
    drawPath(
      path = bandPath,
      brush = Brush.horizontalGradient(listOf(bandGlow, accentColor, bandGlow)),
      style = Stroke(width = w * 0.042f, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )

    // 3. Cute rounded spirit/orb body with subtle bottom-left corner flip
    val bodyPath = Path().apply {
      moveTo(w * 0.20f, h * 0.52f)
      cubicTo(w * 0.20f, h * 0.18f, w * 0.80f, h * 0.18f, w * 0.80f, h * 0.52f)
      lineTo(w * 0.80f, h * 0.72f)
      cubicTo(w * 0.80f, h * 0.83f, w * 0.70f, h * 0.85f, w * 0.52f, h * 0.85f)
      lineTo(w * 0.25f, h * 0.85f)
      cubicTo(w * 0.20f, h * 0.85f, w * 0.19f, h * 0.81f, w * 0.20f, h * 0.75f)
      close()
    }
    drawPath(path = bodyPath, color = Color(0xFFFAFAFF))
    drawPath(
      path = bodyPath,
      color = ink,
      style = Stroke(width = outlineW, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )

    // 4. Left & right cushioned white earcups
    drawRoundRect(
      color = Color.White,
      topLeft = Offset(w * 0.10f, h * 0.44f),
      size = Size(w * 0.125f, h * 0.22f),
      cornerRadius = CornerRadius(w * 0.06f, w * 0.06f),
    )
    drawRoundRect(
      color = ink,
      topLeft = Offset(w * 0.10f, h * 0.44f),
      size = Size(w * 0.125f, h * 0.22f),
      cornerRadius = CornerRadius(w * 0.06f, w * 0.06f),
      style = Stroke(width = outlineW * 0.85f),
    )

    drawRoundRect(
      color = Color.White,
      topLeft = Offset(w * 0.775f, h * 0.44f),
      size = Size(w * 0.125f, h * 0.22f),
      cornerRadius = CornerRadius(w * 0.06f, w * 0.06f),
    )
    drawRoundRect(
      color = ink,
      topLeft = Offset(w * 0.775f, h * 0.44f),
      size = Size(w * 0.125f, h * 0.22f),
      cornerRadius = CornerRadius(w * 0.06f, w * 0.06f),
      style = Stroke(width = outlineW * 0.85f),
    )

    // 5. Rosy pastel cheeks
    drawCircle(color = blushColor, radius = w * 0.055f, center = Offset(w * 0.30f, h * 0.65f))
    drawCircle(color = blushColor, radius = w * 0.055f, center = Offset(w * 0.70f, h * 0.65f))

    // 6. Tiny cute center nose ^
    val nosePath = Path().apply {
      moveTo(w * 0.465f, h * 0.605f)
      quadraticTo(w * 0.50f, h * 0.545f, w * 0.535f, h * 0.605f)
    }
    drawPath(
      path = nosePath,
      color = ink,
      style = Stroke(width = outlineW * 0.72f, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )

    // 7. Expressive blinking eyes (closed happy curve `︶ ︶` <-> wide bright oval eyes)
    val leftEyeCx = w * 0.37f
    val rightEyeCx = w * 0.63f
    val eyeCy = h * 0.555f
    if (openAmt < 0.28f) {
      val arcW = w * 0.072f
      val drop = h * 0.036f
      listOf(leftEyeCx, rightEyeCx).forEach { cx ->
        val closedEye = Path().apply {
          moveTo(cx - arcW, eyeCy - drop * 0.2f)
          quadraticTo(cx, eyeCy + drop * 1.15f, cx + arcW, eyeCy - drop * 0.2f)
        }
        drawPath(
          path = closedEye,
          color = ink,
          style = Stroke(width = outlineW * 0.75f, cap = StrokeCap.Round),
        )
      }
    } else {
      val ew = w * 0.095f
      val eh = (h * 0.135f * openAmt).coerceAtLeast(h * 0.025f)
      listOf(leftEyeCx, rightEyeCx).forEach { cx ->
        drawOval(
          color = ink,
          topLeft = Offset(cx - ew / 2f, eyeCy - eh / 2f),
          size = Size(ew, eh),
        )
        if (openAmt > 0.6f) {
          drawCircle(
            color = Color.White,
            radius = ew * 0.24f,
            center = Offset(cx - ew * 0.14f, eyeCy - eh * 0.2f),
          )
        }
      }
    }
  }
}
