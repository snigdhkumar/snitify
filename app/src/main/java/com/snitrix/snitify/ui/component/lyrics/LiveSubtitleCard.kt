package com.snitrix.snitify.ui.component.lyrics

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.snitrix.snitify.R
import com.snitrix.snitify.data.lyrics.LyricsUiState

@Composable
fun LiveSubtitleCard(
    lyricsState: LyricsUiState,
    currentProgressMs: Long,
    primaryAccent: Color,
    onExpandLyrics: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cardShape = RoundedCornerShape(16.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(Color(0x1CFFFFFF))
            .border(1.dp, Color(0x28FFFFFF), cardShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onExpandLyrics
            )
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Column {
            // Header Row: Badge & Action Hint
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_lyrics),
                        contentDescription = null,
                        tint = primaryAccent,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "LIVE SUBTITLES",
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "EXPAND",
                        color = primaryAccent,
                        fontSize = 11.sp,
                        lineHeight = 14.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        painter = painterResource(id = R.drawable.ic_chevron_down),
                        contentDescription = "Expand",
                        tint = primaryAccent,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Subtitle Content
            when (lyricsState) {
                is LyricsUiState.Success -> {
                    val lines = lyricsState.result.lines
                    val activeIndex = lines.indexOfLast { currentProgressMs >= it.timeMs }
                    val activeEntry = if (activeIndex != -1) lines[activeIndex] else null

                    AnimatedContent(
                        targetState = activeEntry,
                        transitionSpec = {
                            (slideInVertically { it / 2 } + fadeIn()) togetherWith
                                    (slideOutVertically { -it / 2 } + fadeOut())
                        },
                        label = "activeSubtitleLine"
                    ) { entry ->
                        if (entry != null) {
                            val words = entry.words
                            if (words != null && words.isNotEmpty()) {
                                val annotated = buildAnnotatedString {
                                    words.forEach { word ->
                                        val isCurrentOrPast = currentProgressMs >= word.startMs
                                        withStyle(
                                            SpanStyle(
                                                color = if (isCurrentOrPast) Color.White else Color.White.copy(alpha = 0.40f),
                                                fontWeight = if (isCurrentOrPast) FontWeight.Bold else FontWeight.Medium
                                            )
                                        ) {
                                            append(word.text)
                                        }
                                        if (word.hasTrailingSpace) append(" ")
                                    }
                                }
                                Text(
                                    text = annotated,
                                    fontSize = 17.sp,
                                    lineHeight = 24.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            } else {
                                Text(
                                    text = entry.text,
                                    color = Color.White,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold,
                                    lineHeight = 24.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        } else {
                            Text(
                                text = "♪ (Instrumental intro) ♪",
                                color = Color.White.copy(alpha = 0.55f),
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Normal
                            )
                        }
                    }
                }
                is LyricsUiState.Loading -> {
                    Text(
                        text = "Syncing live subtitles...",
                        color = Color.White.copy(alpha = 0.45f),
                        fontSize = 14.sp
                    )
                }
                is LyricsUiState.Error, LyricsUiState.Idle -> {
                    Text(
                        text = "Tap to view lyrics",
                        color = Color.White.copy(alpha = 0.45f),
                        fontSize = 14.sp
                    )
                }
            }
        }
    }
}
