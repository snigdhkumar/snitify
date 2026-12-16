package com.snitrix.snitify.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import com.metrolist.innertube.models.EpisodeItem
import com.metrolist.innertube.models.PodcastItem
import com.snitrix.snitify.R
import com.snitrix.snitify.data.repository.toSnitifySong
import com.snitrix.snitify.ui.component.SpotifyAsyncImage
import com.snitrix.snitify.ui.component.playlist.PlayPauseLoadingIcon
import com.snitrix.snitify.ui.theme.CircularSp
import com.snitrix.snitify.ui.theme.LocalAppThemeColors
import com.snitrix.snitify.ui.viewmodel.MusicViewModel
import com.snitrix.snitify.utils.toHighResThumbnail

@Composable
fun PodcastScreen(
    podcastId: String?,
    viewModel: MusicViewModel,
    onSelectPodcast: (String) -> Unit,
    onBackClick: () -> Unit,
    bottomPadding: Dp = 140.dp,
    modifier: Modifier = Modifier
) {
    BackHandler { onBackClick() }

    val appColors = LocalAppThemeColors.current
    val context = LocalContext.current
    val discoverSections by viewModel.podcastDiscoverSections.collectAsState()
    val isLoadingDiscover by viewModel.isLoadingPodcastDiscover.collectAsState()
    val podcastPage by viewModel.podcastPage.collectAsState()
    val isLoadingPodcast by viewModel.isLoadingPodcast.collectAsState()
    val followedPodcasts by viewModel.followedPodcasts.collectAsState()
    val currentTrack by viewModel.currentTrack.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()
    val isTrackLoading by viewModel.isTrackLoading.collectAsState()
    val progressMs by viewModel.progressMs.collectAsState()
    val durationMs by viewModel.durationMs.collectAsState()
    val playbackSpeed by viewModel.playbackSpeed.collectAsState()

    LaunchedEffect(podcastId) {
        if (podcastId == null) {
            viewModel.loadPodcastDiscover()
        } else {
            viewModel.loadPodcastPage(podcastId)
        }
    }

    val studioTopGlow = if (appColors.isLight) {
        appColors.gradientTop
    } else {
        Color(0xFF5C4B39)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(appColors.background)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(280.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(studioTopGlow.copy(alpha = 0.65f), appColors.background)
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            // Top Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(
                            if (appColors.isLight) appColors.surfaceLowest.copy(alpha = 0.9f)
                            else Color.Black.copy(alpha = 0.35f)
                        )
                        .clickable { onBackClick() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.encore_icon_arrow_left_24),
                        contentDescription = "Back",
                        tint = appColors.onBackground,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Spacer(modifier = Modifier.weight(1f))

                Text(
                    text = if (podcastId == null) "PODCASTS" else "PODCAST SHOW",
                    color = appColors.onSurfaceVariant,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp,
                    fontFamily = CircularSp
                )

                Spacer(modifier = Modifier.weight(1f))

                if (podcastId != null && podcastPage != null) {
                    val pod = podcastPage!!.podcast
                    val isFollowed = followedPodcasts.any { it.id == pod.id }
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(
                                if (isFollowed) appColors.primaryAccent.copy(alpha = 0.18f)
                                else if (appColors.isLight) appColors.surfaceLowest else Color(0xFF1E1E21)
                            )
                            .border(
                                1.dp,
                                if (isFollowed) appColors.primaryAccent else appColors.divider,
                                CircleShape
                            )
                            .clickable {
                                viewModel.toggleFollowPodcast(
                                    podcastId = pod.id,
                                    title = pod.title,
                                    author = pod.author?.name.orEmpty(),
                                    thumbnail = pod.thumbnail.orEmpty()
                                )
                            }
                            .padding(horizontal = 14.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = if (isFollowed) "Following" else "Follow",
                            color = if (isFollowed) appColors.primaryAccent else appColors.onBackground,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = CircularSp
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.size(40.dp))
                }
            }

            if (podcastId == null) {
                // Podcast Discovery View
                when {
                    isLoadingDiscover && discoverSections.isEmpty() -> {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = appColors.primaryAccent)
                        }
                    }
                    else -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(bottom = bottomPadding),
                            verticalArrangement = Arrangement.spacedBy(18.dp)
                        ) {
                            if (followedPodcasts.isNotEmpty()) {
                                item {
                                    Column {
                                        Text(
                                            text = "Following",
                                            color = appColors.onBackground,
                                            fontSize = 18.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFamily = CircularSp,
                                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                                        )
                                        LazyRow(
                                            contentPadding = PaddingValues(horizontal = 20.dp),
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            items(followedPodcasts, key = { it.id }) { pod ->
                                                Column(
                                                    modifier = Modifier
                                                        .width(128.dp)
                                                        .clickable { onSelectPodcast(pod.id) }
                                                ) {
                                                    SpotifyAsyncImage(
                                                        model = pod.thumbnail,
                                                        contentDescription = pod.title,
                                                        contentScale = ContentScale.Crop,
                                                        modifier = Modifier
                                                            .size(128.dp)
                                                            .clip(RoundedCornerShape(16.dp))
                                                    )
                                                    Spacer(modifier = Modifier.height(6.dp))
                                                    Text(
                                                        text = pod.title,
                                                        color = appColors.onBackground,
                                                        fontSize = 13.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        fontFamily = CircularSp,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    if (pod.author.isNotBlank()) {
                                                        Text(
                                                            text = pod.author,
                                                            color = appColors.onSurfaceVariant,
                                                            fontSize = 11.sp,
                                                            fontFamily = CircularSp,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            discoverSections.forEach { section ->
                                val podcasts = section.items.filterIsInstance<PodcastItem>()
                                val episodes = section.items.filterIsInstance<EpisodeItem>()
                                if (podcasts.isNotEmpty()) {
                                    item(key = "pod_sec_${section.title}") {
                                        Column {
                                            Text(
                                                text = section.title,
                                                color = appColors.onBackground,
                                                fontSize = 18.sp,
                                                fontWeight = FontWeight.Bold,
                                                fontFamily = CircularSp,
                                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                                            )
                                            LazyRow(
                                                contentPadding = PaddingValues(horizontal = 20.dp),
                                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                                            ) {
                                                items(podcasts, key = { it.id }) { pod ->
                                                    Column(
                                                        modifier = Modifier
                                                            .width(136.dp)
                                                            .clickable { onSelectPodcast(pod.id) }
                                                    ) {
                                                        SpotifyAsyncImage(
                                                            model = pod.thumbnail,
                                                            contentDescription = pod.title,
                                                            contentScale = ContentScale.Crop,
                                                            modifier = Modifier
                                                                .size(136.dp)
                                                                .clip(RoundedCornerShape(16.dp))
                                                        )
                                                        Spacer(modifier = Modifier.height(6.dp))
                                                        Text(
                                                            text = pod.title,
                                                            color = appColors.onBackground,
                                                            fontSize = 13.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            fontFamily = CircularSp,
                                                            maxLines = 2,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                } else if (episodes.isNotEmpty()) {
                                    item(key = "ep_sec_${section.title}") {
                                        Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                                            Text(
                                                text = section.title,
                                                color = appColors.onBackground,
                                                fontSize = 18.sp,
                                                fontWeight = FontWeight.Bold,
                                                fontFamily = CircularSp,
                                                modifier = Modifier.padding(vertical = 8.dp)
                                            )
                                            episodes.forEach { ep ->
                                                val epSong = ep.toSnitifySong()
                                                EpisodeRow(
                                                    episode = ep,
                                                    isPlayingThis = currentTrack?.id == ep.id && isPlaying,
                                                    isLoadingThis = currentTrack?.id == ep.id && isTrackLoading,
                                                    isSelected = currentTrack?.id == ep.id,
                                                    appColors = appColors,
                                                    onPlay = {
                                                        viewModel.playSong(
                                                            epSong,
                                                            sourceHeader = "PLAYING PODCAST",
                                                            sourceTitle = ep.podcast?.name ?: section.title
                                                        )
                                                    },
                                                    onDownload = {
                                                        viewModel.downloadTrack(epSong)
                                                        Toast.makeText(context, "Downloading episode", Toast.LENGTH_SHORT).show()
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                // Specific Podcast Show Detail View
                val matchedPodcastPage = if (podcastPage?.podcast?.id == podcastId) podcastPage else null
                when {
                    isLoadingPodcast || matchedPodcastPage == null && podcastPage?.podcast?.id != podcastId -> {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = appColors.primaryAccent)
                        }
                    }
                    matchedPodcastPage == null -> {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(
                                text = "Couldn't load podcast episodes",
                                color = appColors.onSurfaceVariant,
                                fontFamily = CircularSp
                            )
                        }
                    }
                    else -> {
                        val page = matchedPodcastPage
                        val pod = page.podcast
                        val episodes = page.episodes
                        val episodeSongs = episodes.map { it.toSnitifySong() }
                        val activeEpisode = episodes.firstOrNull { it.id == currentTrack?.id } ?: episodes.firstOrNull()
                        val isPlayingThisEp = activeEpisode != null && currentTrack?.id == activeEpisode.id && isPlaying
                        val isLoadingThisEp = activeEpisode != null && currentTrack?.id == activeEpisode.id && isTrackLoading

                        val showListState = rememberLazyListState()
                        val density = LocalDensity.current
                        val collapseThresholdPx = with(density) { 180.dp.toPx() }
                        val collapseFraction by remember {
                            derivedStateOf {
                                if (showListState.firstVisibleItemIndex > 0) 1f
                                else (showListState.firstVisibleItemScrollOffset.toFloat() / collapseThresholdPx).coerceIn(0f, 1f)
                            }
                        }

                        LazyColumn(
                            state = showListState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            // Hero + Transport Card with Scroll-to-Fade
                            item {
                                val heroAlpha = lerp(1f, 0.25f, collapseFraction)
                                val heroScale = lerp(1f, 0.84f, collapseFraction)
                                val heroTranslateY = lerp(0f, -32f, collapseFraction)
                                Column {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        SpotifyAsyncImage(
                                            model = (activeEpisode?.thumbnail ?: pod.thumbnail)?.toHighResThumbnail(540),
                                            contentDescription = pod.title,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(104.dp)
                                                .graphicsLayer {
                                                    alpha = heroAlpha
                                                    scaleX = heroScale
                                                    scaleY = heroScale
                                                    translationY = heroTranslateY
                                                }
                                                .clip(RoundedCornerShape(20.dp))
                                        )
                                        Spacer(modifier = Modifier.width(14.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            if (!activeEpisode?.publishDateText.isNullOrBlank()) {
                                                Text(
                                                    text = activeEpisode!!.publishDateText!!,
                                                    color = appColors.primaryAccent,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    fontFamily = CircularSp
                                                )
                                                Spacer(modifier = Modifier.height(3.dp))
                                            }
                                            Text(
                                                text = activeEpisode?.title ?: pod.title,
                                                color = appColors.onBackground,
                                                fontSize = 19.sp,
                                                fontWeight = FontWeight.Bold,
                                                fontFamily = CircularSp,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = pod.title,
                                                color = appColors.onSurfaceVariant,
                                                fontSize = 13.sp,
                                                fontFamily = CircularSp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(14.dp))

                                    // Transport Card (Speed, -15s, Play, +30s, Download)
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(22.dp))
                                            .background(if (appColors.isLight) appColors.surfaceLowest else Color(0xFF1A1A1D))
                                            .border(1.dp, appColors.divider, RoundedCornerShape(22.dp))
                                            .padding(16.dp)
                                    ) {
                                        val isCurrentLoaded = activeEpisode != null && currentTrack?.id == activeEpisode.id
                                        val totalMs = if (isCurrentLoaded && durationMs > 0L) durationMs
                                        else ((activeEpisode?.duration ?: 0) * 1000L)
                                        val currMs = if (isCurrentLoaded) progressMs else 0L
                                        val fraction = if (totalMs > 0L) (currMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f) else 0f

                                        LinearProgressIndicator(
                                            progress = { fraction },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(6.dp)
                                                .clip(RoundedCornerShape(3.dp)),
                                            color = appColors.primaryAccent,
                                            trackColor = if (appColors.isLight) appColors.surfaceHighest else Color(0xFF2E2E32)
                                        )
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = formatPodDuration(currMs),
                                                color = appColors.onSurfaceVariant,
                                                fontSize = 11.sp,
                                                fontFamily = CircularSp
                                            )
                                            Text(
                                                text = if (totalMs > 0L) formatPodDuration(totalMs) else "--:--",
                                                color = appColors.onSurfaceVariant,
                                                fontSize = 11.sp,
                                                fontFamily = CircularSp
                                            )
                                        }

                                        Spacer(modifier = Modifier.height(12.dp))

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            // Speed Cycle
                                            Box(
                                                modifier = Modifier
                                                    .clip(CircleShape)
                                                    .background(if (appColors.isLight) appColors.surface else Color(0xFF28282C))
                                                    .clickable { viewModel.cyclePlaybackSpeed() }
                                                    .padding(horizontal = 12.dp, vertical = 7.dp)
                                            ) {
                                                val speedLabel = if (playbackSpeed % 1f == 0f) "${playbackSpeed.toInt()}x" else "${playbackSpeed}x"
                                                Text(
                                                    text = speedLabel,
                                                    color = appColors.onBackground,
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    fontFamily = CircularSp
                                                )
                                            }

                                            // -15s
                                            Box(
                                                modifier = Modifier
                                                    .clip(CircleShape)
                                                    .clickable { viewModel.skipRelative(-15_000L) }
                                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = "-15s",
                                                    color = appColors.onBackground,
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    fontFamily = CircularSp
                                                )
                                            }

                                            // Play/Pause Pill
                                            Row(
                                                modifier = Modifier
                                                    .clip(CircleShape)
                                                    .background(appColors.primaryAccent)
                                                    .clickable(enabled = activeEpisode != null) {
                                                        val ep = activeEpisode ?: return@clickable
                                                        if (currentTrack?.id == ep.id) {
                                                            viewModel.togglePlay()
                                                        } else {
                                                            viewModel.playSongFromList(
                                                                ep.toSnitifySong(),
                                                                episodeSongs,
                                                                sourceHeader = "PLAYING PODCAST",
                                                                sourceTitle = pod.title
                                                            )
                                                        }
                                                    }
                                                    .padding(horizontal = 22.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                PlayPauseLoadingIcon(
                                                    isPlaying = isPlayingThisEp,
                                                    isLoading = isLoadingThisEp,
                                                    tint = if (appColors.isLight) Color.White else Color(0xFF0B0B0B),
                                                    iconSize = 18.dp,
                                                    spinnerSize = 22.dp,
                                                    strokeWidth = 2.dp
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = when {
                                                        isLoadingThisEp -> "Loading"
                                                        isPlayingThisEp -> "Pause"
                                                        else -> "Play"
                                                    },
                                                    color = if (appColors.isLight) Color.White else Color(0xFF0B0B0B),
                                                    fontSize = 14.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    fontFamily = CircularSp
                                                )
                                            }

                                            // +30s
                                            Box(
                                                modifier = Modifier
                                                    .clip(CircleShape)
                                                    .clickable { viewModel.skipRelative(30_000L) }
                                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = "+30s",
                                                    color = appColors.onBackground,
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    fontFamily = CircularSp
                                                )
                                            }

                                            // Download
                                            Box(
                                                modifier = Modifier
                                                    .size(40.dp)
                                                    .clip(CircleShape)
                                                    .background(if (appColors.isLight) appColors.surface else Color(0xFF28282C))
                                                    .clickable(enabled = activeEpisode != null) {
                                                        activeEpisode?.let {
                                                            viewModel.downloadTrack(it.toSnitifySong())
                                                            Toast.makeText(context, "Downloading episode", Toast.LENGTH_SHORT).show()
                                                        }
                                                    },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    painter = painterResource(id = R.drawable.encore_icon_download_24),
                                                    contentDescription = "Download",
                                                    tint = appColors.onBackground,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // Episodes Header
                            item {
                                Text(
                                    text = "Episodes (${episodes.size})",
                                    color = appColors.onBackground,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = CircularSp
                                )
                            }

                            items(episodes, key = { it.id }) { ep ->
                                val epSong = ep.toSnitifySong()
                                EpisodeRow(
                                    episode = ep,
                                    isPlayingThis = currentTrack?.id == ep.id && isPlaying,
                                    isLoadingThis = currentTrack?.id == ep.id && isTrackLoading,
                                    isSelected = currentTrack?.id == ep.id,
                                    appColors = appColors,
                                    onPlay = {
                                        if (currentTrack?.id == ep.id) {
                                            viewModel.togglePlay()
                                        } else {
                                            viewModel.playSongFromList(
                                                epSong,
                                                episodeSongs,
                                                sourceHeader = "PLAYING PODCAST",
                                                sourceTitle = pod.title
                                            )
                                        }
                                    },
                                    onDownload = {
                                        viewModel.downloadTrack(epSong)
                                        Toast.makeText(context, "Downloading episode", Toast.LENGTH_SHORT).show()
                                    }
                                )
                            }

                            item { Spacer(modifier = Modifier.height(bottomPadding)) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EpisodeRow(
    episode: EpisodeItem,
    isPlayingThis: Boolean,
    isLoadingThis: Boolean,
    isSelected: Boolean,
    appColors: com.snitrix.snitify.ui.theme.AppThemeColors,
    onPlay: () -> Unit,
    onDownload: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(if (appColors.isLight) appColors.surfaceLowest else Color(0xFF171719))
            .border(
                1.dp,
                if (isSelected) appColors.primaryAccent.copy(alpha = 0.5f) else appColors.divider,
                RoundedCornerShape(16.dp)
            )
            .clickable { onPlay() }
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SpotifyAsyncImage(
            model = episode.thumbnail,
            contentDescription = episode.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(54.dp)
                .clip(RoundedCornerShape(12.dp))
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = episode.title,
                color = if (isSelected) appColors.primaryAccent else appColors.onBackground,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = CircularSp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            val meta = listOfNotNull(
                episode.publishDateText?.takeIf { it.isNotBlank() },
                episode.duration?.let { "${it / 60} min" }
            ).joinToString(" · ")
            if (meta.isNotBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = meta,
                    color = appColors.onSurfaceVariant,
                    fontSize = 12.sp,
                    fontFamily = CircularSp
                )
            }
        }
        Icon(
            painter = painterResource(id = R.drawable.encore_icon_download_24),
            contentDescription = "Download",
            tint = appColors.onSurfaceVariant,
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .clickable { onDownload() }
                .padding(7.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(if (isSelected) appColors.primaryAccent else if (appColors.isLight) appColors.surface else Color(0xFF28282C)),
            contentAlignment = Alignment.Center
        ) {
            PlayPauseLoadingIcon(
                isPlaying = isPlayingThis,
                isLoading = isLoadingThis,
                tint = if (isSelected) (if (appColors.isLight) Color.White else Color(0xFF0B0B0B)) else appColors.onBackground,
                iconSize = 16.dp,
                spinnerSize = 26.dp,
                strokeWidth = 2.dp
            )
        }
    }
}

private fun formatPodDuration(ms: Long): String {
    val totalSecs = (ms / 1000L).coerceAtLeast(0L)
    val mins = totalSecs / 60L
    val secs = totalSecs % 60L
    return "$mins:${secs.toString().padStart(2, '0')}"
}
