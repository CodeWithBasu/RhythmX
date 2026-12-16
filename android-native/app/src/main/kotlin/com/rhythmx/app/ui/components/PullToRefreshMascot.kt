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
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rhythmx.app.ui.theme.DynamicThemeColors
import com.rhythmx.app.ui.theme.RhythmTheme
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * GPU-accelerated zero-jitter Pull-to-Refresh container matching RhythmX's active dynamic theme:
 * - Uses `graphicsLayer { translationY }` (no layout passes during pull/spring release)
 * - Pull-down: reveals clean theme-tinted status text ABOVE the headphone buddy (zero pill bar)
 * - Release: holds smoothly in place showing ONLY the blinking, theme-colored RhythmX headphone mascot
 */
@Composable
fun RhythmPullToRefreshBox(
  isRefreshing: Boolean,
  enabled: Boolean,
  themeColors: DynamicThemeColors,
  onRefresh: () -> Unit,
  modifier: Modifier = Modifier,
  content: @Composable () -> Unit,
) {
  val density = LocalDensity.current
  val haptic = LocalHapticFeedback.current
  val thresholdPx = with(density) { 112.dp.toPx() }
  val refreshingHoldPx = with(density) { 148.dp.toPx() }
  var rawDragPx by remember { mutableFloatStateOf(0f) }
  var crossedThreshold by remember { mutableStateOf(false) }

  val targetRubberPx = remember(rawDragPx, isRefreshing, enabled) {
    when {
      !enabled -> 0f
      isRefreshing -> refreshingHoldPx
      rawDragPx <= 0f -> 0f
      else -> (thresholdPx * 1.46f) * (1f - exp(-rawDragPx / (thresholdPx * 1.24f)))
    }
  }

  val animatedPullPx by animateFloatAsState(
    targetValue = targetRubberPx,
    animationSpec = spring(
      dampingRatio = if (isRefreshing) Spring.DampingRatioNoBouncy else Spring.DampingRatioLowBouncy,
      stiffness = if (rawDragPx > 0f && !isRefreshing) 1400f else Spring.StiffnessMediumLow,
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
        val currentRubber = (thresholdPx * 1.46f) * (1f - exp(-rawDragPx / (thresholdPx * 1.24f)))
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
        if (!isRefreshing && rawDragPx > 0f) rawDragPx = 0f
        return Velocity.Zero
      }
    }
  }

  val slotVisible = enabled && (isRefreshing || animatedPullPx > 2f)

  Box(
    modifier = modifier
      .fillMaxSize()
      .nestedScroll(pullConnection),
  ) {
    val palette = RhythmTheme
    // Seamless dynamic-theme reveal behind shifted content (pure RenderNode opacity)
    if (slotVisible) {
      val bgAlpha = (animatedPullPx / thresholdPx).coerceIn(0f, 1f)
      val gradientColors = if (palette.isDefaultCrimsonDark) {
        listOf(
          lerp(Color(0xFF0A0205), themeColors.heroBottom, 0.55f),
          lerp(Color(0xFF16040A), themeColors.heroTop, 0.36f),
          themeColors.heroBottom,
        )
      } else {
        listOf(
          palette.backdropRadialTop,
          palette.backdropRadialMid,
          palette.backdropBase,
        )
      }
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(176.dp)
          .graphicsLayer { alpha = bgAlpha }
          .background(Brush.verticalGradient(colors = gradientColors)),
      )
    }

    // Main UI slides strictly on GPU RenderNode (`translationY`) — zero relayout jitter!
    Box(
      modifier = Modifier
        .fillMaxSize()
        .graphicsLayer { translationY = animatedPullPx },
    ) {
      content()
    }

    // Fixed-bounds GPU overlay header — never changes layout bounds between pull & release!
    if (slotVisible) {
      val revealAlpha = if (isRefreshing) 1f else ((animatedPullPx - 28f) / (thresholdPx * 0.45f)).coerceIn(0f, 1f)
      val pullScale = if (isRefreshing) 1f else (0.64f + pullProgress * 0.36f).coerceIn(0.64f, 1.04f)
      val slideShift = (animatedPullPx - refreshingHoldPx).coerceAtMost(14f) * 0.45f
      val ready = pullProgress >= 0.95f

      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(148.dp)
          .statusBarsPadding()
          .graphicsLayer {
            alpha = revealAlpha
            translationY = if (isRefreshing) 0f else slideShift.coerceAtLeast(-28f)
          },
        contentAlignment = Alignment.Center,
      ) {
        AnimatedContent(
          targetState = isRefreshing,
          transitionSpec = {
            (fadeIn(tween(180)) + scaleIn(initialScale = 0.92f, animationSpec = tween(220))) togetherWith
              (fadeOut(tween(130)) + scaleOut(targetScale = 0.94f, animationSpec = tween(150)))
          },
          label = "pullToRefreshingLogoSwitch",
        ) { refreshing ->
          if (refreshing) {
            Box(contentAlignment = Alignment.Center) {
              RefreshingMascotAura(themeColors = themeColors)
              RhythmHeadphoneBuddy(
                sizeDp = 76,
                themeColors = themeColors,
                isAwake = true,
                animateLoop = true,
              )
            }
          } else {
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
                color = if (ready) palette.accent else palette.textPrimary.copy(alpha = 0.84f),
                fontSize = 11.5.sp,
                fontWeight = if (ready) FontWeight.Bold else FontWeight.Medium,
                letterSpacing = 0.2.sp,
              )
              val pullEyeOpen = ((pullProgress - 0.35f) / 0.60f).coerceIn(0f, 1f)
              RhythmHeadphoneBuddy(
                sizeDp = 50,
                themeColors = themeColors,
                isAwake = ready,
                animateLoop = false,
                tiltDegrees = ((pullProgress - 0.5f) * 8f).coerceIn(-6f, 6f),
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
private fun RefreshingMascotAura(themeColors: DynamicThemeColors) {
  val inf = rememberInfiniteTransition(label = "auraPulse")
  val pulse by inf.animateFloat(
    initialValue = 0.90f,
    targetValue = 1.24f,
    animationSpec = infiniteRepeatable(
      animation = tween(900, easing = FastOutSlowInEasing),
      repeatMode = RepeatMode.Reverse,
    ),
    label = "glowScale",
  )

  Box(
    modifier = Modifier
      .size(108.dp)
      .graphicsLayer {
        scaleX = pulse
        scaleY = pulse
      }
      .clip(CircleShape)
      .background(
        Brush.radialGradient(
          listOf(themeColors.accent.copy(alpha = 0.34f), themeColors.surfaceTint.copy(alpha = 0.12f), Color.Transparent),
        ),
      ),
  )
}

/**
 * Custom RhythmX cute headphone mascot painted in pure vector Compose Canvas,
 * themed dynamically to [themeColors] so every song/mood palette harmonizes seamlessly.
 */
@Composable
fun RhythmHeadphoneBuddy(
  sizeDp: Int,
  themeColors: DynamicThemeColors,
  isAwake: Boolean,
  animateLoop: Boolean,
  tiltDegrees: Float = 0f,
  openOverride: Float? = null,
) {
  val groovePhase: Float
  val eyeOpenProgress: Float
  if (animateLoop) {
    val inf = rememberInfiniteTransition(label = "buddyMotion")
    val g by inf.animateFloat(
      initialValue = 0f,
      targetValue = (2.0 * PI).toFloat(),
      animationSpec = infiniteRepeatable(
        animation = tween(1400, easing = androidx.compose.animation.core.LinearEasing),
        repeatMode = RepeatMode.Restart,
      ),
      label = "groovePhase",
    )

    // Continuous buttery blink cycle (smooth easing keyframes, zero sudden snaps)
    val e by inf.animateFloat(
      initialValue = 0f,
      targetValue = 1f,
      animationSpec = infiniteRepeatable(
        animation = keyframes {
          durationMillis = 1550
          0f at 0 using FastOutSlowInEasing
          1.04f at 220 using FastOutSlowInEasing
          1.0f at 540
          0f at 680 using FastOutSlowInEasing
          0f at 840
          1.04f at 1040 using FastOutSlowInEasing
          1.0f at 1200
          0f at 1340 using FastOutSlowInEasing
          0f at 1440
          0.45f at 1550
        },
        repeatMode = RepeatMode.Restart,
      ),
      label = "blinkOpenClose",
    )
    groovePhase = g
    eyeOpenProgress = e
  } else {
    groovePhase = 0f
    eyeOpenProgress = 0f
  }

  val bounceSin = if (animateLoop) sin(groovePhase.toDouble()).toFloat() else 0f
  val rockSin = if (animateLoop) sin((groovePhase / 2f).toDouble()).toFloat() else 0f

  val bobOffsetY = if (animateLoop) bounceSin * 6.5f else 0f
  val squashX = if (animateLoop) 1f - bounceSin * 0.042f else 1f
  val squashY = if (animateLoop) 1f + bounceSin * 0.042f else 1f
  val rockTilt = if (animateLoop) rockSin * 6.5f else tiltDegrees
  val openAmt = when {
    animateLoop -> eyeOpenProgress
    openOverride != null -> openOverride
    isAwake -> 1f
    else -> 0f
  }

  val accent = themeColors.accent
  val secondaryGlow = lerp(Color.White, accent, 0.38f)
  val bodyFill = lerp(Color(0xFFFAFAFF), accent, 0.06f)
  val ink = lerp(Color(0xFF10060B), themeColors.heroBottom, 0.4f)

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
    val blushColor = accent.copy(alpha = if (openAmt > 0.35f) 0.42f else 0.24f)
    val outlineW = w * 0.048f

    // 1. Soft shadow beneath mascot
    drawOval(
      color = Color.Black.copy(alpha = 0.36f),
      topLeft = Offset(w * 0.22f, h * 0.875f),
      size = Size(w * 0.56f, h * 0.085f),
    )

    // 2. Theme-glowing headphone headband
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
      brush = Brush.horizontalGradient(listOf(accent, secondaryGlow, accent)),
      style = Stroke(width = w * 0.044f, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )

    // 3. Cute rounded spirit/orb body
    val bodyPath = Path().apply {
      moveTo(w * 0.20f, h * 0.51f)
      cubicTo(w * 0.20f, h * 0.17f, w * 0.80f, h * 0.17f, w * 0.80f, h * 0.51f)
      lineTo(w * 0.80f, h * 0.72f)
      cubicTo(w * 0.80f, h * 0.83f, w * 0.70f, h * 0.85f, w * 0.52f, h * 0.85f)
      lineTo(w * 0.25f, h * 0.85f)
      cubicTo(w * 0.20f, h * 0.85f, w * 0.19f, h * 0.81f, w * 0.20f, h * 0.75f)
      close()
    }
    drawPath(path = bodyPath, color = bodyFill)
    drawPath(
      path = bodyPath,
      color = ink,
      style = Stroke(width = outlineW, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )

    // 4. Cushioned earcups tinted with active RhythmX accent inner rings
    val earBounce = if (animateLoop) bounceSin * (h * 0.012f) else 0f
    listOf(w * 0.10f, w * 0.775f).forEachIndexed { idx, xPos ->
      val cupY = h * 0.435f + earBounce
      val padX = if (idx == 0) xPos + w * 0.092f else xPos + w * 0.004f
      drawRoundRect(
        color = bodyFill,
        topLeft = Offset(xPos, cupY),
        size = Size(w * 0.125f, h * 0.22f),
        cornerRadius = CornerRadius(w * 0.06f, w * 0.06f),
      )
      drawRoundRect(
        color = accent,
        topLeft = Offset(padX, cupY + h * 0.03f),
        size = Size(w * 0.030f, h * 0.16f),
        cornerRadius = CornerRadius(w * 0.015f, w * 0.015f),
      )
      drawRoundRect(
        color = ink,
        topLeft = Offset(xPos, cupY),
        size = Size(w * 0.125f, h * 0.22f),
        cornerRadius = CornerRadius(w * 0.06f, w * 0.06f),
        style = Stroke(width = outlineW * 0.85f),
      )
    }

    // 5. Theme-tinted pastel blush cheeks
    drawCircle(color = blushColor, radius = w * 0.056f, center = Offset(w * 0.295f, h * 0.645f))
    drawCircle(color = blushColor, radius = w * 0.056f, center = Offset(w * 0.705f, h * 0.645f))

    // 6. Tiny delicate center nose `^`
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

    // 7. Expressive open <-> close eyes
    val leftEyeCx = w * 0.37f
    val rightEyeCx = w * 0.63f
    val eyeCy = h * 0.545f
    if (openAmt < 0.28f) {
      val squeeze = 1f - (openAmt / 0.28f)
      val arcW = w * 0.074f
      val drop = h * (0.016f + 0.025f * squeeze)
      listOf(leftEyeCx, rightEyeCx).forEach { cx ->
        val closedEye = Path().apply {
          moveTo(cx - arcW, eyeCy - drop * 0.16f)
          quadraticTo(cx, eyeCy + drop * 1.15f, cx + arcW, eyeCy - drop * 0.16f)
        }
        drawPath(
          path = closedEye,
          color = ink,
          style = Stroke(width = outlineW * 0.72f, cap = StrokeCap.Round),
        )
      }
    } else {
      val normalizedOpen = ((openAmt - 0.28f) / 0.72f).coerceIn(0f, 1.08f)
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
            color = secondaryGlow,
            radius = ew * 0.12f,
            center = Offset(cx + ew * 0.17f, eyeCy + eh * 0.20f),
          )
        }
      }
    }

    // 8. Theme-tinted micro sound sparkles when jamming
    if (animateLoop) {
      val sparkleAlpha = (0.35f + 0.55f * ((bounceSin + 1f) / 2f)).coerceIn(0.25f, 0.9f)
      drawCircle(
        color = secondaryGlow.copy(alpha = sparkleAlpha),
        radius = w * 0.022f,
        center = Offset(w * 0.07f, h * 0.31f - earBounce * 1.3f),
      )
      drawCircle(
        color = accent.copy(alpha = sparkleAlpha),
        radius = w * 0.020f,
        center = Offset(w * 0.93f, h * 0.31f + earBounce * 1.3f),
      )
    }
  }
}
