package com.snitrix.snitify.ui.component.lyrics

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.snitrix.snitify.R
import com.snitrix.snitify.data.lyrics.LyricsEntry
import com.snitrix.snitify.data.lyrics.LyricsUiState
import kotlinx.coroutines.delay

private val SpotifyGreen = Color(0xFF1ED760)

/**
 * Embedded Synced Lyrics Card displayed at the bottom of NowPlayingScreen:
 * - Shows ~3-4 visible lines:
 *     abc (subdued)
 *     def (HIGHLIGHTED: active playing line)
 *     ghi (subdued)
 * - Auto-scrolls smoothly as music plays
 * - Glides up/down in real-time when the user scrubs the slider left/right
 * - Tapping any line seeks playback directly to that timestamp
 */
@Composable
fun EmbeddedLyricsCard(
    lyricsState: LyricsUiState,
    currentProgressMs: Long,
    onSeekTo: (Long) -> Unit,
    modifier: Modifier = Modifier,
    isScrubbing: Boolean = false,
    scrubPositionMs: Long? = null
) {
    val cardHeight = 158.dp

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(cardHeight)
            .clip(RoundedCornerShape(14.dp)),
        contentAlignment = Alignment.Center
    ) {
        when (lyricsState) {
            is LyricsUiState.Loading -> {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier.fillMaxSize()
                ) {
                    val appColors = com.snitrix.snitify.ui.theme.LocalAppThemeColors.current
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = appColors.primaryAccent,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Loading lyrics...",
                        color = appColors.onSurfaceVariant,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            is LyricsUiState.Success -> {
                val lines = lyricsState.result.lines
                if (lines.isEmpty()) {
                    NoLyricsFallback()
                } else {
                    val listState = rememberLazyListState()

                    val effectiveMs = if (isScrubbing && scrubPositionMs != null) {
                        scrubPositionMs
                    } else {
                        currentProgressMs
                    }

                    val activeIndex by remember(effectiveMs, lines) {
                        derivedStateOf {
                            val idx = lines.indexOfLast { effectiveMs >= it.timeMs }
                            if (idx >= 0) idx else 0
                        }
                    }

                    // Only pause autoscroll when user is actively dragging the list
                    val isDragged by listState.interactionSource.collectIsDraggedAsState()
                    var userInteracting by remember { mutableStateOf(false) }

                    LaunchedEffect(isDragged) {
                        if (isDragged) {
                            userInteracting = true
                        } else if (userInteracting) {
                            delay(3000)
                            userInteracting = false
                        }
                    }

                    // Auto-scroll when activeIndex changes or while scrubbing
                    LaunchedEffect(activeIndex, userInteracting, isScrubbing) {
                        if ((!userInteracting || isScrubbing) && activeIndex in lines.indices) {
                            listState.animateScrollToItem(
                                index = activeIndex,
                                scrollOffset = 0
                            )
                        }
                    }

                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(top = 40.dp, bottom = 16.dp, start = 4.dp, end = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        itemsIndexed(
                            items = lines,
                            key = { idx, item -> "${item.timeMs}_$idx" }
                        ) { index, entry ->
                            val isActive = index == activeIndex
                            EmbeddedLyricsLine(
                                entry = entry,
                                isActive = isActive,
                                currentProgressMs = effectiveMs,
                                onClick = {
                                    onSeekTo(entry.timeMs)
                                }
                            )
                        }
                    }
                }
            }

            is LyricsUiState.Error, LyricsUiState.Idle -> {
                NoLyricsFallback()
            }
        }
    }
}

@Composable
private fun EmbeddedLyricsLine(
    entry: LyricsEntry,
    isActive: Boolean,
    currentProgressMs: Long,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scale by animateFloatAsState(
        targetValue = if (isActive) 1.03f else 1.0f,
        animationSpec = tween(200),
        label = "lyricsLineScale"
    )

    val appColors = com.snitrix.snitify.ui.theme.LocalAppThemeColors.current
    val textColor by animateColorAsState(
        targetValue = if (isActive) appColors.onBackground else appColors.onSurfaceVariant.copy(alpha = 0.55f),
        animationSpec = tween(200),
        label = "lyricsTextColor"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(vertical = 4.dp, horizontal = 8.dp)
            .scale(scale)
    ) {
        val words = entry.words
        if (isActive && words != null && words.isNotEmpty()) {
            // Word-by-word karaoke highlight
            val annotated = buildAnnotatedString {
                words.forEach { word ->
                    val isPast = currentProgressMs >= word.endMs
                    val isCurrent = currentProgressMs in word.startMs until word.endMs
                    val wordColor = when {
                        isCurrent -> appColors.onBackground
                        isPast -> appColors.onBackground
                        else -> appColors.onSurfaceVariant.copy(alpha = 0.55f)
                    }
                    val weight = if (isCurrent || isPast) FontWeight.Bold else FontWeight.SemiBold

                    withStyle(
                        style = SpanStyle(
                            color = wordColor,
                            fontWeight = weight,
                            fontSize = 18.sp
                        )
                    ) {
                        append(word.text)
                    }
                    if (word.hasTrailingSpace) append(" ")
                }
            }
            Text(
                text = annotated,
                lineHeight = 24.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        } else {
            Text(
                text = entry.text,
                color = textColor,
                fontSize = if (isActive) 18.sp else 15.sp,
                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                lineHeight = if (isActive) 24.sp else 21.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun NoLyricsFallback() {
    val appColors = com.snitrix.snitify.ui.theme.LocalAppThemeColors.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier.fillMaxSize().padding(16.dp)
    ) {
        Icon(
            painter = painterResource(id = R.drawable.encore_icon_lyrics_24),
            contentDescription = null,
            tint = appColors.onSurfaceVariant.copy(alpha = 0.55f),
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Lyrics not available for this track",
            color = appColors.onSurfaceVariant.copy(alpha = 0.65f),
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center
        )
    }
}
