package com.example.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.DarkBlue
import com.example.ui.theme.DarkGold
import com.example.ui.theme.DarkTeal
import com.example.ui.theme.DarkTextPrimary
import com.example.ui.theme.DarkTextSecondary
import com.example.ui.theme.SplashBackdropBottom
import com.example.ui.theme.SplashBackdropCore
import com.example.ui.theme.SplashBackdropTop
import com.example.ui.theme.SplashPillBorder
import com.example.ui.theme.SplashPillSurface
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

object SplashTransitionPolicy {
  const val MIN_SPLASH_DURATION_MS = 1250L
  const val MAX_SPLASH_TIMEOUT_MS = 3800L

  fun shouldDismissSplash(
    elapsedMs: Long,
    isInitialLoadSettled: Boolean,
  ): Boolean {
    if (elapsedMs < MIN_SPLASH_DURATION_MS) return false
    return isInitialLoadSettled || elapsedMs >= MAX_SPLASH_TIMEOUT_MS
  }
}

@Composable
fun SplashScreen(
  modifier: Modifier = Modifier,
) {
  val emblemScale = remember { Animatable(0.68f) }
  val emblemAlpha = remember { Animatable(0f) }
  val titleAlpha = remember { Animatable(0f) }
  val titleOffsetPx = remember { Animatable(26f) }
  val subtitleAlpha = remember { Animatable(0f) }
  val footerAlpha = remember { Animatable(0f) }

  LaunchedEffect(Unit) {
    launch {
      emblemAlpha.animateTo(
        targetValue = 1f,
        animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
      )
    }
    launch {
      emblemScale.animateTo(
        targetValue = 1f,
        animationSpec = spring(
          dampingRatio = 0.62f,
          stiffness = Spring.StiffnessMediumLow,
        ),
      )
    }
    launch {
      delay(200)
      launch {
        titleAlpha.animateTo(
          targetValue = 1f,
          animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
        )
      }
      titleOffsetPx.animateTo(
        targetValue = 0f,
        animationSpec = tween(durationMillis = 450, easing = FastOutSlowInEasing),
      )
    }
    launch {
      delay(360)
      subtitleAlpha.animateTo(
        targetValue = 1f,
        animationSpec = tween(durationMillis = 400, easing = FastOutSlowInEasing),
      )
    }
    launch {
      delay(480)
      footerAlpha.animateTo(
        targetValue = 1f,
        animationSpec = tween(durationMillis = 380, easing = FastOutSlowInEasing),
      )
    }
  }

  val infiniteTransition = rememberInfiniteTransition(label = "splash_ambient")
  val orbitalRotation by infiniteTransition.animateFloat(
    initialValue = 0f,
    targetValue = 360f,
    animationSpec = infiniteRepeatable(
      animation = tween(durationMillis = 4200, easing = LinearEasing),
      repeatMode = RepeatMode.Restart,
    ),
    label = "orbital_rotation",
  )
  val pulseProgress by infiniteTransition.animateFloat(
    initialValue = 0.88f,
    targetValue = 1.08f,
    animationSpec = infiniteRepeatable(
      animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
      repeatMode = RepeatMode.Reverse,
    ),
    label = "halo_pulse",
  )
  val shimmerFraction by infiniteTransition.animateFloat(
    initialValue = -0.35f,
    targetValue = 1.35f,
    animationSpec = infiniteRepeatable(
      animation = tween(durationMillis = 1250, easing = FastOutSlowInEasing),
      repeatMode = RepeatMode.Restart,
    ),
    label = "progress_shimmer",
  )

  Box(
    modifier = modifier
      .fillMaxSize()
      .background(
        brush = Brush.verticalGradient(
          colors = listOf(
            SplashBackdropTop,
            SplashBackdropCore,
            SplashBackdropBottom,
          ),
        ),
      )
      .statusBarsPadding()
      .navigationBarsPadding()
      .testTag("splash_screen"),
  ) {
    // Architectural stadium pitch & spotlight ambient geometry
    Canvas(modifier = Modifier.fillMaxSize()) {
      val center = Offset(size.width * 0.5f, size.height * 0.43f)
      val minDim = size.minDimension

      // Soft stadium floodlight aura
      drawCircle(
        brush = Brush.radialGradient(
          colors = listOf(
            DarkBlue.copy(alpha = 0.22f),
            DarkTeal.copy(alpha = 0.08f),
            Color.Transparent,
          ),
          center = center,
          radius = minDim * 0.62f * pulseProgress,
        ),
        center = center,
        radius = minDim * 0.62f * pulseProgress,
      )

      // Subtle architectural stadium center circles & pitch lines
      drawCircle(
        color = DarkTextPrimary.copy(alpha = 0.04f),
        radius = minDim * 0.34f,
        center = center,
        style = Stroke(width = 1.2.dp.toPx()),
      )
      drawCircle(
        color = DarkBlue.copy(alpha = 0.08f),
        radius = minDim * 0.48f,
        center = center,
        style = Stroke(width = 1.dp.toPx()),
      )
      drawLine(
        color = DarkTextPrimary.copy(alpha = 0.035f),
        start = Offset(0f, center.y),
        end = Offset(size.width, center.y),
        strokeWidth = 1.dp.toPx(),
      )
    }

    // Center hero emblem + typography
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
      modifier = Modifier
        .align(Alignment.Center)
        .padding(horizontal = 32.dp)
        .padding(bottom = 36.dp)
        .widthIn(max = 420.dp),
    ) {
      Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
          .size(180.dp)
          .alpha(emblemAlpha.value)
          .scale(emblemScale.value),
      ) {
        // Rotating dual-tone luminous arc sweep around crest
        Canvas(modifier = Modifier.fillMaxSize()) {
          val strokeWidth = 2.6.dp.toPx()
          val ringDiameter = size.minDimension - strokeWidth * 2f
          val topLeft = Offset(strokeWidth, strokeWidth)

          drawCircle(
            color = DarkBlue.copy(alpha = 0.16f),
            radius = ringDiameter / 2f,
            center = center,
            style = Stroke(width = 1.dp.toPx()),
          )

          rotate(degrees = orbitalRotation) {
            drawArc(
              brush = Brush.sweepGradient(
                colors = listOf(
                  Color.Transparent,
                  DarkBlue.copy(alpha = 0.85f),
                  DarkTeal.copy(alpha = 0.95f),
                  DarkGold.copy(alpha = 0.75f),
                  Color.Transparent,
                ),
              ),
              startAngle = 0f,
              sweepAngle = 210f,
              useCenter = false,
              topLeft = topLeft,
              size = Size(ringDiameter, ringDiameter),
              style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
            )
          }
        }

        // Brand emblem plate matching #0B1425 canvas cleanly
        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier
            .size(144.dp)
            .clip(CircleShape)
            .background(SplashBackdropCore)
            .border(
              width = 1.25.dp,
              brush = Brush.linearGradient(
                colors = listOf(
                  DarkBlue.copy(alpha = 0.55f),
                  DarkTeal.copy(alpha = 0.45f),
                  DarkGold.copy(alpha = 0.35f),
                ),
              ),
              shape = CircleShape,
            ),
        ) {
          Image(
            painter = painterResource(id = R.drawable.img_malaeb_logo),
            contentDescription = stringResource(R.string.app_name),
            contentScale = ContentScale.Crop,
            modifier = Modifier
              .fillMaxSize()
              .clip(CircleShape)
              .testTag("splash_logo"),
          )
        }
      }

      Spacer(modifier = Modifier.height(26.dp))

      Text(
        text = stringResource(R.string.app_name),
        style = MaterialTheme.typography.displaySmall.copy(
          fontSize = 36.sp,
          fontWeight = FontWeight.ExtraBold,
          letterSpacing = 0.5.sp,
        ),
        color = DarkTextPrimary,
        textAlign = TextAlign.Center,
        modifier = Modifier
          .alpha(titleAlpha.value)
          .graphicsLayer {
            translationY = titleOffsetPx.value
          }
          .testTag("splash_title"),
      )

      Spacer(modifier = Modifier.height(8.dp))

      Text(
        text = stringResource(R.string.app_subtitle),
        style = MaterialTheme.typography.bodyMedium.copy(
          fontSize = 15.sp,
          fontWeight = FontWeight.Medium,
        ),
        color = DarkTextSecondary,
        textAlign = TextAlign.Center,
        modifier = Modifier.alpha(subtitleAlpha.value),
      )

      Spacer(modifier = Modifier.height(16.dp))

      // Sleek tri-color brand accent bar
      Box(
        modifier = Modifier
          .width(72.dp)
          .height(3.5.dp)
          .alpha(subtitleAlpha.value)
          .clip(RoundedCornerShape(50))
          .background(
            brush = Brush.horizontalGradient(
              colors = listOf(DarkBlue, DarkTeal, DarkGold),
            ),
          ),
      )
    }

    // Bottom live-loading status capsule + animated shimmer bar
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      modifier = Modifier
        .align(Alignment.BottomCenter)
        .padding(horizontal = 24.dp, vertical = 28.dp)
        .widthIn(max = 360.dp)
        .alpha(footerAlpha.value),
    ) {
      Surface(
        color = SplashPillSurface,
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.dp, SplashPillBorder),
        modifier = Modifier.testTag("splash_loading_indicator"),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
        ) {
          Box(
            modifier = Modifier
              .size(8.dp)
              .scale(pulseProgress)
              .clip(CircleShape)
              .background(DarkTeal),
          )
          Text(
            text = stringResource(R.string.splash_loading_subtitle),
            style = MaterialTheme.typography.labelMedium.copy(
              fontWeight = FontWeight.SemiBold,
            ),
            color = DarkTextPrimary.copy(alpha = 0.9f),
          )
        }
      }

      Spacer(modifier = Modifier.height(14.dp))

      Canvas(
        modifier = Modifier
          .fillMaxWidth(0.55f)
          .height(3.dp),
      ) {
        val radius = CornerRadius(size.height / 2f, size.height / 2f)
        drawRoundRect(
          color = SplashPillBorder.copy(alpha = 0.7f),
          cornerRadius = radius,
        )
        val segmentWidth = size.width * 0.42f
        val startX = (size.width + segmentWidth) * shimmerFraction - segmentWidth
        val clampedStart = startX.coerceIn(0f, size.width)
        val clampedEnd = (startX + segmentWidth).coerceIn(0f, size.width)
        if (clampedEnd > clampedStart) {
          drawRoundRect(
            brush = Brush.horizontalGradient(
              colors = listOf(DarkBlue, DarkTeal),
              startX = clampedStart,
              endX = clampedEnd,
            ),
            topLeft = Offset(clampedStart, 0f),
            size = Size(clampedEnd - clampedStart, size.height),
            cornerRadius = radius,
          )
        }
      }
    }
  }
}
