package com.snitrix.snitify.ui.screens

import android.widget.Toast
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.snitrix.snitify.R
import com.snitrix.snitify.data.model.Song
import com.snitrix.snitify.playback.DownloadStatus
import com.snitrix.snitify.ui.component.DownloadProgressWidget
import com.snitrix.snitify.ui.component.RowVisualizer
import com.snitrix.snitify.ui.component.SpotifyAsyncImage
import com.snitrix.snitify.ui.component.SpotifyTrackListSkeleton
import com.snitrix.snitify.ui.component.player.PlayerOptionsMenuBottomSheet
import com.snitrix.snitify.ui.component.playlist.SaveToPlaylistBottomSheet
import com.snitrix.snitify.ui.theme.BackgroundBlack
import com.snitrix.snitify.ui.theme.DividerColor
import com.snitrix.snitify.ui.theme.GlassBorder
import com.snitrix.snitify.ui.theme.LocalAppThemeColors
import com.snitrix.snitify.ui.theme.TextPrimary
import com.snitrix.snitify.ui.theme.TextSecondary
import com.snitrix.snitify.ui.viewmodel.MusicViewModel

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun TrackListScreen(
    title: String,
    tracks: List<Song>,
    currentTrack: Song?,
    onTrackSelect: (Song, List<Song>) -> Unit,
    onBack: () -> Unit,
    onDeleteTrack: ((Song) -> Unit)? = null,
    viewModel: MusicViewModel? = null,
    onNavigateToDownloads: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val appColors = LocalAppThemeColors.current
    val context = LocalContext.current

    val isPlaying by viewModel?.isPlaying?.collectAsState() ?: remember { mutableStateOf(false) }
    val downloadStatusMap by viewModel?.downloadStatusFlow?.collectAsState() ?: remember { mutableStateOf(emptyMap()) }
    val downloadedTracks by viewModel?.downloadedTracks?.collectAsState() ?: remember { mutableStateOf(emptyList()) }
    val userPlaylists by viewModel?.playlists?.collectAsState() ?: remember { mutableStateOf(emptyList()) }

    val isLocalCategory = title.equals("Favorites", ignoreCase = true) ||
            title.equals("Downloads", ignoreCase = true) ||
            title.equals("Downloaded Songs", ignoreCase = true) ||
            title.equals("Liked Songs", ignoreCase = true)

    var displayTracks by remember(tracks) { mutableStateOf(tracks) }
    var isLoadingFeed by remember { mutableStateOf(tracks.isEmpty() && viewModel != null && !isLocalCategory) }

    LaunchedEffect(title, tracks) {
        if (tracks.isNotEmpty()) {
            displayTracks = tracks
            isLoadingFeed = false
        } else if (viewModel != null && !isLocalCategory) {
            isLoadingFeed = true
            displayTracks = viewModel.fetchFeedForQuery(title)
            isLoadingFeed = false
        } else {
            isLoadingFeed = false
        }
    }

    var selectedSongForBottomSheet by remember { mutableStateOf<Song?>(null) }
    var songToDeleteDownload by remember { mutableStateOf<Song?>(null) }
    var showAddToPlaylistModalForSong by remember { mutableStateOf<Song?>(null) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(appColors.background)
            .statusBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Header Bar with Back and Title (clean, no search clutter)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_back),
                        contentDescription = "Back",
                        tint = TextPrimary,
                        modifier = Modifier.size(24.dp)
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Text(
                    text = title,
                    color = TextPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }

            if (isLoadingFeed) {
                SpotifyTrackListSkeleton()
            } else if (displayTracks.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No songs in this list.",
                        color = TextSecondary,
                        fontSize = 16.sp
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 140.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    itemsIndexed(displayTracks, key = { index, song -> "tl_${title}_${song.id}_$index" }) { _, song ->
                        val isCurrentTrack = currentTrack?.id == song.id
                        val dlProgress = downloadStatusMap[song.id]
                        val isResolvingCover = song.coverUrl.isBlank() || song.id.startsWith("spotify") || song.id.startsWith("import")

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .combinedClickable(
                                    onClick = {
                                        if (isCurrentTrack && viewModel != null) {
                                            viewModel.togglePlay()
                                        } else {
                                            onTrackSelect(song, displayTracks)
                                        }
                                    },
                                    onLongClick = {
                                        selectedSongForBottomSheet = song
                                    }
                                )
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Song Thumbnail with Interactive Play / Pause / Spinner Overlay Button
                            Box(
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0xFF222222))
                                    .clickable {
                                        if (isCurrentTrack) {
                                            viewModel?.togglePlay()
                                        } else {
                                            onTrackSelect(song, displayTracks)
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                SpotifyAsyncImage(
                                    model = song.finalCover,
                                    contentDescription = song.title,
                                    contentScale = ContentScale.Crop,
                                    shape = RoundedCornerShape(10.dp),
                                    fallbackIconRes = R.drawable.encore_icon_track_24,
                                    modifier = Modifier.fillMaxSize()
                                )

                                if (dlProgress != null && (dlProgress.status == DownloadStatus.DOWNLOADING || dlProgress.status == DownloadStatus.PENDING)) {
                                    com.snitrix.snitify.ui.component.DownloadThumbnailOverlay(progressPercent = dlProgress.percent)
                                } else {
                                    // Interactive Play / Pause Badge Overlay
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(
                                                if (isCurrentTrack && isPlaying) appColors.primaryAccent.copy(alpha = 0.55f)
                                                else Color.Black.copy(alpha = 0.35f)
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            painter = painterResource(
                                                id = if (isCurrentTrack && isPlaying) R.drawable.ic_pause else R.drawable.ic_play
                                            ),
                                            contentDescription = if (isCurrentTrack && isPlaying) "Pause" else "Play",
                                            tint = Color.White,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.width(14.dp))

                            // Song Details Title & Artist
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = song.title,
                                    color = if (isCurrentTrack) appColors.primaryAccent else TextPrimary,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                if (dlProgress != null && (dlProgress.status == DownloadStatus.DOWNLOADING || dlProgress.status == DownloadStatus.PENDING)) {
                                    Text(
                                        text = "Downloading... ${dlProgress.percent}%",
                                        color = appColors.primaryAccent,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                } else {
                                    Text(
                                        text = song.artist,
                                        color = TextSecondary,
                                        fontSize = 13.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            if (isCurrentTrack && (dlProgress == null || (dlProgress.status != DownloadStatus.DOWNLOADING && dlProgress.status != DownloadStatus.PENDING))) {
                                RowVisualizer(isPlaying = isPlaying, color = appColors.primaryAccent)
                            }

                            // 3-Dot Options Button
                            IconButton(onClick = { selectedSongForBottomSheet = song }) {
                                Icon(
                                    painter = painterResource(id = R.drawable.encore_icon_more_android_24),
                                    contentDescription = "Options",
                                    tint = TextSecondary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }



        // Spotify 3-Dot Options Bottom Sheet Menu using PlayerOptionsMenuBottomSheet & SaveToPlaylistBottomSheet
        if (selectedSongForBottomSheet != null && viewModel != null) {
            val songToHandle = selectedSongForBottomSheet!!
            PlayerOptionsMenuBottomSheet(
                song = songToHandle,
                viewModel = viewModel,
                onAddToPlaylist = {
                    showAddToPlaylistModalForSong = songToHandle
                    selectedSongForBottomSheet = null
                },
                onDismiss = { selectedSongForBottomSheet = null }
            )
        }

        // Add to Playlist Picker Dialog Modal
        if (showAddToPlaylistModalForSong != null && viewModel != null) {
            val targetSong = showAddToPlaylistModalForSong!!
            com.snitrix.snitify.ui.component.playlist.SaveToPlaylistBottomSheet(
                song = targetSong,
                viewModel = viewModel,
                onDismiss = { showAddToPlaylistModalForSong = null }
            )
        }
    }
}
