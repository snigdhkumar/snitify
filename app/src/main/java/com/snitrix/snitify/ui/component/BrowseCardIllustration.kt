package com.snitrix.snitify.ui.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class BrowseIllustrationType {
    VINYL_RECORD,
    HEADPHONES,
    CASSETTE,
    SOUND_WAVES,
    HEART_NOTES,
    DISCO_STAR,
    LOFI_MOON,
    GUITAR_PICK,
    MICROPHONE,
    LOTUS_BELL,
    SYNTH_GRID,
    SUNBURST
}

@Composable
fun BrowseCardIllustration(
    type: BrowseIllustrationType,
    accentColor: Color,
    containerTint: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(66.dp)
            .shadow(4.dp, RoundedCornerShape(12.dp), ambientColor = Color.Black.copy(alpha = 0.25f))
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.92f))
            .padding(6.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w / 2f
            val cy = h / 2f
            val r = minOf(w, h) / 2f

            when (type) {
                BrowseIllustrationType.VINYL_RECORD -> {
                    drawCircle(color = accentColor, radius = r * 0.92f)
                    drawCircle(color = Color.White.copy(alpha = 0.25f), radius = r * 0.68f, style = Stroke(width = 2.5f))
                    drawCircle(color = containerTint, radius = r * 0.36f)
                    drawCircle(color = Color.White, radius = r * 0.12f)
                }
                BrowseIllustrationType.HEADPHONES -> {
                    drawArc(
                        color = accentColor,
                        startAngle = 180f,
                        sweepAngle = 180f,
                        useCenter = false,
                        topLeft = Offset(w * 0.16f, h * 0.16f),
                        size = Size(w * 0.68f, h * 0.68f),
                        style = Stroke(width = w * 0.13f, cap = StrokeCap.Round)
                    )
                    drawRoundRect(
                        color = containerTint,
                        topLeft = Offset(w * 0.08f, h * 0.48f),
                        size = Size(w * 0.22f, h * 0.36f),
                        cornerRadius = CornerRadius(w * 0.1f, w * 0.1f)
                    )
                    drawRoundRect(
                        color = containerTint,
                        topLeft = Offset(w * 0.70f, h * 0.48f),
                        size = Size(w * 0.22f, h * 0.36f),
                        cornerRadius = CornerRadius(w * 0.1f, w * 0.1f)
                    )
                }
                BrowseIllustrationType.CASSETTE -> {
                    drawRoundRect(
                        color = accentColor,
                        topLeft = Offset(w * 0.06f, h * 0.20f),
                        size = Size(w * 0.88f, h * 0.60f),
                        cornerRadius = CornerRadius(w * 0.10f, w * 0.10f)
                    )
                    drawRoundRect(
                        color = Color.White,
                        topLeft = Offset(w * 0.18f, h * 0.32f),
                        size = Size(w * 0.64f, h * 0.24f),
                        cornerRadius = CornerRadius(w * 0.05f, w * 0.05f)
                    )
                    drawCircle(color = containerTint, radius = r * 0.13f, center = Offset(w * 0.33f, h * 0.44f))
                    drawCircle(color = containerTint, radius = r * 0.13f, center = Offset(w * 0.67f, h * 0.44f))
                }
                BrowseIllustrationType.SOUND_WAVES -> {
                    val bars = listOf(0.35f, 0.75f, 0.95f, 0.55f, 0.80f)
                    val barW = w * 0.11f
                    val gap = (w - bars.size * barW) / (bars.size + 1)
                    bars.forEachIndexed { idx, frac ->
                        val bh = h * 0.78f * frac
                        val bx = gap + idx * (barW + gap)
                        drawRoundRect(
                            color = if (idx % 2 == 0) accentColor else containerTint,
                            topLeft = Offset(bx, (h - bh) / 2f),
                            size = Size(barW, bh),
                            cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                        )
                    }
                }
                BrowseIllustrationType.HEART_NOTES -> {
                    val path = Path().apply {
                        moveTo(cx, h * 0.82f)
                        cubicTo(w * 0.06f, h * 0.56f, w * 0.08f, h * 0.18f, cx, h * 0.34f)
                        cubicTo(w * 0.92f, h * 0.18f, w * 0.94f, h * 0.56f, cx, h * 0.82f)
                    }
                    drawPath(path = path, color = containerTint)
                    drawCircle(color = accentColor, radius = r * 0.14f, center = Offset(cx - w * 0.12f, h * 0.52f))
                }
                BrowseIllustrationType.DISCO_STAR -> {
                    val path = Path()
                    val points = 8
                    for (i in 0 until points * 2) {
                        val radius = if (i % 2 == 0) r * 0.92f else r * 0.44f
                        val angle = (i * PI / points) - PI / 2.0
                        val px = cx + (radius * cos(angle)).toFloat()
                        val py = cy + (radius * sin(angle)).toFloat()
                        if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                    }
                    path.close()
                    drawPath(path = path, color = containerTint)
                    drawCircle(color = accentColor, radius = r * 0.24f)
                }
                BrowseIllustrationType.LOFI_MOON -> {
                    drawCircle(color = accentColor, radius = r * 0.76f, center = Offset(cx - w * 0.06f, cy))
                    drawCircle(color = Color.White, radius = r * 0.58f, center = Offset(cx + w * 0.16f, cy - h * 0.10f))
                    drawCircle(color = containerTint, radius = r * 0.12f, center = Offset(w * 0.76f, h * 0.24f))
                }
                BrowseIllustrationType.GUITAR_PICK -> {
                    val path = Path().apply {
                        moveTo(cx, h * 0.88f)
                        cubicTo(w * 0.08f, h * 0.52f, w * 0.14f, h * 0.14f, cx, h * 0.14f)
                        cubicTo(w * 0.86f, h * 0.14f, w * 0.92f, h * 0.52f, cx, h * 0.88f)
                    }
                    drawPath(path = path, color = accentColor)
                    drawLine(
                        color = Color.White,
                        start = Offset(w * 0.34f, h * 0.38f),
                        end = Offset(w * 0.66f, h * 0.38f),
                        strokeWidth = 4f,
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = containerTint,
                        start = Offset(w * 0.38f, h * 0.52f),
                        end = Offset(w * 0.62f, h * 0.52f),
                        strokeWidth = 4f,
                        cap = StrokeCap.Round
                    )
                }
                BrowseIllustrationType.MICROPHONE -> {
                    drawRoundRect(
                        color = accentColor,
                        topLeft = Offset(w * 0.32f, h * 0.10f),
                        size = Size(w * 0.36f, h * 0.50f),
                        cornerRadius = CornerRadius(w * 0.18f, w * 0.18f)
                    )
                    drawArc(
                        color = containerTint,
                        startAngle = 0f,
                        sweepAngle = 180f,
                        useCenter = false,
                        topLeft = Offset(w * 0.22f, h * 0.26f),
                        size = Size(w * 0.56f, h * 0.44f),
                        style = Stroke(width = 5f, cap = StrokeCap.Round)
                    )
                    drawLine(
                        color = accentColor,
                        start = Offset(cx, h * 0.70f),
                        end = Offset(cx, h * 0.88f),
                        strokeWidth = 5f,
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = accentColor,
                        start = Offset(w * 0.34f, h * 0.88f),
                        end = Offset(w * 0.66f, h * 0.88f),
                        strokeWidth = 5f,
                        cap = StrokeCap.Round
                    )
                }
                BrowseIllustrationType.LOTUS_BELL -> {
                    drawArc(
                        color = containerTint,
                        startAngle = 180f,
                        sweepAngle = 180f,
                        useCenter = true,
                        topLeft = Offset(w * 0.16f, h * 0.18f),
                        size = Size(w * 0.68f, h * 0.76f)
                    )
                    drawRoundRect(
                        color = accentColor,
                        topLeft = Offset(w * 0.12f, h * 0.56f),
                        size = Size(w * 0.76f, h * 0.14f),
                        cornerRadius = CornerRadius(w * 0.07f, w * 0.07f)
                    )
                    drawCircle(color = accentColor, radius = r * 0.13f, center = Offset(cx, h * 0.78f))
                }
                BrowseIllustrationType.SYNTH_GRID -> {
                    val cell = w * 0.24f
                    val gap = w * 0.08f
                    val start = (w - (3 * cell + 2 * gap)) / 2f
                    for (row in 0..2) {
                        for (col in 0..2) {
                            val color = if ((row + col) % 2 == 0) accentColor else containerTint
                            drawRoundRect(
                                color = color,
                                topLeft = Offset(start + col * (cell + gap), start + row * (cell + gap)),
                                size = Size(cell, cell),
                                cornerRadius = CornerRadius(4f, 4f)
                            )
                        }
                    }
                }
                BrowseIllustrationType.SUNBURST -> {
                    drawCircle(color = containerTint, radius = r * 0.52f)
                    for (i in 0 until 8) {
                        val angle = i * PI / 4.0
                        val sx = cx + (r * 0.64f * cos(angle)).toFloat()
                        val sy = cy + (r * 0.64f * sin(angle)).toFloat()
                        val ex = cx + (r * 0.90f * cos(angle)).toFloat()
                        val ey = cy + (r * 0.90f * sin(angle)).toFloat()
                        drawLine(
                            color = accentColor,
                            start = Offset(sx, sy),
                            end = Offset(ex, ey),
                            strokeWidth = 5f,
                            cap = StrokeCap.Round
                        )
                    }
                }
            }
        }
    }
}
