package com.snitrix.snitify.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Divider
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.snitrix.snitify.ui.component.SpotifyAsyncImage
import com.snitrix.snitify.R
import com.snitrix.snitify.data.model.Song
import com.snitrix.snitify.playback.DownloadProgress
import com.snitrix.snitify.playback.DownloadStatus
import com.snitrix.snitify.ui.component.DownloadProgressWidget
import com.snitrix.snitify.ui.component.BrowseCardIllustration
import com.snitrix.snitify.ui.component.BrowseIllustrationType
import com.snitrix.snitify.ui.component.RowVisualizer
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.draw.rotate
import com.snitrix.snitify.ui.theme.BackgroundBlack
import com.snitrix.snitify.ui.theme.CircularSp
import com.snitrix.snitify.ui.theme.DividerColor
import com.snitrix.snitify.ui.theme.GlassBorder
import com.snitrix.snitify.ui.theme.GlassSurface
import com.snitrix.snitify.ui.theme.SpotifyBlack
import com.snitrix.snitify.ui.theme.SpotifyCardGrey
import com.snitrix.snitify.ui.theme.SpotifyGreen
import com.snitrix.snitify.ui.theme.SpotifyTextSubdued
import com.snitrix.snitify.ui.theme.TextPrimary
import com.snitrix.snitify.ui.theme.TextSecondary
import com.snitrix.snitify.ui.component.player.PlayerOptionsMenuBottomSheet
import com.snitrix.snitify.ui.viewmodel.MusicViewModel

enum class SearchScreenMode {
    GLOBAL,
    ADD_TO_PLAYLIST
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun SearchScreen(
    viewModel: MusicViewModel,
    mode: SearchScreenMode,
    playlistId: Long?,
    onDismiss: () -> Unit,
    onOpenProfile: () -> Unit = {},
    modifier: Modifier = Modifier,
    isPlayerOpen: Boolean = false
) {
    val context = LocalContext.current
    val searchQuery by viewModel.searchQuery.collectAsState()
    val searchSuggestions by viewModel.searchSuggestions.collectAsState()
    val searchResults by viewModel.searchResults.collectAsState()
    val searchHistory by viewModel.searchHistory.collectAsState()
    val isSearching by viewModel.isSearching.collectAsState()
    val currentTrack by viewModel.currentTrack.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()
    val userPlaylists by viewModel.playlists.collectAsState()
    val focusManager = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }

    var selectedSongForBottomSheet by remember { mutableStateOf<Song?>(null) }
    var songToDeleteDownload by remember { mutableStateOf<Song?>(null) }
    var showAddToPlaylistModalForSong by remember { mutableStateOf<Song?>(null) }
    val downloadStatusMap by viewModel.downloadStatusFlow.collectAsState()
    val downloadedTracks by viewModel.downloadedTracks.collectAsState()

    var textFieldValue by remember {
        mutableStateOf(TextFieldValue(text = searchQuery, selection = TextRange(searchQuery.length)))
    }

    LaunchedEffect(searchQuery) {
        if (searchQuery != textFieldValue.text) {
            textFieldValue = TextFieldValue(text = searchQuery, selection = TextRange(searchQuery.length))
        }
    }

    val keyboardController = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current

    BackHandler(enabled = !isPlayerOpen) {
        if (searchQuery.isNotEmpty() || searchResults.isNotEmpty()) {
            viewModel.setSearchQuery("")
            textFieldValue = TextFieldValue("")
            focusManager.clearFocus()
        } else {
            onDismiss()
        }
    }

    val appColors = com.snitrix.snitify.ui.theme.LocalAppThemeColors.current

    val topGradient = Brush.verticalGradient(
        colors = listOf(appColors.gradientTop, appColors.gradientMid, Color.Transparent),
        startY = 0f,
        endY = 300f
    )

    val onSearchTrigger = remember {
        { q: String ->
            if (q.isNotBlank()) {
                viewModel.performSearch(q)
                focusManager.clearFocus()
            }
        }
    }

    // State for long-press remove dialog
    var historyItemToRemove by remember { mutableStateOf<String?>(null) }
    val bottomSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(appColors.background)
    ) {
        // Gradient overlay
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.5f)
                .background(topGradient)
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            // ── Spotify Search Header ──
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (mode == SearchScreenMode.ADD_TO_PLAYLIST) {
                    IconButton(
                        onClick = {
                            if (searchQuery.isNotEmpty() || searchResults.isNotEmpty()) {
                                viewModel.setSearchQuery("")
                                textFieldValue = TextFieldValue("")
                                focusManager.clearFocus()
                            } else {
                                onDismiss()
                            }
                        },
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_back),
                            contentDescription = "Back",
                            tint = appColors.onBackground,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                } else {
                    com.snitrix.snitify.ui.component.ProfileAvatarButton(
                        onClick = onOpenProfile,
                        modifier = Modifier.size(34.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Text(
                    text = "Search",
                    color = appColors.onBackground,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = CircularSp
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {

                // Spotify Pill Search Box (Full Width)
                BasicTextField(
                    value = textFieldValue,
                    onValueChange = { newValue ->
                        textFieldValue = newValue
                        if (newValue.text != searchQuery) {
                            viewModel.setSearchQuery(newValue.text)
                        }
                    },
                    singleLine = true,
                    textStyle = TextStyle(
                        color = appColors.onBackground,
                        fontSize = 15.sp,
                        fontFamily = CircularSp,
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    cursorBrush = SolidColor(appColors.primaryAccent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onSearchTrigger(textFieldValue.text) }),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .focusRequester(focusRequester)
                        .clip(RoundedCornerShape(24.dp))
                        .background(if (appColors.isLight) appColors.surfaceLowest else Color(0xFF1E1E21))
                        .border(
                            1.dp,
                            if (appColors.isLight) appColors.divider else Color.White.copy(alpha = 0.10f),
                            RoundedCornerShape(24.dp)
                        ),
                    decorationBox = { innerTextField ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 14.dp)
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.encore_icon_search_24),
                                contentDescription = null,
                                tint = if (searchQuery.isNotEmpty()) appColors.onBackground else appColors.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Box(modifier = Modifier.weight(1f)) {
                                if (searchQuery.isEmpty()) {
                                    Text(
                                        text = if (mode == SearchScreenMode.ADD_TO_PLAYLIST)
                                            "Search Snitify to add..."
                                        else
                                            "What do you want to listen to?",
                                        color = appColors.onSurfaceVariant,
                                        fontSize = 15.sp,
                                        fontFamily = CircularSp
                                    )
                                }
                                innerTextField()
                            }
                            if (searchQuery.isNotEmpty()) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_close),
                                    contentDescription = "Clear",
                                    tint = appColors.onBackground,
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clickable {
                                            viewModel.setSearchQuery("")
                                            textFieldValue = TextFieldValue("")
                                        }
                                )
                            }
                        }
                    }
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // ── Body content ────────────────────────────────────────────────────
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 16.dp)
            ) {
                when {
                    isSearching -> {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = SpotifyGreen)
                        }
                    }

                    searchResults.isNotEmpty() -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(bottom = 140.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(searchResults, key = { it.id }) { song ->
                                val dlProgress = downloadStatusMap[song.id]
                                val isCurrentTrack = currentTrack?.id == song.id

                                SearchResultRow(
                                    song = song,
                                    isCurrentTrack = isCurrentTrack,
                                    isPlaying = isPlaying,
                                    dlProgress = dlProgress,
                                    appColors = appColors,
                                    onPlay = {
                                        if (isCurrentTrack) {
                                            viewModel.togglePlay()
                                        } else {
                                            val header = "PLAYING FROM SEARCH"
                                            val sourceTitle = if (searchQuery.isNotBlank()) "\"$searchQuery\"" else "Top Results"
                                            viewModel.playSongFromList(
                                                song,
                                                searchResults,
                                                sourceHeader = header,
                                                sourceTitle = sourceTitle
                                            )
                                        }
                                    },
                                    onCancelDownload = { viewModel.cancelDownload(song.id) },
                                    onOptionsClick = {
                                        selectedSongForBottomSheet = song
                                    }
                                )
                            }
                        }
                    }

                    searchSuggestions.isNotEmpty() -> {
                        LazyColumn(modifier = Modifier.fillMaxSize()) {
                            items(searchSuggestions) { suggestion ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            viewModel.performSearch(suggestion)
                                            focusManager.clearFocus()
                                        }
                                        .padding(vertical = 12.dp, horizontal = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        painter = painterResource(id = R.drawable.encore_icon_search_24),
                                        contentDescription = null,
                                        tint = SpotifyTextSubdued,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(14.dp))
                                    Text(
                                        text = suggestion,
                                        color = Color.White,
                                        fontSize = 15.sp,
                                        fontFamily = CircularSp
                                    )
                                }
                                HorizontalDivider(color = Color(0xFF282828), thickness = 0.5.dp)
                            }
                        }
                    }

                    searchQuery.isEmpty() -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(bottom = 140.dp)
                        ) {
                            // Recent search history if any
                            if (searchHistory.isNotEmpty()) {
                                item {
                                    Text(
                                        text = "Recent Searches",
                                        color = appColors.onBackground,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = CircularSp,
                                        modifier = Modifier.padding(top = 8.dp, bottom = 8.dp)
                                    )
                                }
                                items(searchHistory) { query ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .combinedClickable(
                                                onClick = {
                                                    viewModel.performSearch(query)
                                                    focusManager.clearFocus()
                                                },
                                                onLongClick = {
                                                    historyItemToRemove = query
                                                }
                                            )
                                            .padding(vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            painter = painterResource(id = R.drawable.history),
                                            contentDescription = null,
                                            tint = appColors.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(14.dp))
                                        Text(
                                            text = query,
                                            color = appColors.onBackground,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Medium,
                                            fontFamily = CircularSp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Icon(
                                            painter = painterResource(id = R.drawable.ic_close),
                                            contentDescription = "Remove",
                                            tint = appColors.onSurfaceVariant,
                                            modifier = Modifier
                                                .size(18.dp)
                                                .clickable { viewModel.removeSearchHistoryItem(query) }
                                        )
                                    }
                                }
                                item {
                                    Spacer(modifier = Modifier.height(16.dp))
                                }
                            }

                            // ── Browse All Section ──
                            item {
                                Text(
                                    text = "Browse all",
                                    color = appColors.onBackground,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = CircularSp,
                                    modifier = Modifier.padding(bottom = 12.dp)
                                )
                            }

                            val categories = listOf(
                                SpotifyBrowseCategory("Bollywood", Color(0xFF58B947), Color(0xFF014500), "Bollywood", BrowseIllustrationType.VINYL_RECORD),
                                SpotifyBrowseCategory("Punjabi", Color(0xFFFE6A28), Color(0xFF5B1C00), "Punjabi", BrowseIllustrationType.DISCO_STAR),
                                SpotifyBrowseCategory("Pop", Color(0xFFEEDBFF), Color(0xFF2A0054), "Pop", BrowseIllustrationType.HEADPHONES),
                                SpotifyBrowseCategory("Indie", Color(0xFFFFE241), Color(0xFF211B00), "Indian Indie", BrowseIllustrationType.GUITAR_PICK),
                                SpotifyBrowseCategory("Romantic", Color(0xFF4CA9FF), Color(0xFF003C67), "Romantic Songs", BrowseIllustrationType.HEART_NOTES),
                                SpotifyBrowseCategory("Party", Color(0xFFFE6A28), Color(0xFF5B1C00), "Party Dance", BrowseIllustrationType.SOUND_WAVES),
                                SpotifyBrowseCategory("Chill", Color(0xFFEEDBFF), Color(0xFF2A0054), "Lo-Fi Chill", BrowseIllustrationType.LOFI_MOON),
                                SpotifyBrowseCategory("Rock", Color(0xFF58B947), Color(0xFF014500), "Rock", BrowseIllustrationType.CASSETTE),
                                SpotifyBrowseCategory("Hip-Hop", Color(0xFFFFE241), Color(0xFF211B00), "Hip Hop", BrowseIllustrationType.MICROPHONE),
                                SpotifyBrowseCategory("Devotional", Color(0xFF4CA9FF), Color(0xFF003C67), "Bhakti", BrowseIllustrationType.LOTUS_BELL),
                                SpotifyBrowseCategory("Tamil", Color(0xFF58B947), Color(0xFF014500), "Tamil", BrowseIllustrationType.SYNTH_GRID),
                                SpotifyBrowseCategory("Telugu", Color(0xFFFE6A28), Color(0xFF5B1C00), "Telugu", BrowseIllustrationType.SUNBURST)
                            )

                            items(categories.chunked(2)) { rowCards ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    rowCards.forEach { card ->
                                        SpotifyBrowseCard(
                                            category = card,
                                            onClick = {
                                                viewModel.performSearch(card.query)
                                                focusManager.clearFocus()
                                            },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    if (rowCards.size == 1) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }

                    else -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(32.dp)
                            ) {
                                Text(
                                    text = "Couldn't find \"$searchQuery\"",
                                    color = Color.White,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = CircularSp,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "Try searching again using a different spelling or keyword.",
                                    color = SpotifyTextSubdued,
                                    fontSize = 13.sp,
                                    fontFamily = CircularSp,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }
        }

        // Song 3-Dot Options ModalBottomSheet (Authentic Spotify Encore Sheet)
        if (selectedSongForBottomSheet != null) {
            val targetSong = selectedSongForBottomSheet!!
            PlayerOptionsMenuBottomSheet(
                song = targetSong,
                viewModel = viewModel,
                onAddToPlaylist = {
                    val s = targetSong
                    selectedSongForBottomSheet = null
                    showAddToPlaylistModalForSong = s
                },
                onDismiss = { selectedSongForBottomSheet = null }
            )
        }


        // Add to Playlist Picker Dialog Modal
        if (showAddToPlaylistModalForSong != null) {
            val targetSong = showAddToPlaylistModalForSong!!
            com.snitrix.snitify.ui.component.playlist.SaveToPlaylistBottomSheet(
                song = targetSong,
                viewModel = viewModel,
                onDismiss = { showAddToPlaylistModalForSong = null }
            )
        }
    }

    // ── Long-press Remove Bottom Sheet ──────────────────────────────────────
    historyItemToRemove?.let { query ->
        ModalBottomSheet(
            onDismissRequest = { historyItemToRemove = null },
            sheetState = bottomSheetState,
            containerColor = Color(0xFF1A1A1A),
            scrimColor = Color.Black.copy(alpha = 0.5f),
            contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
            tonalElevation = 0.dp
        ) {
            com.snitrix.snitify.ui.component.TransparentSystemBarsForDialog()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 32.dp)
            ) {
                Text(
                    text = query,
                    color = TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Remove from search history",
                    color = TextSecondary,
                    fontSize = 13.sp
                )
                Spacer(modifier = Modifier.height(20.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = { historyItemToRemove = null }) {
                        Text("Cancel", color = TextSecondary, fontSize = 14.sp)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    TextButton(
                        onClick = {
                            viewModel.removeSearchHistoryItem(query)
                            historyItemToRemove = null
                        }
                    ) {
                        Text("Remove", color = Color(0xFFFF5252), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

// ── Search Result Row Matching Artist Screen UI ──────────────────────────────────────
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SearchResultRow(
    song: Song,
    isCurrentTrack: Boolean,
    isPlaying: Boolean,
    dlProgress: DownloadProgress?,
    appColors: com.snitrix.snitify.ui.theme.AppThemeColors,
    onPlay: () -> Unit,
    onCancelDownload: () -> Unit,
    onOptionsClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .combinedClickable(
                onClick = onPlay,
                onLongClick = onOptionsClick
            )
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Song Thumbnail (48dp x 48dp) with Interactive Play / Pause Badge Overlay
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(SpotifyCardGrey)
                .combinedClickable(
                    onClick = onPlay,
                    onLongClick = onOptionsClick
                ),
            contentAlignment = Alignment.Center
        ) {
            SpotifyAsyncImage(
                model = song.finalCover,
                contentDescription = song.title,
                contentScale = ContentScale.Crop,
                shape = RoundedCornerShape(4.dp),
                fallbackIconRes = R.drawable.encore_icon_track_24,
                modifier = Modifier.fillMaxSize()
            )

            if (dlProgress != null && (dlProgress.status == DownloadStatus.DOWNLOADING || dlProgress.status == DownloadStatus.PENDING)) {
                com.snitrix.snitify.ui.component.DownloadThumbnailOverlay(progressPercent = dlProgress.percent)
            } else if (isCurrentTrack) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(SpotifyBlack.copy(alpha = 0.5f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(
                            id = if (isPlaying) R.drawable.encore_icon_pause_24 else R.drawable.encore_icon_play_24
                        ),
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        tint = SpotifyGreen,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        // Song Details Title & Artist
        val rowColors = com.snitrix.snitify.ui.theme.LocalAppThemeColors.current
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.title,
                color = if (isCurrentTrack) rowColors.primaryAccent else rowColors.onBackground,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = CircularSp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            if (dlProgress != null && (dlProgress.status == DownloadStatus.DOWNLOADING || dlProgress.status == DownloadStatus.PENDING)) {
                Text(
                    text = "Downloading... ${dlProgress.percent}%",
                    color = rowColors.primaryAccent,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    fontFamily = CircularSp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            } else {
                Text(
                    text = song.artist,
                    color = rowColors.onSurfaceVariant,
                    fontSize = 13.sp,
                    fontFamily = CircularSp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (isCurrentTrack && (dlProgress == null || (dlProgress.status != DownloadStatus.DOWNLOADING && dlProgress.status != DownloadStatus.PENDING))) {
            RowVisualizer(isPlaying = isPlaying, color = rowColors.primaryAccent)
            Spacer(modifier = Modifier.width(8.dp))
        }

        // 3-Dot Options Button
        IconButton(onClick = onOptionsClick) {
            Icon(
                painter = painterResource(id = R.drawable.encore_icon_more_android_24),
                contentDescription = "Options",
                tint = rowColors.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

data class SpotifyBrowseCategory(
    val name: String,
    val color: Color,
    val contentColor: Color,
    val query: String,
    val illustration: BrowseIllustrationType
)

@Composable
fun SpotifyBrowseCard(
    category: SpotifyBrowseCategory,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .height(112.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(category.color)
            .clickable(onClick = onClick)
            .padding(14.dp)
    ) {
        Text(
            text = category.name,
            color = category.contentColor,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = CircularSp,
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth(0.68f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        BrowseCardIllustration(
            type = category.illustration,
            accentColor = category.contentColor,
            containerTint = category.color,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .offset(x = 8.dp, y = 8.dp)
                .rotate(12f)
        )
    }
}

