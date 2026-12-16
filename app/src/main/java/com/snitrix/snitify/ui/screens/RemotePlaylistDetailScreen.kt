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
import com.snitrix.snitify.playback.DownloadStatus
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
import com.snitrix.snitify.ui.component.RowVisualizer
import com.snitrix.snitify.ui.component.SpotifyAsyncImage
import com.snitrix.snitify.ui.component.player.PlayerOptionsMenuBottomSheet
import com.snitrix.snitify.ui.theme.CircularSp
import com.snitrix.snitify.ui.theme.LocalAppThemeColors
import com.snitrix.snitify.ui.viewmodel.MusicViewModel
import com.snitrix.snitify.utils.toHighResThumbnail

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun RemotePlaylistDetailScreen(
    playlistId: String,
    viewModel: MusicViewModel,
    onNavigateToArtist: (String) -> Unit,
    onBackClick: () -> Unit,
    bottomPadding: Dp = 140.dp,
    modifier: Modifier = Modifier
) {
    var isSearchActive by remember(playlistId) { mutableStateOf(false) }
    var inPageQuery by remember(playlistId) { mutableStateOf("") }
    var savedScrollIndex by remember(playlistId) { mutableStateOf(0) }
    var savedScrollOffset by remember(playlistId) { mutableStateOf(0) }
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
    val playlistPageRaw by viewModel.remotePlaylistPage.collectAsState()
    val loadedKey by viewModel.loadedRemotePlaylistKey.collectAsState()
    val isLoading by viewModel.isLoadingRemotePlaylist.collectAsState()
    val currentTrack by viewModel.currentTrack.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()
    val isTrackLoading by viewModel.isTrackLoading.collectAsState()
    val downloadedTracks by viewModel.downloadedTracks.collectAsState()
    val downloadStatusMap by viewModel.downloadStatusFlow.collectAsState()
    val playlists by viewModel.playlists.collectAsState()
    var selectedSongForOptions by remember { mutableStateOf<Song?>(null) }
    var sortMode by remember { mutableStateOf(0) } // 0 = Original, 1 = A-Z, 2 = Z-A
    var showDownloadConfirm by remember { mutableStateOf(false) }
    var showOptionsSheet by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val playlistPage = if (loadedKey == playlistId) playlistPageRaw else null

    val lazyListState = remember(playlistId) { LazyListState() }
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

    LaunchedEffect(playlistId) {
        viewModel.loadRemotePlaylistPage(playlistId)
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
            isLoading || loadedKey != playlistId -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = appColors.primaryAccent)
                }
            }
            playlistPage == null -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = "Couldn't load playlist",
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
                            .clickable { viewModel.loadRemotePlaylistPage(playlistId) }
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
                val page = playlistPage
                val playlistItem = page.playlist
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
                val savedLibraryPlaylist = playlists.firstOrNull {
                    it.name.trim().equals(playlistItem.title.trim(), ignoreCase = true)
                }
                val isSavedInLibrary = savedLibraryPlaylist != null
                val isCurrentPlaylistTrack = allTracks.any { it.id == currentTrack?.id }
                val isPlaylistPlaying = isCurrentPlaylistTrack && isPlaying
                val downloadedIds = downloadedTracks.map { it.id }.toSet()
                val authorName = playlistItem.author?.name.orEmpty().ifBlank { "Playlist" }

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
                                    model = playlistItem.thumbnail?.toHighResThumbnail(1080)
                                        ?: allTracks.firstOrNull()?.coverUrl?.toHighResThumbnail(1080),
                                    contentDescription = playlistItem.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = playlistItem.title,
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
                            Spacer(modifier = Modifier.height(8.dp))
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = authorName,
                                color = appColors.primaryAccent,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = CircularSp,
                                modifier = Modifier.clickable(enabled = playlistItem.author?.id != null) {
                                    playlistItem.author?.id?.let { onNavigateToArtist(it) }
                                }
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(if (appColors.isLight) appColors.surface else Color(0xFF1E1E21))
                                        .padding(horizontal = 12.dp, vertical = 5.dp)
                                ) {
                                    Text(
                                        text = "Playlist",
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
                                        text = "${allTracks.size} songs",
                                        color = appColors.onSurfaceVariant,
                                        fontSize = 12.sp,
                                        fontFamily = CircularSp
                                    )
                                }
                            }
                        }
                    }

                    // Action Bar
                    item {
                        val actionGlassBg = if (appColors.isLight) appColors.surface else Color.White.copy(alpha = 0.10f)
                        val actionGlassBorder = if (appColors.isLight) appColors.divider else Color.White.copy(alpha = 0.09f)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(actionGlassBg)
                                    .border(1.dp, actionGlassBorder, CircleShape)
                                    .clickable(enabled = allTracks.isNotEmpty()) {
                                        showDownloadConfirm = true
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = painterResource(id = R.drawable.encore_icon_download_24),
                                    contentDescription = "Download Playlist",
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
                                            sourceHeader = "PLAYING PLAYLIST",
                                            sourceTitle = playlistItem.title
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
                                        if (isCurrentPlaylistTrack) {
                                            viewModel.togglePlay()
                                        } else {
                                            viewModel.playSongFromList(
                                                tracks.first(),
                                                tracks,
                                                sourceHeader = "PLAYING PLAYLIST",
                                                sourceTitle = playlistItem.title
                                            )
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                PlayPauseLoadingIcon(
                                    isPlaying = isPlaylistPlaying,
                                    isLoading = isCurrentPlaylistTrack && isTrackLoading,
                                    tint = Color.White,
                                    iconSize = 22.dp,
                                    spinnerSize = 40.dp
                                )
                            }
                        }
                    }
                    }

                    // Tracklist
                    itemsIndexed(tracks, key = { idx, song -> "rpl_track_${idx}_${song.id}" }) { _, song ->
                        val isActive = currentTrack?.id == song.id
                        val isDownloaded = downloadedIds.contains(song.id)
                        val dlProgress = downloadStatusMap[song.id]
                        CollectionTrackRow(
                            song = song.copy(artist = song.artist.ifBlank { authorName }),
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
                                    sourceHeader = "PLAYING PLAYLIST",
                                    sourceTitle = playlistItem.title
                                )
                            },
                            onThumbnailClick = {
                                if (isActive) viewModel.togglePlay()
                                else viewModel.playSongFromList(
                                    song,
                                    tracks,
                                    sourceHeader = "PLAYING PLAYLIST",
                                    sourceTitle = playlistItem.title
                                )
                            },
                            onOptionsClick = { selectedSongForOptions = song }
                        )
                    }
                }
            }
        }

        // Sticky Collapsing Top Bar with Library-style Search Pill
        CollectionStickyTopBar(
            title = playlistPage?.playlist?.title.orEmpty(),
            searchPlaceholder = "Find in playlist",
            hasItems = playlistPage?.songs?.isNotEmpty() == true,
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

        if (showOptionsSheet && playlistPage != null) {
            val allPlaylistSongs = remember(playlistPage) {
                playlistPage.songs.map {
                    Song(
                        id = it.id,
                        title = it.title,
                        artist = it.artists.joinToString(", ") { a -> a.name }.ifBlank { "Unknown Artist" },
                        album = playlistPage.playlist.title,
                        duration = it.duration ?: 0,
                        coverUrl = it.thumbnail.toHighResThumbnail(540)
                    )
                }
            }
            val savedPlaylist = playlists.firstOrNull {
                it.name.trim().equals(playlistPage.playlist.title.trim(), ignoreCase = true)
            }
            CollectionOptionsBottomSheet(
                title = playlistPage.playlist.title,
                subtitle = "${allPlaylistSongs.size} songs",
                coverUrl = playlistPage.playlist.thumbnail?.toHighResThumbnail(540)
                    ?: allPlaylistSongs.firstOrNull()?.coverUrl,
                isSavedInLibrary = savedPlaylist != null,
                sortMode = sortMode,
                appColors = appColors,
                onDismiss = { showOptionsSheet = false },
                onAddToLibrary = {
                    val saved = viewModel.saveRemotePlaylistToLibrary(
                        playlistPage.playlist.title,
                        playlistPage.playlist.thumbnail,
                        allPlaylistSongs
                    )
                    Toast.makeText(
                        context,
                        if (saved) "Added '${playlistPage.playlist.title}' to Library" else "Already in Library",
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

        if (showDeleteConfirm && playlistPage != null) {
            val savedPlaylist = playlists.firstOrNull {
                it.name.trim().equals(playlistPage.playlist.title.trim(), ignoreCase = true)
            }
            if (savedPlaylist != null) {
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
                            text = "Are you sure you want to remove '${playlistPage.playlist.title}' from your Library?",
                            fontFamily = CircularSp
                        )
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                viewModel.deletePlaylist(savedPlaylist.id)
                                showDeleteConfirm = false
                                Toast.makeText(context, "Removed '${playlistPage.playlist.title}' from Library", Toast.LENGTH_SHORT).show()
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

        if (showDownloadConfirm && playlistPage != null) {
            val allSongsToDownload = remember(playlistPage) {
                playlistPage.songs.map {
                    Song(
                        id = it.id,
                        title = it.title,
                        artist = it.artists.joinToString(", ") { a -> a.name }.ifBlank { "Unknown Artist" },
                        album = playlistPage.playlist.title,
                        duration = it.duration ?: 0,
                        coverUrl = it.thumbnail.toHighResThumbnail(540)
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
                        text = "Download ${allSongsToDownload.size} songs for offline listening? Songs will download 1 by 1 in queue.",
                        fontFamily = CircularSp
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            val count = viewModel.downloadAllTracks(allSongsToDownload)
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
