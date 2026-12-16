package com.snitrix.snitify.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import com.metrolist.innertube.models.AlbumItem
import com.metrolist.innertube.models.ArtistItem
import com.metrolist.innertube.models.SongItem
import com.snitrix.snitify.R
import com.snitrix.snitify.data.model.Song
import com.snitrix.snitify.data.repository.toSnitifySong
import com.snitrix.snitify.ui.component.SpotifyAsyncImage
import com.snitrix.snitify.ui.component.playlist.PlayPauseLoadingIcon
import com.snitrix.snitify.ui.component.player.PlayerOptionsMenuBottomSheet
import com.snitrix.snitify.ui.theme.CircularSp
import com.snitrix.snitify.ui.theme.LocalAppThemeColors
import com.snitrix.snitify.ui.viewmodel.MusicViewModel
import com.snitrix.snitify.utils.toHighResThumbnail

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ArtistDetailScreen(
    browseIdOrName: String,
    viewModel: MusicViewModel,
    isFollowed: Boolean,
    followedArtists: List<String> = emptyList(),
    onToggleFollow: (String) -> Unit,
    onNavigateToAlbum: (String) -> Unit,
    onNavigateToArtist: (String) -> Unit,
    onBackClick: () -> Unit,
    bottomPadding: Dp = 140.dp,
    modifier: Modifier = Modifier
) {
    BackHandler { onBackClick() }

    val appColors = LocalAppThemeColors.current
    val context = LocalContext.current
    val artistPageRaw by viewModel.artistPage.collectAsState()
    val loadedArtistKey by viewModel.loadedArtistKey.collectAsState()
    val isLoading by viewModel.isLoadingArtist.collectAsState()
    val currentTrack by viewModel.currentTrack.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()
    val isTrackLoading by viewModel.isTrackLoading.collectAsState()
    val likedTrackIds by viewModel.likedTrackIds.collectAsState()
    val downloadedTracks by viewModel.downloadedTracks.collectAsState()
    val playlists by viewModel.playlists.collectAsState()
    var selectedSongForOptions by remember { mutableStateOf<Song?>(null) }

    val artistPage = if (loadedArtistKey == browseIdOrName) artistPageRaw else null

    val lazyListState = remember(browseIdOrName) { LazyListState() }
    val density = LocalDensity.current
    val collapseThresholdPx = with(density) { 260.dp.toPx() }
    val collapseFraction by remember(lazyListState) {
        derivedStateOf {
            if (lazyListState.firstVisibleItemIndex > 0) 1f
            else (lazyListState.firstVisibleItemScrollOffset.toFloat() / collapseThresholdPx).coerceIn(0f, 1f)
        }
    }

    LaunchedEffect(browseIdOrName) {
        viewModel.loadArtistPage(browseIdOrName)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(appColors.background)
    ) {
        when {
            isLoading || loadedArtistKey != browseIdOrName -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = appColors.primaryAccent)
                }
            }
            artistPage == null -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = "Couldn't load artist details",
                        color = appColors.onBackground,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = CircularSp
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(appColors.primaryAccent)
                            .clickable { viewModel.loadArtistPage(browseIdOrName) }
                            .padding(horizontal = 20.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = "Retry",
                            color = if (appColors.isLight) Color.White else Color(0xFF0B0B0B),
                            fontWeight = FontWeight.Bold,
                            fontFamily = CircularSp
                        )
                    }
                }
            }
            else -> {
                val page = artistPage!!
                val artistName = page.artist.title
                val listenerOrSubs = page.monthlyListenerCount ?: page.subscriberCountText
                val topSongs = page.sections
                    .flatMap { it.items }
                    .filterIsInstance<SongItem>()
                    .distinctBy { it.id }
                    .take(10)
                    .map { it.toSnitifySong() }
                val isArtistFollowed = isFollowed || followedArtists.any {
                    it.equals(artistName, ignoreCase = true) || it.equals(browseIdOrName, ignoreCase = true)
                }
                val isCurrentArtistTrack = topSongs.any { it.id == currentTrack?.id }
                val isArtistPlaying = isCurrentArtistTrack && isPlaying

                val albumSections = page.sections.filter { section ->
                    section.items.any { it is AlbumItem }
                }
                val relatedArtists = page.sections
                    .flatMap { it.items }
                    .filterIsInstance<ArtistItem>()
                    .distinctBy { it.id }

                LazyColumn(
                    state = lazyListState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = bottomPadding)
                ) {
                    // Full-bleed Hero Portrait with Scroll-to-Fade
                    item {
                        val heroAlpha = lerp(1f, 0.2f, collapseFraction)
                        val heroScale = lerp(1f, 0.92f, collapseFraction)
                        val heroTranslateY = lerp(0f, -80f, collapseFraction)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(300.dp)
                        ) {
                            SpotifyAsyncImage(
                                model = page.artist.thumbnail?.toHighResThumbnail(1080),
                                contentDescription = artistName,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        alpha = heroAlpha
                                        scaleX = heroScale
                                        scaleY = heroScale
                                        translationY = heroTranslateY
                                    }
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            colors = listOf(
                                                if (appColors.isLight) appColors.background.copy(alpha = 0.72f) else Color.Black.copy(alpha = 0.32f),
                                                Color.Transparent,
                                                appColors.background.copy(alpha = 0.85f),
                                                appColors.background
                                            )
                                        )
                                    )
                            )
                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(horizontal = 20.dp, vertical = 12.dp)
                            ) {
                                Text(
                                    text = artistName,
                                    color = appColors.onBackground,
                                    fontSize = 32.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = CircularSp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (!listenerOrSubs.isNullOrBlank()) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = listenerOrSubs,
                                        color = appColors.onSurfaceVariant,
                                        fontSize = 13.sp,
                                        fontFamily = CircularSp
                                    )
                                }
                            }
                        }
                    }

                    // Action Bar: Follow, Shuffle, Play (No Radio)
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(
                                        if (isArtistFollowed) appColors.primaryAccent.copy(alpha = 0.16f)
                                        else if (appColors.isLight) appColors.surface else Color(0xFF1E1E21)
                                    )
                                    .border(
                                        1.dp,
                                        if (isArtistFollowed) appColors.primaryAccent else appColors.divider,
                                        CircleShape
                                    )
                                    .clickable { onToggleFollow(artistName) }
                                    .padding(horizontal = 16.dp, vertical = 9.dp)
                            ) {
                                Text(
                                    text = if (isArtistFollowed) "Following" else "Follow",
                                    color = if (isArtistFollowed) appColors.primaryAccent else appColors.onBackground,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFamily = CircularSp
                                )
                            }

                            Spacer(modifier = Modifier.weight(1f))

                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(if (appColors.isLight) appColors.surface else Color(0xFF1E1E21))
                                    .clickable(enabled = topSongs.isNotEmpty()) {
                                        val shuffled = topSongs.shuffled()
                                        viewModel.playSongFromList(
                                            shuffled.first(),
                                            shuffled,
                                            sourceHeader = "PLAYING ARTIST",
                                            sourceTitle = artistName
                                        )
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = painterResource(id = R.drawable.encore_icon_shuffle_24),
                                    contentDescription = "Shuffle",
                                    tint = appColors.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .size(50.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (appColors.isLight) appColors.primaryAccent else Color.White
                                    )
                                    .clickable(enabled = topSongs.isNotEmpty()) {
                                        if (isCurrentArtistTrack) {
                                            viewModel.togglePlay()
                                        } else {
                                            viewModel.playSongFromList(
                                                topSongs.first(),
                                                topSongs,
                                                sourceHeader = "PLAYING ARTIST",
                                                sourceTitle = artistName
                                            )
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                PlayPauseLoadingIcon(
                                    isPlaying = isArtistPlaying,
                                    isLoading = isCurrentArtistTrack && isTrackLoading,
                                    tint = if (appColors.isLight) Color.White else Color(0xFF0B0B0B),
                                    iconSize = 22.dp,
                                    spinnerSize = 40.dp
                                )
                            }
                        }
                    }

                    // Popular Tracks
                    if (topSongs.isNotEmpty()) {
                        item {
                            Text(
                                text = "Popular",
                                color = appColors.onBackground,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = CircularSp,
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                            )
                        }

                        itemsIndexed(topSongs, key = { index, song -> "artist_pop_${index}_${song.id}" }) { index, song ->
                            val isActive = currentTrack?.id == song.id
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .combinedClickable(
                                        onClick = {
                                            viewModel.playSongFromList(
                                                song,
                                                topSongs,
                                                sourceHeader = "PLAYING ARTIST",
                                                sourceTitle = artistName
                                            )
                                        },
                                        onLongClick = { selectedSongForOptions = song }
                                    )
                                    .padding(horizontal = 20.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${index + 1}",
                                    color = if (isActive) appColors.primaryAccent else appColors.onSurfaceVariant,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.width(26.dp)
                                )
                                SpotifyAsyncImage(
                                    model = song.coverUrl.toHighResThumbnail(540),
                                    contentDescription = song.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = song.title,
                                        color = if (isActive) appColors.primaryAccent else appColors.onBackground,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Medium,
                                        fontFamily = CircularSp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = song.album.ifBlank { artistName },
                                        color = appColors.onSurfaceVariant,
                                        fontSize = 12.sp,
                                        fontFamily = CircularSp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (song.duration > 0) {
                                    val mins = song.duration / 60
                                    val secs = song.duration % 60
                                    Text(
                                        text = "$mins:${secs.toString().padStart(2, '0')}",
                                        color = appColors.onSurfaceVariant,
                                        fontSize = 12.sp,
                                        fontFamily = CircularSp
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                }
                                Icon(
                                    painter = painterResource(id = R.drawable.encore_icon_more_android_24),
                                    contentDescription = "Song options",
                                    tint = appColors.onSurfaceVariant,
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .clickable { selectedSongForOptions = song }
                                        .padding(7.dp)
                                )
                            }
                        }
                    }

                    // Albums & Singles Carousels
                    albumSections.forEach { section ->
                        val albums = section.items.filterIsInstance<AlbumItem>()
                        if (albums.isNotEmpty()) {
                            item(key = "section_${section.title}") {
                                Column(modifier = Modifier.padding(top = 18.dp)) {
                                    Text(
                                        text = section.title,
                                        color = appColors.onBackground,
                                        fontSize = 17.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = CircularSp,
                                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                                    )
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = 20.dp),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        items(albums, key = { it.id }) { album ->
                                            Column(
                                                modifier = Modifier
                                                    .width(132.dp)
                                                    .clickable { onNavigateToAlbum(album.id) }
                                            ) {
                                                SpotifyAsyncImage(
                                                    model = album.thumbnail?.toHighResThumbnail(540),
                                                    contentDescription = album.title,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier
                                                        .size(132.dp)
                                                        .clip(RoundedCornerShape(14.dp))
                                                )
                                                Spacer(modifier = Modifier.height(6.dp))
                                                Text(
                                                    text = album.title,
                                                    color = appColors.onBackground,
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    fontFamily = CircularSp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                album.year?.let { year ->
                                                    Text(
                                                        text = year.toString(),
                                                        color = appColors.onSurfaceVariant,
                                                        fontSize = 11.sp,
                                                        fontFamily = CircularSp
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Fans also like
                    if (relatedArtists.isNotEmpty()) {
                        item {
                            Column(modifier = Modifier.padding(top = 20.dp)) {
                                Text(
                                    text = "Fans also like",
                                    color = appColors.onBackground,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = CircularSp,
                                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                                )
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 20.dp),
                                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    items(relatedArtists, key = { it.id }) { rel ->
                                        Column(
                                            modifier = Modifier
                                                .width(88.dp)
                                                .clickable { onNavigateToArtist(rel.id) },
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            SpotifyAsyncImage(
                                                model = rel.thumbnail?.toHighResThumbnail(540),
                                                contentDescription = rel.title,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .size(84.dp)
                                                    .clip(CircleShape)
                                            )
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(
                                                text = rel.title,
                                                color = appColors.onBackground,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Medium,
                                                fontFamily = CircularSp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // About Artist
                    val desc = page.description
                    if (!desc.isNullOrBlank()) {
                        item {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 20.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(if (appColors.isLight) appColors.surface else Color(0xFF1A1A1D))
                                    .border(1.dp, appColors.divider, RoundedCornerShape(16.dp))
                                    .padding(16.dp)
                            ) {
                                Text(
                                    text = "About",
                                    color = appColors.onBackground,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = CircularSp
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = desc,
                                    color = appColors.onSurfaceVariant,
                                    fontSize = 13.sp,
                                    lineHeight = 19.sp,
                                    fontFamily = CircularSp,
                                    maxLines = 6,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // Sticky Collapsing Top Bar + Back Button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(appColors.background.copy(alpha = (collapseFraction * 1.15f).coerceIn(0f, 0.96f)))
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(
                        if (appColors.isLight) appColors.surfaceLowest.copy(alpha = 0.88f)
                        else Color.Black.copy(alpha = 0.55f)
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
            if (artistPage != null) {
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = artistPage!!.artist.title,
                    color = appColors.onBackground,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = CircularSp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.graphicsLayer {
                        alpha = ((collapseFraction - 0.55f) / 0.45f).coerceIn(0f, 1f)
                    }
                )
            }
        }

        if (selectedSongForOptions != null) {
            val targetSong = selectedSongForOptions!!
            PlayerOptionsMenuBottomSheet(
                song = targetSong,
                viewModel = viewModel,
                onAddToPlaylist = {
                    if (playlists.isNotEmpty()) {
                        viewModel.addSongToPlaylist(playlists.first().id, targetSong)
                        Toast.makeText(context, "Added to ${playlists.first().name}", Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(context, "Create a playlist in Library first", Toast.LENGTH_SHORT).show()
                    }
                    selectedSongForOptions = null
                },
                onDismiss = { selectedSongForOptions = null }
            )
        }
    }
}
