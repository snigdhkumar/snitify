package com.snitrix.snitify.ui.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.snitrix.snitify.R
import com.snitrix.snitify.ui.theme.LocalAppThemeColors
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Reusable Like/Favorite heart button with tactile spring pop + radial particle burst
 * when liked, and inward shrink-bounce + contracting fade ring when unliked.
 */
@Composable
fun AnimatedLikeButton(
    isLiked: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    showCircleBackground: Boolean = false,
    hitSize: Dp = 44.dp,
    circleSize: Dp = 38.dp,
    iconSize: Dp = 20.dp
) {
    val appColors = LocalAppThemeColors.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val heartScale = remember { Animatable(1f) }
    val likeBurstProgress = remember { Animatable(0f) }
    val unlikeRingProgress = remember { Animatable(0f) }

    val heartTint by animateColorAsState(
        targetValue = if (isLiked) appColors.primaryAccentBright else appColors.onBackground,
        animationSpec = tween(durationMillis = 220),
        label = "animatedHeartTint"
    )
    val circleBgColor by animateColorAsState(
        targetValue = when {
            isLiked -> appColors.primaryAccentBright.copy(alpha = 0.16f)
            appColors.isLight -> appColors.surface
            else -> Color.White.copy(alpha = 0.09f)
        },
        animationSpec = tween(durationMillis = 220),
        label = "animatedHeartBg"
    )

    val triggerEffect: () -> Unit = {
        val willLike = !isLiked
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        onToggle()
        scope.launch {
            if (willLike) {
                likeBurstProgress.snapTo(0f)
                launch {
                    likeBurstProgress.animateTo(
                        1f,
                        animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing)
                    )
                }
                heartScale.snapTo(0.8f)
                heartScale.animateTo(
                    1.34f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMedium
                    )
                )
                heartScale.animateTo(
                    1f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                )
            } else {
                unlikeRingProgress.snapTo(0f)
                launch {
                    unlikeRingProgress.animateTo(
                        1f,
                        animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing)
                    )
                }
                heartScale.snapTo(0.76f)
                heartScale.animateTo(
                    1f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMedium
                    )
                )
            }
        }
    }

    Box(
        modifier = modifier.size(hitSize),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val baseR = (if (showCircleBackground) circleSize else iconSize).toPx() / 2f

            val burst = likeBurstProgress.value
            if (burst in 0.01f..0.99f) {
                val ringAlpha = (1f - burst) * 0.7f
                val ringRadius = baseR + burst * 16.dp.toPx()
                drawCircle(
                    color = appColors.primaryAccentBright.copy(alpha = ringAlpha),
                    radius = ringRadius,
                    center = Offset(cx, cy),
                    style = Stroke(width = 2.dp.toPx() * (1f - burst * 0.5f))
                )
                val dotCount = 6
                val dotDist = baseR + burst * 18.dp.toPx()
                val dotRadius = 2.2.dp.toPx() * (1f - burst)
                for (i in 0 until dotCount) {
                    val angle = (i * (2.0 * PI / dotCount)) - PI / 2.0
                    val dx = cx + (dotDist * cos(angle)).toFloat()
                    val dy = cy + (dotDist * sin(angle)).toFloat()
                    drawCircle(
                        color = appColors.primaryAccentBright.copy(alpha = (1f - burst) * 0.9f),
                        radius = dotRadius,
                        center = Offset(dx, dy)
                    )
                }
            }

            val unlike = unlikeRingProgress.value
            if (unlike in 0.01f..0.99f) {
                val shrinkR = baseR * (1.25f - unlike * 0.45f)
                drawCircle(
                    color = appColors.onSurfaceVariant.copy(alpha = (1f - unlike) * 0.45f),
                    radius = shrinkR,
                    center = Offset(cx, cy),
                    style = Stroke(width = 1.5.dp.toPx())
                )
            }
        }

        val innerModifier = if (showCircleBackground) {
            Modifier
                .size(circleSize)
                .clip(CircleShape)
                .background(circleBgColor)
                .border(
                    1.dp,
                    if (isLiked) appColors.primaryAccentBright.copy(alpha = 0.35f)
                    else if (appColors.isLight) appColors.divider
                    else Color.White.copy(alpha = 0.08f),
                    CircleShape
                )
        } else {
            Modifier.size(hitSize)
        }

        Box(
            modifier = innerModifier.clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = triggerEffect
            ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(
                    id = if (isLiked) R.drawable.encore_icon_heart_active_24 else R.drawable.encore_icon_heart_24
                ),
                contentDescription = if (isLiked) "Remove from Liked Songs" else "Add to Liked Songs",
                tint = heartTint,
                modifier = Modifier
                    .size(iconSize)
                    .scale(heartScale.value)
            )
        }
    }
}
