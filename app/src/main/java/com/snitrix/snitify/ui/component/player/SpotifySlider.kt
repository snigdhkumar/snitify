package com.snitrix.snitify.ui.component.player

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private val DefaultActiveColor = Color(0xFF1ED760) // Spotify Green
private val DefaultInactiveColor = Color(0xFF535353) // Charcoal Grey
private val ThumbWhite = Color.White

/**
 * Authentic Spotify Music Slider matching Screenshot 2:
 * - Thick rounded track (~6.5dp) with active green & inactive grey
 * - Tall vertical white pill thumb (~25dp tall, ~4.5dp wide) centered over the track
 * - Smooth horizontal drag & tap scrubbing with live feedback
 */
@Composable
fun SpotifySlider(
    value: Float, // 0.0f .. 1.0f
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    onValueChangeFinished: (() -> Unit)? = null,
    activeColor: Color = DefaultActiveColor,
    inactiveColor: Color = DefaultInactiveColor,
    thumbColor: Color = ThumbWhite,
    trackHeight: Dp = 6.5.dp,
    thumbWidth: Dp = 4.5.dp,
    thumbHeight: Dp = 25.dp
) {
    val density = LocalDensity.current
    val trackHeightPx = with(density) { trackHeight.toPx() }
    val thumbWidthPx = with(density) { thumbWidth.toPx() }
    val thumbHeightPx = with(density) { thumbHeight.toPx() }
    val thumbCornerRadiusPx = thumbWidthPx / 2f

    val clampedValue = value.coerceIn(0f, 1f)
    var isDragging by remember { mutableStateOf(false) }
    var dragProgress by remember { mutableFloatStateOf(clampedValue) }

    val displayProgress = if (isDragging) dragProgress else clampedValue

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(38.dp) // Generous touch target
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val totalWidth = size.width.toFloat()
                    if (totalWidth > 0) {
                        val newProgress = (offset.x / totalWidth).coerceIn(0f, 1f)
                        onValueChange(newProgress)
                        onValueChangeFinished?.invoke()
                    }
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        isDragging = true
                        val totalWidth = size.width.toFloat()
                        if (totalWidth > 0) {
                            val newProgress = (offset.x / totalWidth).coerceIn(0f, 1f)
                            dragProgress = newProgress
                            onValueChange(newProgress)
                        }
                    },
                    onDragEnd = {
                        isDragging = false
                        onValueChange(dragProgress)
                        onValueChangeFinished?.invoke()
                    },
                    onDragCancel = {
                        isDragging = false
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        val totalWidth = size.width.toFloat()
                        if (totalWidth > 0) {
                            val newProgress = (change.position.x / totalWidth).coerceIn(0f, 1f)
                            dragProgress = newProgress
                            onValueChange(newProgress)
                        }
                    }
                )
            }
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val canvasWidth = size.width
            val canvasHeight = size.height
            val centerY = canvasHeight / 2f

            // 1. Draw Inactive Track (Right background bar)
            drawLine(
                color = inactiveColor,
                start = Offset(x = 0f, y = centerY),
                end = Offset(x = canvasWidth, y = centerY),
                strokeWidth = trackHeightPx,
                cap = StrokeCap.Round
            )

            // 2. Compute Thumb X position
            val thumbCenterX = (displayProgress * canvasWidth).coerceIn(0f, canvasWidth)

            // 3. Draw Active Track (Left green bar)
            if (thumbCenterX > 0f) {
                drawLine(
                    color = activeColor,
                    start = Offset(x = 0f, y = centerY),
                    end = Offset(x = thumbCenterX, y = centerY),
                    strokeWidth = trackHeightPx,
                    cap = StrokeCap.Round
                )
            }

            // 4. Draw Tall Vertical White Pill Thumb (Screenshot 2)
            val thumbLeft = (thumbCenterX - (thumbWidthPx / 2f)).coerceIn(0f, canvasWidth - thumbWidthPx)
            val thumbTop = centerY - (thumbHeightPx / 2f)

            drawRoundRect(
                color = thumbColor,
                topLeft = Offset(x = thumbLeft, y = thumbTop),
                size = Size(width = thumbWidthPx, height = thumbHeightPx),
                cornerRadius = CornerRadius(thumbCornerRadiusPx, thumbCornerRadiusPx)
            )
        }
    }
}
