package com.snitrix.snitify.ui.component.lyrics

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.snitrix.snitify.data.lyrics.LyricsEntry

@Composable
fun LyricsLineItem(
    entry: LyricsEntry,
    isActive: Boolean,
    currentProgressMs: Long,
    primaryAccent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scale by animateFloatAsState(
        targetValue = if (isActive) 1.04f else 1.0f,
        animationSpec = tween(250),
        label = "lineScale"
    )

    val textColor by animateColorAsState(
        targetValue = if (isActive) Color.White else Color.White.copy(alpha = 0.32f),
        animationSpec = tween(250),
        label = "lineColor"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(vertical = 10.dp, horizontal = 12.dp)
            .scale(scale)
    ) {
        val words = entry.words
        if (isActive && words != null && words.isNotEmpty()) {
            // Word-by-word karaoke illumination
            val annotatedString = buildAnnotatedString {
                words.forEach { word ->
                    val isPast = currentProgressMs >= word.endMs
                    val isCurrent = currentProgressMs in word.startMs until word.endMs

                    val wordColor = when {
                        isCurrent -> Color.White
                        isPast -> Color.White
                        else -> Color.White.copy(alpha = 0.40f)
                    }

                    val wordWeight = if (isCurrent) FontWeight.ExtraBold else FontWeight.Bold

                    withStyle(
                        style = SpanStyle(
                            color = wordColor,
                            fontWeight = wordWeight,
                            fontSize = 25.sp
                        )
                    ) {
                        append(word.text)
                    }
                    if (word.hasTrailingSpace) {
                        append(" ")
                    }
                }
            }

            Text(
                text = annotatedString,
                lineHeight = 36.sp,
                fontStyle = if (entry.isBackground) FontStyle.Italic else FontStyle.Normal
            )
        } else {
            // Standard line-level highlight
            Text(
                text = entry.text,
                color = textColor,
                fontSize = if (isActive) 25.sp else 18.sp,
                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                lineHeight = if (isActive) 36.sp else 28.sp,
                fontStyle = if (entry.isBackground) FontStyle.Italic else FontStyle.Normal
            )
        }
    }
}
