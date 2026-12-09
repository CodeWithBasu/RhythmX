package com.rhythmx.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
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
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Elastic inline Pull-to-Refresh container:
 * - While pulling down: shifts content down cleanly and reveals status text ABOVE the mascot logo (no pill bar).
 * - On release (`isRefreshing = true`): holds a clean top header slot showing ONLY the animated blinking
 *   RhythmX headphone mascot (no text, no pill box, and no full-screen "Refreshing your vibe..." overlay page).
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
  val thresholdPx = with(density) { 114.dp.toPx() }
  val refreshingHoldPx = with(density) { 148.dp.toPx() }
  var rawDragPx by remember { mutableFloatStateOf(0f) }
  var crossedThreshold by remember { mutableStateOf(false) }

  val targetRubberPx = remember(rawDragPx, isRefreshing, enabled) {
    when {
      !enabled -> 0f
      isRefreshing -> refreshingHoldPx
      rawDragPx <= 0f -> 0f
      else -> (thresholdPx * 1.48f) * (1f - exp(-rawDragPx / (thresholdPx * 1.22f)))
    }
  }

  val animatedPullPx by animateFloatAsState(
    targetValue = targetRubberPx,
    animationSpec = spring(
      dampingRatio = if (isRefreshing) Spring.DampingRatioLowBouncy else Spring.DampingRatioNoBouncy,
      stiffness = if (rawDragPx > 0f && !isRefreshing) Spring.StiffnessHigh else Spring.StiffnessMediumLow,
    ),
    label = "pullOffset",
  )

  val pullProgress = if (isRefreshing) 1f else (targetRubberPx / thresholdPx).coerceIn(0f, 1.35f)

  LaunchedEffect(pullProgress, enabled, isRefreshing) {
    val nowCrossed = enabled && !isRefreshing && pullProgress >= 0.95f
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
        val currentRubber = (thresholdPx * 1.48f) * (1f - exp(-rawDragPx / (thresholdPx * 1.22f)))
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

      override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
        if (!isRefreshing && rawDragPx > 0f) {
          rawDragPx = 0f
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
    val showHeader = enabled && (isRefreshing || animatedPullPx > 4f)
    val headerHeightDp = with(density) { animatedPullPx.toDp() }.coerceAtLeast(if (isRefreshing) 148.dp else 0.dp)

    // Seamless crimson-obsidian backdrop strictly behind the shifted screen
    if (showHeader) {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(headerHeightDp + 28.dp)
          .background(
            Brush.verticalGradient(
              colors = listOf(
                Color(0xFF0A060B),
                accentColor.copy(alpha = 0.24f),
                Color(0xFF0D080D),
              ),
            ),
          ),
      )
    }

    // Main screen content stays visible and slides smoothly downward when pulled/refreshing
    Box(
      modifier = Modifier
        .fillMaxSize()
        .offset { IntOffset(0, animatedPullPx.roundToInt()) },
    ) {
      content()
    }

    // Inline top refresh slot (zero pill bar during pull, zero full-screen page on release)
    if (showHeader) {
      val revealAlpha = if (isRefreshing) 1f else ((animatedPullPx - 36f) / (thresholdPx * 0.44f)).coerceIn(0f, 1f)
      val pullScale = if (isRefreshing) 1f else (0.58f + pullProgress * 0.42f).coerceIn(0.58f, 1.06f)
      val ready = pullProgress >= 0.95f

      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(if (isRefreshing) 148.dp else headerHeightDp.coerceAtLeast(88.dp))
          .statusBarsPadding()
          .padding(bottom = if (isRefreshing) 6.dp else 10.dp)
          .alpha(revealAlpha),
        contentAlignment = if (isRefreshing) Alignment.Center else Alignment.BottomCenter,
      ) {
        AnimatedContent(
          targetState = isRefreshing,
          transitionSpec = {
            (fadeIn(tween(180)) + scaleIn(initialScale = 0.88f, animationSpec = tween(220))) togetherWith
              (fadeOut(tween(140)) + scaleOut(targetScale = 0.9f, animationSpec = tween(160)))
          },
          label = "pullToRefreshingLogoSwitch",
        ) { refreshing ->
          if (refreshing) {
            // RELEASED: ONLY the animated headphone mascot logo (open/close eyes + dance/tilt + soft glow)
            Box(
              modifier = Modifier.padding(bottom = 4.dp),
              contentAlignment = Alignment.Center,
            ) {
              RefreshingMascotAura(accentColor = accentColor)
              RhythmHeadphoneBuddy(
                sizeDp = 76,
                accentColor = accentColor,
                isAwake = true,
                animateLoop = true,
              )
            }
          } else {
            // PULLING DOWN: Status text cleanly stacked ABOVE the buddy logo (NO pill bar / box)
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(3.dp),
              modifier = Modifier.graphicsLayer {
                scaleX = pullScale
                scaleY = pullScale
              },
            ) {
              Text(
                text = if (ready) "Release to refresh ✨" else "Pull down to refresh",
                color = if (ready) Color.White else Color.White.copy(alpha = 0.82f),
                fontSize = 11.5.sp,
                fontWeight = if (ready) FontWeight.Bold else FontWeight.Medium,
                letterSpacing = 0.2.sp,
              )
              val pullEyeOpen = ((pullProgress - 0.35f) / 0.60f).coerceIn(0f, 1f)
              RhythmHeadphoneBuddy(
                sizeDp = 48,
                accentColor = accentColor,
                isAwake = ready,
                animateLoop = false,
                tiltDegrees = ((pullProgress - 0.5f) * 10f).coerceIn(-7f, 7f),
                openOverride = pullEyeOpen,
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun RefreshingMascotAura(accentColor: Color) {
  val inf = rememberInfiniteTransition(label = "auraPulse")
  val pulse by inf.animateFloat(
    initialValue = 0.88f,
    targetValue = 1.24f,
    animationSpec = infiniteRepeatable(
      animation = tween(820, easing = FastOutSlowInEasing),
      repeatMode = RepeatMode.Reverse,
    ),
    label = "glowScale",
  )

  Box(
    modifier = Modifier
      .size(104.dp)
      .graphicsLayer {
        scaleX = pulse
        scaleY = pulse
      }
      .clip(CircleShape)
      .background(
        Brush.radialGradient(
          listOf(accentColor.copy(alpha = 0.28f), Color.Transparent),
        ),
      ),
  )
}

/**
 * Custom RhythmX cute headphone mascot painted in pure vector Compose Canvas:
 * - Crisp rounded white spirit body with dark ink outline + cushioned white earcups
 * - Glowing rose-lavender acoustic headband
 * - Expressive animated eyelids that smoothly transition from cozy closed arcs (`︶ ︶`)
 *   to wide bright oval eyes with sparkles and rhythmic open <-> close blinks while jamming.
 */
@Composable
fun RhythmHeadphoneBuddy(
  sizeDp: Int,
  accentColor: Color,
  isAwake: Boolean,
  animateLoop: Boolean,
  tiltDegrees: Float = 0f,
  openOverride: Float? = null,
) {
  val inf = rememberInfiniteTransition(label = "buddyMotion")
  val groovePhase by inf.animateFloat(
    initialValue = 0f,
    targetValue = (2.0 * PI).toFloat(),
    animationSpec = infiniteRepeatable(
      animation = tween(1350, easing = FastOutSlowInEasing),
      repeatMode = RepeatMode.Restart,
    ),
    label = "groovePhase",
  )

  // Lively multi-blink cycle within 1500ms so eyes unmistakably open & close smoothly on release
  val eyeOpenProgress by inf.animateFloat(
    initialValue = 0f,
    targetValue = 1f,
    animationSpec = infiniteRepeatable(
      animation = keyframes {
        durationMillis = 1500
        0f at 0
        1.08f at 210
        1.0f at 330
        1.0f at 540
        0f at 670
        0f at 830
        1.06f at 1010
        1.0f at 1170
        0f at 1280
        0f at 1380
        0.55f at 1500
      },
      repeatMode = RepeatMode.Restart,
    ),
    label = "blinkOpenClose",
  )

  val bounceSin = if (animateLoop) sin(groovePhase.toDouble()).toFloat() else 0f
  val rockSin = if (animateLoop) sin((groovePhase / 2f).toDouble()).toFloat() else 0f

  val bobOffsetY = if (animateLoop) bounceSin * 7.5f else 0f
  val squashX = if (animateLoop) 1f - bounceSin * 0.055f else 1f
  val squashY = if (animateLoop) 1f + bounceSin * 0.055f else 1f
  val rockTilt = if (animateLoop) rockSin * 7.5f else tiltDegrees
  val openAmt = when {
    animateLoop -> eyeOpenProgress
    openOverride != null -> openOverride
    isAwake -> 1f
    else -> 0f
  }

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
    val blushColor = Color(0xFFA78BFA).copy(alpha = if (openAmt > 0.35f) 0.68f else 0.45f)
    val outlineW = w * 0.048f

    // 1. Soft drop shadow beneath buddy
    drawOval(
      color = Color.Black.copy(alpha = 0.36f),
      topLeft = Offset(w * 0.22f, h * 0.875f),
      size = Size(w * 0.56f, h * 0.085f),
    )

    // 2. Curved over-ear headphone headband
    val bandPath = Path().apply {
      moveTo(w * 0.16f, h * 0.51f)
      cubicTo(w * 0.15f, h * 0.09f, w * 0.85f, h * 0.09f, w * 0.84f, h * 0.51f)
    }
    drawPath(
      path = bandPath,
      color = ink,
      style = Stroke(width = w * 0.096f, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
    drawPath(
      path = bandPath,
      brush = Brush.horizontalGradient(listOf(bandGlow, accentColor, bandGlow)),
      style = Stroke(width = w * 0.044f, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )

    // 3. Cute rounded spirit/orb body with crisp dark ink stroke
    val bodyPath = Path().apply {
      moveTo(w * 0.20f, h * 0.51f)
      cubicTo(w * 0.20f, h * 0.17f, w * 0.80f, h * 0.17f, w * 0.80f, h * 0.51f)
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

    // 4. Cushioned white earcups with rose inner rim accent
    val earBounce = if (animateLoop) bounceSin * (h * 0.014f) else 0f
    listOf(w * 0.10f, w * 0.775f).forEachIndexed { idx, xPos ->
      val cupY = h * 0.435f + earBounce
      val padX = if (idx == 0) xPos + w * 0.095f else xPos
      drawRoundRect(
        color = accentColor.copy(alpha = 0.9f),
        topLeft = Offset(padX, cupY + h * 0.025f),
        size = Size(w * 0.035f, h * 0.17f),
        cornerRadius = CornerRadius(w * 0.02f, w * 0.02f),
      )
      drawRoundRect(
        color = Color.White,
        topLeft = Offset(xPos, cupY),
        size = Size(w * 0.125f, h * 0.22f),
        cornerRadius = CornerRadius(w * 0.06f, w * 0.06f),
      )
      drawRoundRect(
        color = ink,
        topLeft = Offset(xPos, cupY),
        size = Size(w * 0.125f, h * 0.22f),
        cornerRadius = CornerRadius(w * 0.06f, w * 0.06f),
        style = Stroke(width = outlineW * 0.85f),
      )
    }

    // 5. Pastel lavender-pink blush cheeks
    drawCircle(color = blushColor, radius = w * 0.056f, center = Offset(w * 0.295f, h * 0.645f))
    drawCircle(color = blushColor, radius = w * 0.056f, center = Offset(w * 0.705f, h * 0.645f))

    // 6. Tiny delicate center cat-nose `^` tucked cleanly below eye tops (never frowning)
    val nosePath = Path().apply {
      moveTo(w * 0.483f, h * 0.592f)
      lineTo(w * 0.500f, h * 0.568f)
      lineTo(w * 0.517f, h * 0.592f)
    }
    drawPath(
      path = nosePath,
      color = ink,
      style = Stroke(width = outlineW * 0.58f, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )

    // 7. Smoothly animated opening & closing eyes
    val leftEyeCx = w * 0.37f
    val rightEyeCx = w * 0.63f
    val eyeCy = h * 0.545f
    if (openAmt < 0.30f) {
      val squeeze = 1f - (openAmt / 0.30f)
      val arcW = w * 0.074f
      val drop = h * (0.018f + 0.024f * squeeze)
      listOf(leftEyeCx, rightEyeCx).forEach { cx ->
        val closedEye = Path().apply {
          moveTo(cx - arcW, eyeCy - drop * 0.18f)
          quadraticTo(cx, eyeCy + drop * 1.15f, cx + arcW, eyeCy - drop * 0.18f)
        }
        drawPath(
          path = closedEye,
          color = ink,
          style = Stroke(width = outlineW * 0.72f, cap = StrokeCap.Round),
        )
      }
    } else {
      val normalizedOpen = ((openAmt - 0.30f) / 0.70f).coerceIn(0f, 1.12f)
      val ew = w * 0.098f
      val eh = (h * (0.028f + 0.118f * normalizedOpen)).coerceAtLeast(h * 0.028f)
      listOf(leftEyeCx, rightEyeCx).forEach { cx ->
        drawOval(
          color = ink,
          topLeft = Offset(cx - ew / 2f, eyeCy - eh / 2f),
          size = Size(ew, eh),
        )
        if (normalizedOpen > 0.52f) {
          drawCircle(
            color = Color.White,
            radius = ew * 0.25f,
            center = Offset(cx - ew * 0.14f, eyeCy - eh * 0.19f),
          )
          drawCircle(
            color = bandGlow,
            radius = ew * 0.12f,
            center = Offset(cx + ew * 0.17f, eyeCy + eh * 0.20f),
          )
        }
      }
    }

    // 8. Playful mini sound sparkles beside earcups while actively refreshing
    if (animateLoop) {
      val sparkleAlpha = (0.35f + 0.55f * ((bounceSin + 1f) / 2f)).coerceIn(0.25f, 0.9f)
      drawCircle(
        color = bandGlow.copy(alpha = sparkleAlpha),
        radius = w * 0.022f,
        center = Offset(w * 0.07f, h * 0.31f - earBounce * 1.4f),
      )
      drawCircle(
        color = accentColor.copy(alpha = sparkleAlpha),
        radius = w * 0.020f,
        center = Offset(w * 0.93f, h * 0.31f + earBounce * 1.4f),
      )
    }
  }
}
