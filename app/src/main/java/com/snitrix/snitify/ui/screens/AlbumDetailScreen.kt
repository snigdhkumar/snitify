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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.ui.unit.lerp
import com.snitrix.snitify.ui.component.playlist.CollectionOptionsBottomSheet
import com.snitrix.snitify.ui.component.playlist.CollectionStickyTopBar
import com.snitrix.snitify.ui.component.playlist.CollectionTrackRow
import com.snitrix.snitify.ui.component.playlist.PlayPauseLoadingIcon
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import com.snitrix.snitify.R
import com.snitrix.snitify.data.model.Song
import com.snitrix.snitify.data.repository.toSnitifySong
import com.snitrix.snitify.ui.component.SpotifyAsyncImage
import com.snitrix.snitify.ui.component.player.PlayerOptionsMenuBottomSheet
import com.snitrix.snitify.ui.theme.CircularSp
import com.snitrix.snitify.ui.theme.LocalAppThemeColors
import com.snitrix.snitify.ui.viewmodel.MusicViewModel
import com.snitrix.snitify.utils.toHighResThumbnail

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AlbumDetailScreen(
    browseId: String,
    viewModel: MusicViewModel,
    onNavigateToArtist: (String) -> Unit,
    onNavigateToAlbum: (String) -> Unit,
    onBackClick: () -> Unit,
    bottomPadding: Dp = 140.dp,
    modifier: Modifier = Modifier
) {
    var isSearchActive by remember(browseId) { mutableStateOf(false) }
    var inPageQuery by remember(browseId) { mutableStateOf("") }
    var savedScrollIndex by remember(browseId) { mutableStateOf(0) }
    var savedScrollOffset by remember(browseId) { mutableStateOf(0) }
    val searchFocusRequester = remember { FocusRequester() }

    BackHandler {
        if (isSearchActive) {
            if (inPageQuery.isNotEmpty()) {
                inPageQuery = ""
            } else {
                isSearchActive = false
            }
        } else {
            onBackClick()
        }
    }

    val appColors = LocalAppThemeColors.current
    val context = LocalContext.current
    val albumPageRaw by viewModel.albumPage.collectAsState()
    val loadedAlbumKey by viewModel.loadedAlbumKey.collectAsState()
    val isLoading by viewModel.isLoadingAlbum.collectAsState()
    val currentTrack by viewModel.currentTrack.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()
    val isTrackLoading by viewModel.isTrackLoading.collectAsState()
    val downloadedTracks by viewModel.downloadedTracks.collectAsState()
    val downloadStatusMap by viewModel.downloadStatusFlow.collectAsState()
    val likedTrackIds by viewModel.likedTrackIds.collectAsState()
    val playlists by viewModel.playlists.collectAsState()
    var selectedSongForOptions by remember { mutableStateOf<Song?>(null) }
    var showDownloadConfirm by remember { mutableStateOf(false) }
    var showOptionsSheet by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var sortMode by remember { mutableStateOf(0) } // 0 = Original, 1 = A-Z, 2 = Z-A

    val albumPage = if (loadedAlbumKey == browseId) albumPageRaw else null

    val lazyListState = remember(browseId) { LazyListState() }
    LaunchedEffect(isSearchActive) {
        if (!isSearchActive && (savedScrollIndex > 0 || savedScrollOffset > 0)) {
            lazyListState.scrollToItem(savedScrollIndex, savedScrollOffset)
            savedScrollIndex = 0
            savedScrollOffset = 0
        }
    }
    val density = LocalDensity.current
    val collapseThresholdPx = with(density) { 440.dp.toPx() }
    val rawCollapseFraction by remember(lazyListState) {
        derivedStateOf {
            if (lazyListState.firstVisibleItemIndex > 0) 1f
            else (lazyListState.firstVisibleItemScrollOffset.toFloat() / collapseThresholdPx).coerceIn(0f, 1f)
        }
    }
    val collapseFraction = FastOutSlowInEasing.transform(rawCollapseFraction)
    val animatedArtworkSize = lerp(182.dp, 52.dp, collapseFraction)
    val animatedCornerRadius = lerp(18.dp, 8.dp, collapseFraction)
    val animatedOpacity = lerp(1.0f, 0.8f, collapseFraction)
    val animatedTranslateY = lerp(0f, -150f, collapseFraction)

    LaunchedEffect(browseId) {
        viewModel.loadAlbumPage(browseId)
    }

    LaunchedEffect(isSearchActive) {
        if (isSearchActive) {
            kotlinx.coroutines.delay(80)
            runCatching { searchFocusRequester.requestFocus() }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(appColors.background)
    ) {
        when {
            isLoading || loadedAlbumKey != browseId -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = appColors.primaryAccent)
                }
            }
            albumPage == null -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = "Couldn't load album",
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
                            .clickable { viewModel.loadAlbumPage(browseId) }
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
                val page = albumPage!!
                val album = page.album
                val allTracks = page.songs.map { it.toSnitifySong() }
                val tracks = remember(allTracks, inPageQuery, sortMode) {
                    val filtered = if (inPageQuery.isBlank()) allTracks
                    else allTracks.filter {
                        it.title.contains(inPageQuery, ignoreCase = true) ||
                            it.artist.contains(inPageQuery, ignoreCase = true)
                    }
                    when (sortMode) {
                        1 -> filtered.sortedBy { it.title.lowercase() }
                        2 -> filtered.sortedByDescending { it.title.lowercase() }
                        else -> filtered
                    }
                }
                val isCurrentAlbumTrack = allTracks.any { it.id == currentTrack?.id }
                val isAlbumPlaying = isCurrentAlbumTrack && isPlaying
                val downloadedIds = downloadedTracks.map { it.id }.toSet()
                val primaryArtist = album.artists?.firstOrNull()
                val artistDisplay = album.artists?.joinToString(", ") { it.name }.orEmpty().ifBlank { "Artist" }

                LazyColumn(
                    state = lazyListState,
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .padding(top = 56.dp, start = 16.dp, end = 16.dp),
                    contentPadding = PaddingValues(bottom = bottomPadding)
                ) {
                    if (!isSearchActive) {
                    // Ambient Header + Cover with Scroll-to-Fade
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .graphicsLayer {
                                        translationY = animatedTranslateY
                                        alpha = animatedOpacity
                                        shadowElevation = 24.dp.toPx()
                                        shape = RoundedCornerShape(animatedCornerRadius)
                                        clip = true
                                    }
                                    .size(animatedArtworkSize)
                                    .clip(RoundedCornerShape(animatedCornerRadius))
                                    .border(
                                        1.dp,
                                        if (appColors.isLight) appColors.divider else Color.White.copy(alpha = 0.16f),
                                        RoundedCornerShape(animatedCornerRadius)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                SpotifyAsyncImage(
                                    model = album.thumbnail?.toHighResThumbnail(1080),
                                    contentDescription = album.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = album.title,
                                color = appColors.onBackground,
                                fontSize = 25.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = (-0.5).sp,
                                fontFamily = CircularSp,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .graphicsLayer {
                                        translationY = animatedTranslateY * 0.5f
                                        alpha = lerp(1.0f, 0.0f, collapseFraction * 1.2f).coerceIn(0f, 1f)
                                    }
                                    .padding(horizontal = 8.dp)
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = artistDisplay,
                                color = appColors.primaryAccent,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = CircularSp,
                                modifier = Modifier.clickable(enabled = primaryArtist?.id != null || artistDisplay.isNotBlank()) {
                                    onNavigateToArtist(primaryArtist?.id ?: artistDisplay)
                                }
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                val metaText = buildString {
                                    append("Album")
                                    album.year?.let { append(" · $it") }
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(if (appColors.isLight) appColors.surface else Color(0xFF1E1E21))
                                        .padding(horizontal = 12.dp, vertical = 5.dp)
                                ) {
                                    Text(
                                        text = metaText,
                                        color = appColors.onSurfaceVariant,
                                        fontSize = 12.sp,
                                        fontFamily = CircularSp
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(if (appColors.isLight) appColors.surface else Color(0xFF1E1E21))
                                        .padding(horizontal = 12.dp, vertical = 5.dp)
                                ) {
                                    Text(
                                        text = "${tracks.size} songs",
                                        color = appColors.onSurfaceVariant,
                                        fontSize = 12.sp,
                                        fontFamily = CircularSp
                                    )
                                }
                            }
                        }
                    }

                    // Album Action Bar
                    item {
                        val actionGlassBg = if (appColors.isLight) appColors.surface else Color.White.copy(alpha = 0.10f)
                        val actionGlassBorder = if (appColors.isLight) appColors.divider else Color.White.copy(alpha = 0.09f)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(actionGlassBg)
                                    .border(1.dp, actionGlassBorder, CircleShape)
                                    .clickable(enabled = tracks.isNotEmpty()) {
                                        showDownloadConfirm = true
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = painterResource(id = R.drawable.encore_icon_download_24),
                                    contentDescription = "Download Album",
                                    tint = appColors.onBackground,
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(actionGlassBg)
                                    .border(1.dp, actionGlassBorder, CircleShape)
                                    .clickable {
                                        Toast.makeText(context, "Share link copied", Toast.LENGTH_SHORT).show()
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Share,
                                    contentDescription = "Share",
                                    tint = appColors.onBackground,
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(actionGlassBg)
                                    .border(1.dp, actionGlassBorder, CircleShape)
                                    .clickable { showOptionsSheet = true },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = painterResource(id = R.drawable.encore_icon_more_android_24),
                                    contentDescription = "Options",
                                    tint = appColors.onBackground,
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            Spacer(modifier = Modifier.weight(1f))

                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(actionGlassBg)
                                    .border(1.dp, actionGlassBorder, CircleShape)
                                    .clickable(enabled = tracks.isNotEmpty()) {
                                        val shuffled = tracks.shuffled()
                                        viewModel.playSongFromList(
                                            shuffled.first(),
                                            shuffled,
                                            sourceHeader = "PLAYING ALBUM",
                                            sourceTitle = album.title
                                        )
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = painterResource(id = R.drawable.encore_icon_shuffle_24),
                                    contentDescription = "Shuffle",
                                    tint = appColors.onBackground,
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(CircleShape)
                                    .background(appColors.primaryAccent)
                                    .clickable(enabled = tracks.isNotEmpty()) {
                                        if (isCurrentAlbumTrack) {
                                            viewModel.togglePlay()
                                        } else {
                                            viewModel.playSongFromList(
                                                tracks.first(),
                                                tracks,
                                                sourceHeader = "PLAYING ALBUM",
                                                sourceTitle = album.title
                                            )
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                PlayPauseLoadingIcon(
                                    isPlaying = isAlbumPlaying,
                                    isLoading = isCurrentAlbumTrack && isTrackLoading,
                                    tint = Color.White,
                                    iconSize = 22.dp,
                                    spinnerSize = 40.dp
                                )
                            }
                        }
                    }
                    }

                    // Tracklist
                    itemsIndexed(tracks, key = { idx, song -> "album_track_${idx}_${song.id}" }) { _, song ->
                        val isActive = currentTrack?.id == song.id
                        val isDownloaded = downloadedIds.contains(song.id)
                        val dlProgress = downloadStatusMap[song.id]
                        CollectionTrackRow(
                            song = song.copy(artist = song.artist.ifBlank { artistDisplay }),
                            isCurrentTrack = isActive,
                            isPlaying = isPlaying,
                            isDownloaded = isDownloaded,
                            dlProgress = dlProgress,
                            appColors = appColors,
                            onPlayClick = {
                                if (isActive) viewModel.togglePlay()
                                else viewModel.playSongFromList(
                                    song,
                                    tracks,
                                    sourceHeader = "PLAYING ALBUM",
                                    sourceTitle = album.title
                                )
                            },
                            onThumbnailClick = {
                                if (isActive) viewModel.togglePlay()
                                else viewModel.playSongFromList(
                                    song,
                                    tracks,
                                    sourceHeader = "PLAYING ALBUM",
                                    sourceTitle = album.title
                                )
                            },
                            onOptionsClick = { selectedSongForOptions = song }
                        )
                    }

                    // Other Versions
                    if (page.otherVersions.isNotEmpty()) {
                        item {
                            Column(modifier = Modifier.padding(top = 20.dp)) {
                                Text(
                                    text = "Other versions",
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
                                    items(page.otherVersions, key = { it.id }) { other ->
                                        Column(
                                            modifier = Modifier
                                                .width(124.dp)
                                                .clickable { onNavigateToAlbum(other.id) }
                                        ) {
                                            SpotifyAsyncImage(
                                                model = other.thumbnail?.toHighResThumbnail(540),
                                                contentDescription = other.title,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .size(124.dp)
                                                    .clip(RoundedCornerShape(12.dp))
                                            )
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(
                                                text = other.title,
                                                color = appColors.onBackground,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Medium,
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
            }
        }

        // Sticky Collapsing Top Bar with Library-style Search Pill
        CollectionStickyTopBar(
            title = albumPage?.album?.title.orEmpty(),
            searchPlaceholder = "Find in album",
            hasItems = albumPage?.songs?.isNotEmpty() == true,
            collapseFraction = collapseFraction,
            isSearchActive = isSearchActive,
            searchQuery = inPageQuery,
            onSearchQueryChange = { inPageQuery = it },
            onActivateSearch = {
                savedScrollIndex = lazyListState.firstVisibleItemIndex
                savedScrollOffset = lazyListState.firstVisibleItemScrollOffset
                isSearchActive = true
            },
            onCloseSearch = {
                inPageQuery = ""
                isSearchActive = false
            },
            onBack = onBackClick,
            searchFocusRequester = searchFocusRequester,
            appColors = appColors
        )

        if (showOptionsSheet && albumPage != null) {
            val allAlbumSongs = remember(albumPage) {
                albumPage.songs.map {
                    Song(
                        id = it.id,
                        title = it.title,
                        artist = it.artists.joinToString(", ") { a -> a.name }
                            .ifBlank { albumPage.album.artists?.joinToString(", ") { a -> a.name } ?: "Unknown Artist" },
                        album = albumPage.album.title,
                        duration = it.duration ?: 0,
                        coverUrl = (it.thumbnail ?: albumPage.album.thumbnail).toHighResThumbnail(540)
                    )
                }
            }
            val savedAlbumPlaylist = playlists.firstOrNull {
                it.name.trim().equals(albumPage.album.title.trim(), ignoreCase = true)
            }
            CollectionOptionsBottomSheet(
                title = albumPage.album.title,
                subtitle = "${allAlbumSongs.size} songs",
                coverUrl = albumPage.album.thumbnail?.toHighResThumbnail(540)
                    ?: allAlbumSongs.firstOrNull()?.coverUrl,
                isSavedInLibrary = savedAlbumPlaylist != null,
                sortMode = sortMode,
                appColors = appColors,
                onDismiss = { showOptionsSheet = false },
                onAddToLibrary = {
                    val saved = viewModel.saveRemotePlaylistToLibrary(
                        albumPage.album.title,
                        albumPage.album.thumbnail,
                        allAlbumSongs
                    )
                    Toast.makeText(
                        context,
                        if (saved) "Added '${albumPage.album.title}' to Library" else "Already in Library",
                        Toast.LENGTH_SHORT
                    ).show()
                },
                onAddToThisPlaylist = {
                    Toast.makeText(context, "Saved in Library — open in Library to add songs", Toast.LENGTH_SHORT).show()
                },
                onDeleteFromLibrary = {
                    showDeleteConfirm = true
                },
                onCycleSort = { sortMode = (sortMode + 1) % 3 },
                onDownloadAll = { showDownloadConfirm = true },
                onShare = { Toast.makeText(context, "Share link copied", Toast.LENGTH_SHORT).show() }
            )
        }

        if (showDeleteConfirm && albumPage != null) {
            val savedAlbumPlaylist = playlists.firstOrNull {
                it.name.trim().equals(albumPage.album.title.trim(), ignoreCase = true)
            }
            if (savedAlbumPlaylist != null) {
                AlertDialog(
                    onDismissRequest = { showDeleteConfirm = false },
                    containerColor = if (appColors.isLight) appColors.surfaceLowest else Color(0xFF1E1E1E),
                    titleContentColor = appColors.onBackground,
                    textContentColor = appColors.onSurfaceVariant,
                    title = {
                        Text(
                            text = "Delete playlist",
                            fontWeight = FontWeight.Bold,
                            fontFamily = CircularSp
                        )
                    },
                    text = {
                        Text(
                            text = "Are you sure you want to remove '${albumPage.album.title}' from your Library?",
                            fontFamily = CircularSp
                        )
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                viewModel.deletePlaylist(savedAlbumPlaylist.id)
                                showDeleteConfirm = false
                                Toast.makeText(context, "Removed '${albumPage.album.title}' from Library", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = appColors.primaryAccent,
                                contentColor = Color.White
                            )
                        ) {
                            Text("Delete", fontFamily = CircularSp, fontWeight = FontWeight.Bold)
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showDeleteConfirm = false }) {
                            Text("Cancel", color = appColors.onSurfaceVariant, fontFamily = CircularSp)
                        }
                    }
                )
            }
        }

        if (showDownloadConfirm && albumPage != null) {
            val allAlbumSongs = remember(albumPage) {
                albumPage.songs.map {
                    Song(
                        id = it.id,
                        title = it.title,
                        artist = it.artists.joinToString(", ") { a -> a.name }
                            .ifBlank { albumPage.album.artists?.joinToString(", ") { a -> a.name } ?: "Unknown Artist" },
                        album = albumPage.album.title,
                        duration = it.duration ?: 0,
                        coverUrl = (it.thumbnail ?: albumPage.album.thumbnail).toHighResThumbnail(540)
                    )
                }
            }
            AlertDialog(
                onDismissRequest = { showDownloadConfirm = false },
                containerColor = if (appColors.isLight) appColors.surfaceLowest else Color(0xFF1E1E1E),
                titleContentColor = appColors.onBackground,
                textContentColor = appColors.onSurfaceVariant,
                title = {
                    Text(
                        text = "Download all?",
                        fontWeight = FontWeight.Bold,
                        fontFamily = CircularSp
                    )
                },
                text = {
                    Text(
                        text = "Download ${allAlbumSongs.size} songs for offline listening? Songs will download 1 by 1 in queue.",
                        fontFamily = CircularSp
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            val count = viewModel.downloadAllTracks(allAlbumSongs)
                            Toast.makeText(
                                context,
                                if (count > 0) "Queued $count songs for download" else "All songs already downloaded or queued",
                                Toast.LENGTH_SHORT
                            ).show()
                            showDownloadConfirm = false
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = appColors.primaryAccent,
                            contentColor = Color.White
                        )
                    ) {
                        Text("Download", fontFamily = CircularSp, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showDownloadConfirm = false }) {
                        Text("Cancel", color = appColors.onSurfaceVariant, fontFamily = CircularSp)
                    }
                }
            )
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
