package com.snitrix.snitify.ui.component.player

import android.app.Activity
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import com.snitrix.snitify.ui.theme.responsiveSheetContent
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.snitrix.snitify.ui.component.SpotifyAsyncImage
import com.snitrix.snitify.R
import com.snitrix.snitify.data.model.Song
import com.snitrix.snitify.playback.DownloadStatus
import com.snitrix.snitify.ui.component.TransparentDialogSystemBars
import com.snitrix.snitify.ui.theme.ThemeManager
import com.snitrix.snitify.ui.viewmodel.LocalDeleteResult
import com.snitrix.snitify.ui.viewmodel.MusicViewModel

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.TextButton
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

private val SheetDark = Color(0xFF181818)
private val DialogDark = Color(0xFF282828)
private val DividerLine = Color(0xFF282828)
private val TextSubtle = Color(0xFFB3B3B3)
private val SpotifyGreen = Color(0xFF1DB954)
private val DangerRed = Color(0xFFFF5252)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerOptionsMenuBottomSheet(
    song: Song,
    viewModel: MusicViewModel,
    onAddToPlaylist: () -> Unit,
    onDismiss: () -> Unit,
    showLyricsToggle: Boolean = false,
    onOpenSleepTimer: (() -> Unit)? = null,
    onRemoveFromPlaylist: (() -> Unit)? = null,
    customActionTitle: String? = null,
    customActionIcon: Int? = null,
    onCustomAction: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val likedTrackIds by viewModel.likedTrackIds.collectAsState()
    val isLiked = likedTrackIds.contains(song.id)

    val downloadedTracks by viewModel.downloadedTracks.collectAsState()
    val isDownloaded = downloadedTracks.any { it.id == song.id }

    val downloadProgress by viewModel.downloadStatusFlow.collectAsState()
    val trackProgress = downloadProgress[song.id]
    val currentStatus = trackProgress?.status ?: DownloadStatus.IDLE
    val isDownloading = currentStatus == DownloadStatus.DOWNLOADING || currentStatus == DownloadStatus.PENDING
    val pct = trackProgress?.percent ?: 0

    val lyricsEnabled by ThemeManager.lyricsEnabled.collectAsState()
    var showDeleteConfirmDialog by remember { mutableStateOf(false) }
    var showDeleteLocalSongConfirmDialog by remember { mutableStateOf(false) }
    var isRemovedFromPlaylist by remember { mutableStateOf(false) }
    var pendingDeleteSong by remember { mutableStateOf<Song?>(null) }

    val deletePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        val target = pendingDeleteSong
        pendingDeleteSong = null
        if (result.resultCode == Activity.RESULT_OK && target != null) {
            viewModel.onLocalSongDeletePermissionGranted(target)
            Toast.makeText(context, "Song deleted from device", Toast.LENGTH_SHORT).show()
            onDismiss()
        } else {
            Toast.makeText(context, "Delete cancelled", Toast.LENGTH_SHORT).show()
        }
    }

    val purpleGradient = Brush.linearGradient(
        colors = listOf(Color(0xFF450AF5), Color(0xFF8E44AD), Color(0xFFC39BD3))
    )

    val appColors = com.snitrix.snitify.ui.theme.LocalAppThemeColors.current
    val sheetBg = if (appColors.isLight) appColors.surfaceLowest else SheetDark
    val dialogBg = if (appColors.isLight) appColors.surfaceLowest else DialogDark
    val dividerColor = if (appColors.isLight) appColors.divider else DividerLine
    val textPrimary = appColors.onBackground
    val textSecondary = if (appColors.isLight) appColors.onSurfaceVariant else TextSubtle

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = sheetBg,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(vertical = 10.dp)
                    .size(width = 36.dp, height = 4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color(0xFF555555))
            )
        }
    ) {
        TransparentDialogSystemBars()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .responsiveSheetContent()
        ) {
            // Header: Song Thumbnail + Title + Artist • Album
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SpotifyAsyncImage(
                    model = song.finalCover,
                    contentDescription = song.title,
                    contentScale = ContentScale.Crop,
                    shape = RoundedCornerShape(6.dp),
                    fallbackIconRes = R.drawable.encore_icon_track_24,
                    modifier = Modifier.size(54.dp)
                )

                Spacer(modifier = Modifier.width(14.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = song.title,
                        color = textPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    val subtitle = if (song.album.isNotBlank() && song.album != "null") {
                        "${song.artist} • ${song.album}"
                    } else {
                        song.artist
                    }
                    Text(
                        text = subtitle,
                        color = textSecondary,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            HorizontalDivider(color = dividerColor, thickness = 0.8.dp)
            Spacer(modifier = Modifier.height(8.dp))

            // Option 1: Add to Liked Songs / Remove from Liked Songs
            val likeHaptic = androidx.compose.ui.platform.LocalHapticFeedback.current
            val likeScope = rememberCoroutineScope()
            val menuHeartScale = remember { androidx.compose.animation.core.Animatable(1f) }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable {
                        val willLike = !isLiked
                        likeHaptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                        viewModel.toggleLike(song)
                        likeScope.launch {
                            menuHeartScale.snapTo(if (willLike) 0.8f else 0.76f)
                            if (willLike) {
                                menuHeartScale.animateTo(
                                    1.34f,
                                    animationSpec = androidx.compose.animation.core.spring(
                                        dampingRatio = androidx.compose.animation.core.Spring.DampingRatioMediumBouncy,
                                        stiffness = androidx.compose.animation.core.Spring.StiffnessMedium
                                    )
                                )
                            }
                            menuHeartScale.animateTo(
                                1f,
                                animationSpec = androidx.compose.animation.core.spring(
                                    dampingRatio = androidx.compose.animation.core.Spring.DampingRatioMediumBouncy,
                                    stiffness = androidx.compose.animation.core.Spring.StiffnessMedium
                                )
                            )
                        }
                        Toast.makeText(
                            context,
                            if (willLike) "Added to Liked Songs" else "Removed from Liked Songs",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                    .padding(vertical = 14.dp, horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(purpleGradient),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(id = if (isLiked) R.drawable.encore_icon_heart_active_24 else R.drawable.encore_icon_heart_24),
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier
                            .size(16.dp)
                            .scale(menuHeartScale.value)
                    )
                }

                Spacer(modifier = Modifier.width(16.dp))

                Text(
                    text = if (isLiked) "Remove from Liked Songs" else "Add to Liked Songs",
                    color = textPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            // Option 2: Add to playlist / Remove from playlist (Dynamic In-Place)
            if (onRemoveFromPlaylist != null && !isRemovedFromPlaylist) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            isRemovedFromPlaylist = true
                            onRemoveFromPlaylist()
                        }
                        .padding(vertical = 14.dp, horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.encore_icon_minus_circle_24),
                        contentDescription = null,
                        tint = textPrimary,
                        modifier = Modifier.size(24.dp)
                    )

                    Spacer(modifier = Modifier.width(18.dp))

                    Text(
                        text = "Remove from playlist",
                        color = textPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            onDismiss()
                            onAddToPlaylist()
                        }
                        .padding(vertical = 14.dp, horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(if (appColors.isLight) appColors.surface else Color(0xFF2E2E2E)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.encore_icon_plus_24),
                            contentDescription = null,
                            tint = textPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(16.dp))

                    Text(
                        text = "Add to playlist",
                        color = textPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            // Option 2.5: Add to queue
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable {
                        viewModel.addSongsToQueue(listOf(song))
                        Toast.makeText(context, "Added to queue", Toast.LENGTH_SHORT).show()
                        onDismiss()
                    }
                    .padding(vertical = 14.dp, horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.encore_icon_add_to_queue_24),
                    contentDescription = null,
                    tint = textPrimary,
                    modifier = Modifier.size(24.dp)
                )

                Spacer(modifier = Modifier.width(18.dp))

                Text(
                    text = "Add to queue",
                    color = textPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            // Option 3: Download song / Cancel download (X%) / Delete download / Delete local song
            val isLocal = song.isLocal
            if (isDownloaded && !isLocal) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            Toast.makeText(context, "Saving to Downloads...", Toast.LENGTH_SHORT).show()
                            viewModel.saveToPublicDownloadsAsync(song) { saved ->
                                Toast.makeText(
                                    context,
                                    if (saved) "Saved to Downloads" else "Failed to save to Downloads",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                            onDismiss()
                        }
                        .padding(vertical = 14.dp, horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_download),
                        contentDescription = null,
                        tint = textPrimary,
                        modifier = Modifier.size(24.dp)
                    )

                    Spacer(modifier = Modifier.width(18.dp))

                    Text(
                        text = "Save to device",
                        color = textPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable {
                        if (isLocal) {
                            showDeleteLocalSongConfirmDialog = true
                        } else if (isDownloaded) {
                            showDeleteConfirmDialog = true
                        } else if (isDownloading) {
                            viewModel.cancelDownload(song.id)
                            Toast.makeText(context, "Download cancelled", Toast.LENGTH_SHORT).show()
                        } else {
                            viewModel.downloadTrack(song)
                            Toast.makeText(context, "Starting download...", Toast.LENGTH_SHORT).show()
                        }
                    }
                    .padding(vertical = 14.dp, horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isDownloading) {
                    Box(
                        modifier = Modifier.size(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = SpotifyGreen,
                            strokeWidth = 2.dp
                        )
                        Icon(
                            painter = painterResource(id = R.drawable.encore_icon_download_24),
                            contentDescription = null,
                            tint = SpotifyGreen,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                } else {
                    val downloadIcon = when {
                        isLocal || isDownloaded -> R.drawable.ic_delete
                        else -> R.drawable.encore_icon_download_24
                    }
                    Icon(
                        painter = painterResource(id = downloadIcon),
                        contentDescription = null,
                        tint = textPrimary,
                        modifier = Modifier.size(24.dp)
                    )
                }

                Spacer(modifier = Modifier.width(18.dp))

                val downloadText = when {
                    isLocal -> "Delete song"
                    isDownloaded -> "Delete song"
                    isDownloading -> "Cancel download ($pct%)"
                    else -> "Download song"
                }

                val downloadColor = when {
                    isDownloading -> SpotifyGreen
                    else -> textPrimary
                }

                Text(
                    text = downloadText,
                    color = downloadColor,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            // Option 4: Lyrics on / off toggle (ONLY inside NowPlayingScreen)
            if (showLyricsToggle) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            val newState = !lyricsEnabled
                            ThemeManager.setLyricsEnabled(newState)
                            Toast.makeText(
                                context,
                                if (newState) "Lyrics turned on" else "Lyrics turned off",
                                Toast.LENGTH_SHORT
                            ).show()
                            onDismiss()
                        }
                        .padding(vertical = 14.dp, horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.encore_icon_lyrics_24),
                        contentDescription = null,
                        tint = if (lyricsEnabled) appColors.primaryAccent else textPrimary,
                        modifier = Modifier.size(24.dp)
                    )

                    Spacer(modifier = Modifier.width(18.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (lyricsEnabled) "Lyrics off" else "Lyrics on",
                            color = textPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = if (lyricsEnabled) "Tap to hide lyrics" else "Tap to show lyrics",
                            color = textSecondary,
                            fontSize = 12.sp
                        )
                    }
                }
            }

            // Option: Sleep timer
            if (onOpenSleepTimer != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            onDismiss()
                            onOpenSleepTimer()
                        }
                        .padding(vertical = 14.dp, horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_timer),
                        contentDescription = null,
                        tint = textPrimary,
                        modifier = Modifier.size(24.dp)
                    )

                    Spacer(modifier = Modifier.width(18.dp))

                    Text(
                        text = "Sleep timer",
                        color = textPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            // Contextual Custom Action (e.g., "Not Interested" or "Remove from Recent")
            if (!customActionTitle.isNullOrBlank() && onCustomAction != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            onDismiss()
                            onCustomAction()
                        }
                        .padding(vertical = 14.dp, horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        painter = painterResource(id = customActionIcon ?: R.drawable.encore_icon_hidden_24),
                        contentDescription = null,
                        tint = textPrimary,
                        modifier = Modifier.size(24.dp)
                    )

                    Spacer(modifier = Modifier.width(18.dp))

                    Text(
                        text = customActionTitle,
                        color = textPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }

    // Spotify-styled Delete Download Confirmation Dialog
    if (showDeleteConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirmDialog = false },
            containerColor = dialogBg,
            titleContentColor = textPrimary,
            textContentColor = textSecondary,
            shape = RoundedCornerShape(16.dp),
            title = {
                Text(
                    text = "Delete Song",
                    fontWeight = FontWeight.Bold,
                    fontSize = 19.sp
                )
            },
            text = {
                Text(
                    text = "Are you sure you want to delete '${song.title}'?",
                    fontSize = 14.sp,
                    lineHeight = 20.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirmDialog = false
                        viewModel.deleteDownloadedTrack(song.id)
                        Toast.makeText(context, "Song deleted", Toast.LENGTH_SHORT).show()
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SpotifyGreen)
                ) {
                    Text(
                        text = "Delete",
                        color = Color.Black,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                }
            },
            dismissButton = {
                Button(
                    onClick = { showDeleteConfirmDialog = false },
                    colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent)
                ) {
                    Text(
                        text = "Cancel",
                        color = textSecondary,
                        fontWeight = FontWeight.Medium,
                        fontSize = 15.sp
                    )
                }
            }
        )
    }

    // Spotify-styled Delete Local Song Confirmation Dialog
    if (showDeleteLocalSongConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteLocalSongConfirmDialog = false },
            containerColor = dialogBg,
            titleContentColor = textPrimary,
            textContentColor = textSecondary,
            shape = RoundedCornerShape(16.dp),
            title = {
                Text(
                    text = "Delete Song",
                    fontWeight = FontWeight.Bold,
                    fontSize = 19.sp
                )
            },
            text = {
                Text(
                    text = "Are you sure you want to delete '${song.title}'?",
                    fontSize = 14.sp,
                    lineHeight = 20.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteLocalSongConfirmDialog = false
                        when (val result = viewModel.deleteLocalSongWithResult(song)) {
                            is LocalDeleteResult.Deleted -> {
                                Toast.makeText(context, "Song deleted from device", Toast.LENGTH_SHORT).show()
                                onDismiss()
                            }
                            is LocalDeleteResult.RequiresPermission -> {
                                pendingDeleteSong = song
                                deletePermissionLauncher.launch(
                                    IntentSenderRequest.Builder(result.intentSender).build()
                                )
                            }
                            is LocalDeleteResult.Failed -> {
                                Toast.makeText(context, "Failed to delete song", Toast.LENGTH_SHORT).show()
                                onDismiss()
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SpotifyGreen)
                ) {
                    Text(
                        text = "Delete",
                        color = Color.Black,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                }
            },
            dismissButton = {
                Button(
                    onClick = { showDeleteLocalSongConfirmDialog = false },
                    colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent)
                ) {
                    Text(
                        text = "Cancel",
                        color = textSecondary,
                        fontWeight = FontWeight.Medium,
                        fontSize = 15.sp
                    )
                }
            }
        )
    }
}


