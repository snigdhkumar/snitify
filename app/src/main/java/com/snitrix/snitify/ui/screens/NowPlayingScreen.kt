package com.snitrix.snitify.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.snitrix.snitify.R
import com.snitrix.snitify.playback.PlaybackManager
import com.snitrix.snitify.data.lyrics.LyricsUiState
import com.snitrix.snitify.ui.component.SpotifyAsyncImage
import com.snitrix.snitify.ui.component.lyrics.EmbeddedLyricsCard
import com.snitrix.snitify.ui.component.player.PlayerOptionsMenuBottomSheet
import com.snitrix.snitify.ui.component.player.SleepTimerBottomSheet
import com.snitrix.snitify.ui.component.player.SpotifySlider
import com.snitrix.snitify.ui.component.playlist.SaveToPlaylistBottomSheet
import com.snitrix.snitify.ui.theme.ThemeManager
import com.snitrix.snitify.ui.viewmodel.MusicViewModel
import com.snitrix.snitify.ui.viewmodel.PlaybackMode
import com.snitrix.snitify.ui.viewmodel.TrackTransitionType
import com.snitrix.snitify.utils.rememberDominantColor
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeChild

private val SpotifyGreen = Color(0xFF1DB954)
private val TextSubtle = Color(0xFFB3B3B3)
private val DarkBase = Color(0xFF121212)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NowPlayingScreen(
    viewModel: MusicViewModel,
    onDismiss: () -> Unit,
    hazeState: HazeState,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val currentTrack by viewModel.currentTrack.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()
    val progressMs by viewModel.progressMs.collectAsState()
    val durationMs by viewModel.durationMs.collectAsState()
    val likedTrackIds by viewModel.likedTrackIds.collectAsState()
    val isTrackLoading by viewModel.isTrackLoading.collectAsState()
    val transitionType by viewModel.transitionType.collectAsState()

    val playbackMode by viewModel.playbackMode.collectAsState()
    val playbackSourceInfo by viewModel.playbackSourceInfo.collectAsState()
    val sleepTimerMinutes by viewModel.sleepTimerMinutesRemaining.collectAsState()
    val isSleepTimerEndOfTrack by viewModel.sleepTimerEndOfTrack.collectAsState()

    val lyricsState by viewModel.lyricsState.collectAsState()
    val lyricsEnabled by ThemeManager.lyricsEnabled.collectAsState()

    var showMenuDialog by remember { mutableStateOf(false) }
    var showPlaylistSelectDialog by remember { mutableStateOf(false) }
    var showSleepTimerDialog by remember { mutableStateOf(false) }

    // High-precision clock for smooth progress without ExoPlayer ticks
    var liveProgressMs by remember { mutableStateOf(progressMs) }
    LaunchedEffect(isPlaying, progressMs) {
        liveProgressMs = progressMs
        if (isPlaying) {
            while (true) {
                liveProgressMs = viewModel.getInterpolatedPositionMs()
                kotlinx.coroutines.delay(32)
            }
        }
    }

    BackHandler(enabled = true) {
        onDismiss()
    }

    val track = currentTrack ?: return

    // Dynamic thumbnail background gradient extraction (100% solid opacity)
    val dominantColor = rememberDominantColor(track.finalCover)
    val animatedBgColor by animateColorAsState(
        targetValue = dominantColor,
        animationSpec = tween(durationMillis = 500),
        label = "playerDynamicBg"
    )

    val config = LocalConfiguration.current
    val screenHeight = config.screenHeightDp.dp
    val density = LocalDensity.current
    val screenHeightPx = with(density) { screenHeight.toPx() }

    // 100% opaque solid background: darkened dominant color blending into Spotify Black (#121212)
    val solidDominantColor = Color(
        red = (animatedBgColor.red * 0.70f).coerceIn(0f, 1f),
        green = (animatedBgColor.green * 0.70f).coerceIn(0f, 1f),
        blue = (animatedBgColor.blue * 0.70f).coerceIn(0f, 1f),
        alpha = 1.0f
    )
    val solidMidColor = Color(
        red = (animatedBgColor.red * 0.35f).coerceIn(0f, 1f),
        green = (animatedBgColor.green * 0.35f).coerceIn(0f, 1f),
        blue = (animatedBgColor.blue * 0.35f).coerceIn(0f, 1f),
        alpha = 1.0f
    )
    val backgroundBrush = Brush.verticalGradient(
        colors = listOf(
            solidDominantColor,
            solidMidColor,
            DarkBase,
            DarkBase
        ),
        startY = 0f,
        endY = screenHeightPx * 0.75f
    )

    val trackDurationMs = (track.duration * 1000L).coerceAtLeast(0L)
    val effectiveDurationMs = if (durationMs > 0) durationMs else trackDurationMs

    // Progress formatting
    val progressSec = (liveProgressMs / 1000).coerceAtLeast(0)
    val durationSec = (effectiveDurationMs / 1000).coerceAtLeast(0)
    val progressStr = String.format("%d:%02d", progressSec / 60, progressSec % 60)
    val durationStr = String.format("%d:%02d", durationSec / 60, durationSec % 60)
    val progressFraction = if (effectiveDurationMs > 0) (liveProgressMs.toFloat() / effectiveDurationMs).coerceIn(0f, 1f) else 0f

    val isLiked = likedTrackIds.contains(track.id)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(DarkBase)
            .background(backgroundBrush)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { /* Consume clicks to prevent background pass-through */ }
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(bottom = if (lyricsEnabled) 0.dp else 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // ─── 1. TOP BAR (Screenshot 1) ────────────────────────────────────────────────
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Left: Chevron Down (official Encore icon)
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clickable(
                            onClick = onDismiss,
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.encore_icon_chevron_down_24),
                        contentDescription = "Collapse",
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }

                // Center: Context Header & Playlist Title
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
                ) {
                    Text(
                        text = playbackSourceInfo.header.uppercase(),
                        color = TextSubtle,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = if (playbackSourceInfo.title.isNotBlank()) playbackSourceInfo.title else (track.album.ifBlank { "Snitify" }),
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }

                // Right: 3-dots Menu Icon
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clickable(
                            onClick = { showMenuDialog = true },
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ),
                    contentAlignment = Alignment.CenterEnd
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.encore_icon_more_android_24),
                        contentDescription = "Options",
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(if (lyricsEnabled) 18.dp else 4.dp))

            // ─── 2. ALBUM ARTWORK (Responsive ratio matching Screenshot 1) ──
            val artworkModifier = if (lyricsEnabled) {
                Modifier
                    .weight(1f, fill = false)
                    .fillMaxWidth(0.88f)
                    .heightIn(max = 295.dp)
                    .padding(vertical = 4.dp)
            } else {
                Modifier
                    .weight(1f)
                    .fillMaxWidth(0.86f)
                    .padding(vertical = 16.dp)
            }

            Box(
                modifier = artworkModifier,
                contentAlignment = Alignment.Center
            ) {
                AnimatedContent(
                    targetState = track,
                    transitionSpec = {
                        when (transitionType) {
                            TrackTransitionType.SLIDE_PREV -> {
                                (slideInHorizontally(animationSpec = tween(300)) { -it } + fadeIn()) togetherWith
                                        (slideOutHorizontally(animationSpec = tween(300)) { it } + fadeOut())
                            }
                            TrackTransitionType.SLIDE_NEXT -> {
                                (slideInHorizontally(animationSpec = tween(300)) { it } + fadeIn()) togetherWith
                                        (slideOutHorizontally(animationSpec = tween(300)) { -it } + fadeOut())
                            }
                            else -> {
                                fadeIn(animationSpec = tween(250)) togetherWith fadeOut(animationSpec = tween(250))
                            }
                        }
                    },
                    label = "trackAlbumArtTransition"
                ) { targetTrack ->
                    val artworkCornerRadius = 8.dp
                    SpotifyAsyncImage(
                        model = targetTrack.withHighResCover().finalCover,
                        contentDescription = "Album Artwork",
                        contentScale = ContentScale.Crop,
                        shape = RoundedCornerShape(artworkCornerRadius),
                        fallbackIconRes = R.drawable.encore_icon_track_24,
                        modifier = Modifier
                            .fillMaxHeight()
                            .aspectRatio(1f, matchHeightConstraintsFirst = true)
                            .shadow(elevation = 16.dp, shape = RoundedCornerShape(artworkCornerRadius))
                    )
                }
            }

            Spacer(modifier = Modifier.height(if (lyricsEnabled) 4.dp else 12.dp))

            // ─── 3. TRACK INFO & FAVORITE HEART BUTTON (Screenshot 1) ──────────────────────
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        text = track.title,
                        color = Color.White,
                        fontSize = if (track.title.length > 25) 20.sp else 23.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = track.artist,
                        color = TextSubtle,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Heart Button (Favourite)
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clickable(
                            onClick = {
                                viewModel.toggleLike(track)
                                Toast.makeText(
                                    context,
                                    if (!isLiked) "Added to Liked Songs" else "Removed from Liked Songs",
                                    Toast.LENGTH_SHORT
                                ).show()
                            },
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(
                            id = if (isLiked) R.drawable.encore_icon_heart_active_24 else R.drawable.encore_icon_heart_24
                        ),
                        contentDescription = "Favorite",
                        tint = if (isLiked) SpotifyGreen else Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(if (lyricsEnabled) 6.dp else 14.dp))

            // ─── 4. SEEK BAR & TIMESTAMPS (Screenshot 2: Authentic Spotify Slider) ─────────
            var sliderPosition by remember { mutableStateOf<Float?>(null) }
            val currentSliderValue = sliderPosition ?: progressFraction

            // Compute scrub timestamp for live timestamps & live lyrics scrolling
            val scrubPositionMs = sliderPosition?.let { (it * effectiveDurationMs).toLong() }
            val effectiveProgressMs = scrubPositionMs ?: liveProgressMs
            val displayProgressSec = (effectiveProgressMs / 1000).coerceAtLeast(0)
            val displayProgressStr = String.format("%d:%02d", displayProgressSec / 60, displayProgressSec % 60)

            SpotifySlider(
                value = currentSliderValue,
                onValueChange = { sliderPosition = it },
                onValueChangeFinished = {
                    sliderPosition?.let { viewModel.seekTo(it) }
                    sliderPosition = null
                },
                modifier = Modifier.fillMaxWidth()
            )

            // Timestamps below slider
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = displayProgressStr,
                    color = TextSubtle,
                    fontSize = 12.sp
                )
                Text(
                    text = durationStr,
                    color = TextSubtle,
                    fontSize = 12.sp
                )
            }

            Spacer(modifier = Modifier.height(if (lyricsEnabled) 6.dp else if (screenHeight < 720.dp) 16.dp else 24.dp))

            // ─── 5. PLAYBACK CONTROLS ROW (Screenshot 1) ──────────────────────────────────
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Item 1: Dynamic Shuffle & Repeat Button (Leftmost)
                val isModeActive = playbackMode != PlaybackMode.NORMAL
                val modeIcon = when (playbackMode) {
                    PlaybackMode.NORMAL -> R.drawable.encore_icon_shuffle_24
                    PlaybackMode.SHUFFLE -> R.drawable.encore_icon_shuffle_24
                    PlaybackMode.REPEAT_ALL -> R.drawable.encore_icon_repeat_24
                    PlaybackMode.REPEAT_ONE -> R.drawable.encore_icon_repeat_once_24
                }
                val modeTint = if (isModeActive) SpotifyGreen else TextSubtle

                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clickable(
                            onClick = {
                                val newMode = viewModel.cyclePlaybackMode()
                                val feedback = when (newMode) {
                                    PlaybackMode.NORMAL -> "Playback sequential"
                                    PlaybackMode.SHUFFLE -> "Shuffle on"
                                    PlaybackMode.REPEAT_ALL -> "Repeat all on"
                                    PlaybackMode.REPEAT_ONE -> "Repeat track on"
                                }
                                Toast.makeText(context, feedback, Toast.LENGTH_SHORT).show()
                            },
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            painter = painterResource(id = modeIcon),
                            contentDescription = "Playback mode",
                            tint = modeTint,
                            modifier = Modifier.size(24.dp)
                        )
                        if (isModeActive) {
                            Spacer(modifier = Modifier.height(3.dp))
                            Box(
                                modifier = Modifier
                                    .size(3.5.dp)
                                    .clip(CircleShape)
                                    .background(SpotifyGreen)
                            )
                        }
                    }
                }

                // Item 2: Skip Previous
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clickable(
                            onClick = { viewModel.playPrevious(forcePrev = true) },
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.encore_icon_skip_back_24),
                        contentDescription = "Previous",
                        tint = Color.White,
                        modifier = Modifier.size(32.dp)
                    )
                }

                // Item 3: Play / Pause Center Circle (Solid white circle with black icon)
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                        .clickable { viewModel.togglePlay() },
                    contentAlignment = Alignment.Center
                ) {
                    val isCurrentlyLoading = isTrackLoading && (isPlaying || PlaybackManager.isPlayRequested)
                    if (isCurrentlyLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(52.dp),
                            color = Color.Black,
                            trackColor = Color.Black.copy(alpha = 0.12f),
                            strokeWidth = 2.5.dp
                        )
                        Icon(
                            painter = painterResource(id = R.drawable.encore_icon_pause_24),
                            contentDescription = "Pause",
                            tint = Color.Black,
                            modifier = Modifier.size(24.dp)
                        )
                    } else {
                        Icon(
                            painter = painterResource(
                                id = if (isPlaying) R.drawable.encore_icon_pause_24 else R.drawable.encore_icon_play_24
                            ),
                            contentDescription = "Play/Pause",
                            tint = Color.Black,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }

                // Item 4: Skip Next
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clickable(
                            onClick = { viewModel.playNext(forceNext = true) },
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.encore_icon_skip_forward_24),
                        contentDescription = "Next",
                        tint = Color.White,
                        modifier = Modifier.size(32.dp)
                    )
                }

                // Item 5: Sleep Timer (Stopwatch icon at Rightmost)
                val isTimerActive = sleepTimerMinutes != null || isSleepTimerEndOfTrack
                val timerTint = if (isTimerActive) SpotifyGreen else TextSubtle

                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clickable(
                            onClick = { showSleepTimerDialog = true },
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_timer),
                            contentDescription = "Sleep timer",
                            tint = timerTint,
                            modifier = Modifier.size(22.dp)
                        )
                        if (isTimerActive) {
                            Spacer(modifier = Modifier.height(3.dp))
                            Box(
                                modifier = Modifier
                                    .size(3.5.dp)
                                    .clip(CircleShape)
                                    .background(SpotifyGreen)
                            )
                        }
                    }
                }
            }

            // ─── 6. EMBEDDED LYRICS SECTION (Circled Region in Screenshot 1) ──────────
            if (lyricsEnabled) {
                Spacer(modifier = Modifier.height(4.dp))
                EmbeddedLyricsCard(
                    lyricsState = lyricsState,
                    currentProgressMs = liveProgressMs,
                    onSeekTo = { seekMs ->
                        viewModel.seekToMs(seekMs)
                    },
                    isScrubbing = sliderPosition != null,
                    scrubPositionMs = scrubPositionMs,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }

    // ─── 7. BOTTOM SHEETS & MODALS ───────────────────────────────────────────────────

    // Three-Dot Options Menu
    if (showMenuDialog) {
        PlayerOptionsMenuBottomSheet(
            song = track,
            viewModel = viewModel,
            showLyricsToggle = true,
            onAddToPlaylist = {
                showMenuDialog = false
                showPlaylistSelectDialog = true
            },
            onOpenSleepTimer = {
                showMenuDialog = false
                showSleepTimerDialog = true
            },
            onDismiss = { showMenuDialog = false }
        )
    }

    // Save To Playlist Bottom Sheet
    if (showPlaylistSelectDialog) {
        SaveToPlaylistBottomSheet(
            song = track,
            viewModel = viewModel,
            onDismiss = { showPlaylistSelectDialog = false }
        )
    }

    // Sleep Timer Bottom Sheet
    if (showSleepTimerDialog) {
        SleepTimerBottomSheet(
            viewModel = viewModel,
            onDismiss = { showSleepTimerDialog = false }
        )
    }
}
