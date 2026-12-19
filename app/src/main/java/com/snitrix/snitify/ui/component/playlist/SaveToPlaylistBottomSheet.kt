package com.snitrix.snitify.ui.component.playlist

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import com.snitrix.snitify.ui.theme.AppDimens
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.snitrix.snitify.R
import com.snitrix.snitify.data.model.Song
import com.snitrix.snitify.ui.component.TransparentDialogSystemBars
import com.snitrix.snitify.ui.viewmodel.MusicViewModel

private val SpotifyGreen = Color(0xFF1DB954)
private val SheetDark = Color(0xFF181818)
private val SearchPillBg = Color(0xFF282828)
private val TextSubtle = Color(0xFFB3B3B3)
private val ItemSurface = Color(0xFF1E1E1E)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SaveToPlaylistBottomSheet(
    song: Song,
    viewModel: MusicViewModel,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val playlists by viewModel.playlists.collectAsState()
    val likedTrackIds by viewModel.likedTrackIds.collectAsState()
    val isLiked = likedTrackIds.contains(song.id)

    var searchQuery by remember { mutableStateOf("") }
    var showCreateDialog by remember { mutableStateOf(false) }
    var newPlaylistName by remember { mutableStateOf("") }

    // Track playlist membership locally for instant reactive checkmarks
    var refreshTrigger by remember { mutableStateOf(0) }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val appColors = com.snitrix.snitify.ui.theme.LocalAppThemeColors.current
    val sheetBg = if (appColors.isLight) appColors.surfaceLowest else SheetDark
    val textPrimary = appColors.onBackground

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
                .fillMaxHeight(0.82f)
                .padding(horizontal = 20.dp)
        ) {
            // Top Navigation Bar: Cancel (left) and Done (right)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Cancel",
                    color = textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .clickable(
                            indication = null,
                            interactionSource = remember { MutableInteractionSource() },
                            onClick = onDismiss
                        )
                        .padding(vertical = 4.dp)
                )

                Text(
                    text = "Done",
                    color = textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clickable(
                            indication = null,
                            interactionSource = remember { MutableInteractionSource() },
                            onClick = onDismiss
                        )
                        .padding(vertical = 4.dp)
                )
            }

            // Header: "Save in" on left, "New playlist" on right
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Save in",
                    color = textPrimary,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )

                Text(
                    text = "New playlist",
                    color = SpotifyGreen,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clickable(
                            indication = null,
                            interactionSource = remember { MutableInteractionSource() },
                            onClick = { showCreateDialog = true }
                        )
                        .padding(vertical = 4.dp)
                )
            }

            // Scrollable List of Playlists
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Item 1: Liked Songs
                item {
                    val purpleGradient = Brush.linearGradient(
                        colors = listOf(Color(0xFF450AF5), Color(0xFF8E44AD), Color(0xFFC39BD3))
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                viewModel.toggleLike(song)
                                Toast.makeText(
                                    context,
                                    if (!isLiked) "Added to Liked Songs" else "Removed from Liked Songs",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                            .padding(vertical = 8.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Purple Heart Thumbnail
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(purpleGradient),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.encore_icon_heart_active_24),
                                contentDescription = "Liked Songs",
                                tint = Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(14.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Liked Songs",
                                color = textPrimary,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    painter = painterResource(id = R.drawable.encore_icon_pin_16),
                                    contentDescription = "Pinned",
                                    tint = SpotifyGreen,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }

                        // Right Action: Circle Plus or Green Checkmark
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(if (isLiked) SpotifyGreen else Color.Transparent)
                                .border(
                                    width = if (isLiked) 0.dp else 1.5.dp,
                                    color = if (isLiked) Color.Transparent else Color(0xFFB3B3B3),
                                    shape = CircleShape
                                )
                                .clickable {
                                    viewModel.toggleLike(song)
                                    Toast.makeText(
                                        context,
                                        if (!isLiked) "Added to Liked Songs" else "Removed from Liked Songs",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (isLiked) {
                                Icon(
                                    painter = painterResource(id = R.drawable.encore_icon_check_24),
                                    contentDescription = "Added",
                                    tint = Color.Black,
                                    modifier = Modifier.size(18.dp)
                                )
                            } else {
                                Icon(
                                    painter = painterResource(id = R.drawable.encore_icon_plus_24),
                                    contentDescription = "Add",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                // Items 2..N: User Playlists
                items(playlists, key = { it.id }) { playlist ->
                    val plSongs = remember(playlist.id, refreshTrigger) {
                        viewModel.getPlaylistSongs(playlist.id)
                    }
                    val isSongInPlaylist = plSongs.any { it.id == song.id }
                    val songCountStr = "${plSongs.size} ${if (plSongs.size == 1) "song" else "songs"}"

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                if (isSongInPlaylist) {
                                    viewModel.removeSongFromPlaylist(playlist.id, song.id)
                                    Toast.makeText(context, "Removed from '${playlist.name}'", Toast.LENGTH_SHORT).show()
                                } else {
                                    viewModel.addSongToPlaylist(playlist.id, song)
                                    Toast.makeText(context, "Added to '${playlist.name}'", Toast.LENGTH_SHORT).show()
                                }
                                refreshTrigger++
                            }
                            .padding(vertical = 8.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Playlist Thumbnail / Cover
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(RoundedCornerShape(6.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            com.snitrix.snitify.ui.component.PlaylistCollageCover(
                                logoPath = playlist.logoPath,
                                songs = plSongs,
                                modifier = Modifier.fillMaxSize()
                            )
                        }

                        Spacer(modifier = Modifier.width(14.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = playlist.name,
                                color = textPrimary,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = songCountStr,
                                color = Color(0xFFB3B3B3),
                                fontSize = 13.sp
                            )
                        }

                        // Right Action: Circle Plus or Green Checkmark
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(if (isSongInPlaylist) SpotifyGreen else Color.Transparent)
                                .border(
                                    width = if (isSongInPlaylist) 0.dp else 1.5.dp,
                                    color = if (isSongInPlaylist) Color.Transparent else Color(0xFFB3B3B3),
                                    shape = CircleShape
                                )
                                .clickable {
                                    if (isSongInPlaylist) {
                                        viewModel.removeSongFromPlaylist(playlist.id, song.id)
                                        Toast.makeText(context, "Removed from '${playlist.name}'", Toast.LENGTH_SHORT).show()
                                    } else {
                                        viewModel.addSongToPlaylist(playlist.id, song)
                                        Toast.makeText(context, "Added to '${playlist.name}'", Toast.LENGTH_SHORT).show()
                                    }
                                    refreshTrigger++
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSongInPlaylist) {
                                Icon(
                                    painter = painterResource(id = R.drawable.encore_icon_check_24),
                                    contentDescription = "Added",
                                    tint = Color.Black,
                                    modifier = Modifier.size(18.dp)
                                )
                            } else {
                                Icon(
                                    painter = painterResource(id = R.drawable.encore_icon_plus_24),
                                    contentDescription = "Add",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                // Item Last: "+ New playlist" row
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { showCreateDialog = true }
                            .padding(vertical = 8.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color(0xFF282828)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_plus),
                                contentDescription = "New playlist",
                                tint = Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(14.dp))

                        Text(
                            text = "New playlist",
                            color = textPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            // Bottom Centered "Done" Pill Button
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(vertical = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .heightIn(min = AppDimens.ButtonMinHeight)
                        .widthIn(min = 140.dp)
                        .clip(CircleShape)
                        .background(SpotifyGreen)
                        .clickable(onClick = onDismiss)
                        .padding(horizontal = 24.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Done",
                        color = Color.Black,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }

    // Inline Create Playlist Dialog
    if (showCreateDialog) {
        AlertDialog(
            onDismissRequest = {
                showCreateDialog = false
                newPlaylistName = ""
            },
            title = {
                Text(
                    text = "Give your playlist a name",
                    color = textPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
            },
            text = {
                OutlinedTextField(
                    value = newPlaylistName,
                    onValueChange = { newPlaylistName = it },
                    placeholder = { Text("My playlist", color = Color(0xFF888888)) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = textPrimary,
                        unfocusedTextColor = textPrimary,
                        focusedBorderColor = SpotifyGreen,
                        unfocusedBorderColor = Color(0xFF555555),
                        cursorColor = SpotifyGreen
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = newPlaylistName.trim()
                        if (trimmed.isNotEmpty()) {
                            val created = viewModel.createPlaylist(trimmed, null)
                            if (created) {
                                // Find created playlist or re-fetch to add song
                                val allPl = viewModel.playlists.value
                                val pl = allPl.find { it.name.equals(trimmed, ignoreCase = true) }
                                if (pl != null) {
                                    viewModel.addSongToPlaylist(pl.id, song)
                                }
                                refreshTrigger++
                                Toast.makeText(context, "Created '$trimmed' and added song", Toast.LENGTH_SHORT).show()
                            } else {
                                Toast.makeText(context, "Playlist '$trimmed' already exists", Toast.LENGTH_SHORT).show()
                            }
                        }
                        showCreateDialog = false
                        newPlaylistName = ""
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SpotifyGreen)
                ) {
                    Text("Create", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                Button(
                    onClick = {
                        showCreateDialog = false
                        newPlaylistName = ""
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent)
                ) {
                    Text("Cancel", color = textPrimary)
                }
            },
            containerColor = Color(0xFF242424),
            shape = RoundedCornerShape(16.dp)
        )
    }
}
