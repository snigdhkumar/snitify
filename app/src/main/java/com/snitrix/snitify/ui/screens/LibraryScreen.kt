package com.snitrix.snitify.ui.screens

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import kotlinx.coroutines.delay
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import com.snitrix.snitify.ui.component.TransparentDialogSystemBars
import com.snitrix.snitify.ui.theme.BackgroundBlack
import com.snitrix.snitify.ui.theme.DividerColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.snitrix.snitify.ui.component.SpotifyAsyncImage
import com.snitrix.snitify.R
import com.snitrix.snitify.data.db.Playlist
import com.snitrix.snitify.data.model.Song
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import com.snitrix.snitify.ui.theme.SpotifyBlack
import com.snitrix.snitify.ui.theme.SpotifyBorderGrey
import com.snitrix.snitify.ui.theme.SpotifyCardGrey
import com.snitrix.snitify.ui.theme.SpotifyDarkGrey
import com.snitrix.snitify.ui.theme.SpotifyGreen
import com.snitrix.snitify.ui.theme.SpotifyLikedPurpleBottom
import com.snitrix.snitify.ui.theme.SpotifyLikedPurpleTop
import com.snitrix.snitify.ui.theme.SpotifyLocalGoldBottom
import com.snitrix.snitify.ui.theme.SpotifyLocalGoldTop
import com.snitrix.snitify.ui.theme.SpotifyTextSubdued
import com.snitrix.snitify.ui.theme.AppDimens
import com.snitrix.snitify.ui.theme.GlassBorder
import com.snitrix.snitify.ui.theme.responsiveSheetContent
import com.snitrix.snitify.ui.theme.GlassSurface
import com.snitrix.snitify.ui.theme.TextPrimary
import com.snitrix.snitify.ui.theme.TextSecondary
import com.snitrix.snitify.ui.theme.LocalAppThemeColors
import com.snitrix.snitify.ui.viewmodel.MusicViewModel


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    viewModel: MusicViewModel,
    onOpenSearch: (Long) -> Unit,
    onOpenProfile: () -> Unit = {},
    modifier: Modifier = Modifier,
    isSearchActive: Boolean = false
) {
    val activeCategory by viewModel.activeLibraryCategory.collectAsState()
    val selectedPlaylist by viewModel.selectedPlaylist.collectAsState()
    val favorites by viewModel.favoriteTracks.collectAsState()
    val downloads by viewModel.downloadedTracks.collectAsState()
    val deviceSongs by viewModel.deviceSongs.collectAsState()
    val currentTrack by viewModel.currentTrack.collectAsState()

    BackHandler(enabled = (selectedPlaylist != null || activeCategory != null) && !isSearchActive) {
        if (selectedPlaylist != null) {
            viewModel.selectPlaylist(null)
            viewModel.refreshPlaylists()
        } else {
            viewModel.selectLibraryCategory(null)
        }
    }

    androidx.compose.animation.AnimatedContent(
        targetState = Pair(activeCategory, selectedPlaylist),
        transitionSpec = {
            val isTargetDeeper = (targetState.second != null && initialState.second == null) ||
                    (targetState.first != null && initialState.first == null)
            if (isTargetDeeper) {
                (androidx.compose.animation.slideInHorizontally(initialOffsetX = { it }) + androidx.compose.animation.fadeIn()) togetherWith
                        (androidx.compose.animation.slideOutHorizontally(targetOffsetX = { -it / 3 }) + androidx.compose.animation.fadeOut())
            } else {
                (androidx.compose.animation.slideInHorizontally(initialOffsetX = { -it / 3 }) + androidx.compose.animation.fadeIn()) togetherWith
                        (androidx.compose.animation.slideOutHorizontally(targetOffsetX = { it }) + androidx.compose.animation.fadeOut())
            }
        },
        label = "LibraryScreenTransition"
    ) { (cat, playlist) ->
        if (playlist != null) {
            PlaylistDetailsScreen(
                playlist = playlist,
                viewModel = viewModel,
                onBack = {
                    viewModel.selectPlaylist(null)
                    viewModel.refreshPlaylists()
                },
                onOpenSearch = onOpenSearch
            )
        } else if (cat == "favorites") {
            CategoryDetailsScreen(
                categoryType = CategoryType.FAVORITES,
                viewModel = viewModel,
                onBack = { viewModel.selectLibraryCategory(null) },
                onOpenSearch = onOpenSearch
            )
        } else if (cat == "downloads") {
            CategoryDetailsScreen(
                categoryType = CategoryType.DOWNLOADS,
                viewModel = viewModel,
                onBack = { viewModel.selectLibraryCategory(null) },
                onOpenSearch = onOpenSearch
            )
        } else if (cat == "playlists") {
            PlaylistsCategoryScreen(
                viewModel = viewModel,
                onPlaylistClick = { viewModel.selectPlaylist(it) },
                onBack = { viewModel.selectLibraryCategory(null) }
            )
        } else if (cat == "device_media") {
            CategoryDetailsScreen(
                categoryType = CategoryType.LOCAL_FILES,
                viewModel = viewModel,
                onBack = { viewModel.selectLibraryCategory(null) },
                onOpenSearch = onOpenSearch
            )
        } else {
            MainMetrolistMinimalLibraryView(
                viewModel = viewModel,
                activeCategory = activeCategory,
                onCategoryChange = { viewModel.selectLibraryCategory(it) },
                onPlaylistClick = { viewModel.selectPlaylist(it) },
                onOpenProfile = onOpenProfile,
                modifier = modifier
            )
        }
    }
}

private sealed class LibraryEntry {
    abstract val id: String
    abstract val title: String
    abstract val isPinned: Boolean

    data class LikedSongs(val count: Int, override val isPinned: Boolean) : LibraryEntry() {
        override val id = "library_liked_songs"
        override val title = "Liked Songs"
    }

    data class DownloadedSongs(val count: Int, override val isPinned: Boolean) : LibraryEntry() {
        override val id = "library_downloaded_songs"
        override val title = "Downloaded Songs"
    }

    data class DeviceMedia(val count: Int, override val isPinned: Boolean = true) : LibraryEntry() {
        override val id = "library_local_files"
        override val title = "Local files"
    }

    data class UserPlaylist(val playlist: Playlist, val songCount: Int, override val isPinned: Boolean) : LibraryEntry() {
        override val id = "library_pl_${playlist.id}"
        override val title = playlist.name
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun MainMetrolistMinimalLibraryView(
    viewModel: MusicViewModel,
    activeCategory: String?,
    onCategoryChange: (String?) -> Unit,
    onPlaylistClick: (Playlist) -> Unit,
    onOpenProfile: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val playlists by viewModel.playlists.collectAsState()
    val favorites by viewModel.favoriteTracks.collectAsState()
    val downloads by viewModel.downloadedTracks.collectAsState()
    val deviceSongs by viewModel.deviceSongs.collectAsState()
    val playlistUpdateTrigger by viewModel.playlistUpdateTrigger.collectAsState()
    val context = LocalContext.current

    val prefs = remember(context) { context.getSharedPreferences("snitify_library_prefs", android.content.Context.MODE_PRIVATE) }
    var sortOption by remember {
        mutableStateOf(prefs.getString("library_sort_option", "adding_time_new_old") ?: "adding_time_new_old")
    }
    var showSortDialog by remember { mutableStateOf(false) }
    var isGridView by remember {
        mutableStateOf(prefs.getBoolean("library_grid_view", false))
    }
    var isLikedSongsPinned by remember {
        mutableStateOf(prefs.getBoolean("pin_liked_songs", true))
    }
    var isDownloadsPinned by remember {
        mutableStateOf(prefs.getBoolean("pin_downloaded_songs", true))
    }
    var isDeviceMediaPinned by remember {
        mutableStateOf(prefs.getBoolean("pin_device_media", true))
    }
    var pinnedPlaylistIds by remember {
        mutableStateOf<Set<String>>(prefs.getStringSet("pinned_playlist_ids", emptySet()) ?: emptySet())
    }

    var selectedFilter by remember { mutableStateOf<String?>(null) } // "Playlists", "Artists", "Downloaded"
    var isSearchActive by remember { mutableStateOf(false) }
    var searchFilterText by remember { mutableStateOf("") }
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var selectedPlaylistForMenu by remember { mutableStateOf<Playlist?>(null) }
    var playlistToEdit by remember { mutableStateOf<Playlist?>(null) }
    var playlistToDelete by remember { mutableStateOf<Playlist?>(null) }

    var showLikedSongsMenu by remember { mutableStateOf(false) }
    var showDownloadsMenu by remember { mutableStateOf(false) }
    var showLocalFilesMenu by remember { mutableStateOf(false) }
    var showClearFavoritesDialog by remember { mutableStateOf(false) }
    var showDeleteDownloadsDialog by remember { mutableStateOf(false) }

    val keyboardController = LocalSoftwareKeyboardController.current
    val searchFocusRequester = remember { FocusRequester() }

    LaunchedEffect(isSearchActive) {
        if (isSearchActive) {
            delay(80)
            searchFocusRequester.requestFocus()
            keyboardController?.show()
        }
    }

    BackHandler(enabled = isSearchActive) {
        searchFilterText = ""
        isSearchActive = false
        keyboardController?.hide()
    }

    val uniqueArtists = remember(favorites, deviceSongs, sortOption) {
        val list = (favorites.map { it.artist } + deviceSongs.map { it.artist })
            .filter { it.isNotBlank() }
            .distinct()
        if (sortOption == "title_za") {
            list.sortedDescending()
        } else {
            list.sorted()
        }
    }

    val showLikedSongs = (selectedFilter == null || selectedFilter == "Playlists") &&
            (searchFilterText.isEmpty() || "liked songs".contains(searchFilterText, ignoreCase = true))

    val showDownloads = (selectedFilter == null || selectedFilter == "Downloaded") &&
            (searchFilterText.isEmpty() || "downloaded songs".contains(searchFilterText, ignoreCase = true))

    val showDeviceMedia = (selectedFilter == null || selectedFilter == "Playlists") &&
            (searchFilterText.isEmpty() || "local files".contains(searchFilterText, ignoreCase = true) || "device".contains(searchFilterText, ignoreCase = true))

    val showPlaylists = selectedFilter == null || selectedFilter == "Playlists" || selectedFilter == "Downloaded"

    val filteredPlaylists = remember(playlists, searchFilterText) {
        playlists.filter {
            searchFilterText.isEmpty() || it.name.contains(searchFilterText, ignoreCase = true)
        }
    }

    fun sortEntries(entries: List<LibraryEntry>, option: String): List<LibraryEntry> {
        return when (option) {
            "title_az" -> entries.sortedBy { it.title.dropWhile { c -> !c.isLetter() }.lowercase() }
            "title_za" -> entries.sortedByDescending { it.title.dropWhile { c -> !c.isLetter() }.lowercase() }
            "adding_time_old_new" -> {
                entries.sortedWith { a, b ->
                    val aId = when (a) {
                        is LibraryEntry.LikedSongs -> 1L
                        is LibraryEntry.DownloadedSongs -> 2L
                        is LibraryEntry.DeviceMedia -> 3L
                        is LibraryEntry.UserPlaylist -> a.playlist.id
                    }
                    val bId = when (b) {
                        is LibraryEntry.LikedSongs -> 1L
                        is LibraryEntry.DownloadedSongs -> 2L
                        is LibraryEntry.DeviceMedia -> 3L
                        is LibraryEntry.UserPlaylist -> b.playlist.id
                    }
                    aId.compareTo(bId)
                }
            }
            else -> { // adding_time_new_old
                entries.sortedWith { a, b ->
                    val aId = when (a) {
                        is LibraryEntry.LikedSongs -> Long.MAX_VALUE - 1
                        is LibraryEntry.DownloadedSongs -> Long.MAX_VALUE - 2
                        is LibraryEntry.DeviceMedia -> Long.MAX_VALUE - 3
                        is LibraryEntry.UserPlaylist -> a.playlist.id
                    }
                    val bId = when (b) {
                        is LibraryEntry.LikedSongs -> Long.MAX_VALUE - 1
                        is LibraryEntry.DownloadedSongs -> Long.MAX_VALUE - 2
                        is LibraryEntry.DeviceMedia -> Long.MAX_VALUE - 3
                        is LibraryEntry.UserPlaylist -> b.playlist.id
                    }
                    bId.compareTo(aId)
                }
            }
        }
    }

    val libraryEntries = remember(
        showLikedSongs, isLikedSongsPinned, favorites.size,
        showDownloads, isDownloadsPinned, downloads.size,
        showDeviceMedia, isDeviceMediaPinned, deviceSongs.size,
        showPlaylists, filteredPlaylists, pinnedPlaylistIds,
        sortOption
    ) {
        val pinned = mutableListOf<LibraryEntry>()
        val unpinned = mutableListOf<LibraryEntry>()

        if (showLikedSongs) {
            if (isLikedSongsPinned) pinned.add(LibraryEntry.LikedSongs(favorites.size, true))
            else unpinned.add(LibraryEntry.LikedSongs(favorites.size, false))
        }
        if (showDownloads) {
            if (isDownloadsPinned) pinned.add(LibraryEntry.DownloadedSongs(downloads.size, true))
            else unpinned.add(LibraryEntry.DownloadedSongs(downloads.size, false))
        }
        if (showDeviceMedia) {
            if (isDeviceMediaPinned) pinned.add(LibraryEntry.DeviceMedia(deviceSongs.size, true))
            else unpinned.add(LibraryEntry.DeviceMedia(deviceSongs.size, false))
        }
        if (showPlaylists) {
            filteredPlaylists.forEach { pl ->
                val count = com.snitrix.snitify.data.db.DatabaseManager.getPlaylistSongs(pl.id).size
                if (pinnedPlaylistIds.contains(pl.id.toString())) {
                    pinned.add(LibraryEntry.UserPlaylist(pl, count, true))
                } else {
                    unpinned.add(LibraryEntry.UserPlaylist(pl, count, false))
                }
            }
        }

        val sortedPinned = sortEntries(pinned, sortOption)
        val sortedUnpinned = sortEntries(unpinned, sortOption)

        sortedPinned + sortedUnpinned
    }

    val sortLabel = when (sortOption) {
        "adding_time_new_old" -> "Newest First"
        "adding_time_old_new" -> "Oldest First"
        "title_az" -> "Name A→Z"
        "title_za" -> "Name Z→A"
        else -> "Recents"
    }

    val appColors = LocalAppThemeColors.current
    val glassBtnBg = if (appColors.isLight) appColors.surface else Color.White.copy(alpha = 0.11f)
    val glassBtnBorder = if (appColors.isLight) appColors.divider else Color.White.copy(alpha = 0.08f)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(appColors.background)
    ) {
        // Consistent Top Ambient Glow matching Home & Search
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(320.dp)
                .background(
                    Brush.verticalGradient(
                        colors = if (appColors.isLight) {
                            listOf(appColors.surface, appColors.background)
                        } else {
                            listOf(
                                Color(0xFF5E5648).copy(alpha = 0.68f),
                                Color(0xFF2D2923).copy(alpha = 0.50f),
                                Color(0xFF181715).copy(alpha = 0.30f),
                                appColors.background
                            )
                        }
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(horizontal = 16.dp)
        ) {
            // ── Top Header with Liquid Glass Controls ─────────────────────────
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                com.snitrix.snitify.ui.component.ProfileAvatarButton(
                    onClick = onOpenProfile,
                    modifier = Modifier.size(36.dp)
                )

                Spacer(modifier = Modifier.width(12.dp))

                Text(
                    text = "Your Library",
                    color = appColors.onBackground,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Light,
                    letterSpacing = (-0.5).sp
                )

                Spacer(modifier = Modifier.weight(1f))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(glassBtnBg)
                            .border(1.dp, glassBtnBorder, CircleShape)
                            .clickable {
                                isSearchActive = !isSearchActive
                                if (!isSearchActive) {
                                    searchFilterText = ""
                                    keyboardController?.hide()
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.encore_icon_search_24),
                            contentDescription = "Search Library",
                            tint = appColors.onBackground,
                            modifier = Modifier.size(17.dp)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(glassBtnBg)
                            .border(1.dp, glassBtnBorder, CircleShape)
                            .clickable { showCreatePlaylistDialog = true },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.encore_icon_plus_24),
                            contentDescription = "Create Playlist",
                            tint = appColors.onBackground,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
            }

            // ── Expandable Liquid Glass Search Field ──────────────────────────
            androidx.compose.animation.AnimatedVisibility(visible = isSearchActive) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp)
                        .heightIn(min = AppDimens.LibrarySearchFieldMinHeight)
                        .clip(RoundedCornerShape(20.dp))
                        .background(if (appColors.isLight) appColors.surfaceLowest else Color.White.copy(alpha = 0.10f))
                        .border(
                            1.dp,
                            if (appColors.isLight) appColors.divider else Color.White.copy(alpha = 0.12f),
                            RoundedCornerShape(20.dp)
                        )
                        .padding(horizontal = 13.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.encore_icon_search_24),
                        contentDescription = null,
                        tint = appColors.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    BasicTextField(
                        value = searchFilterText,
                        onValueChange = { searchFilterText = it },
                        modifier = Modifier
                            .weight(1f)
                            .focusRequester(searchFocusRequester),
                        singleLine = true,
                        textStyle = androidx.compose.ui.text.TextStyle(color = appColors.onBackground, fontSize = 14.sp),
                        cursorBrush = SolidColor(appColors.primaryAccent),
                        decorationBox = { innerTextField ->
                            if (searchFilterText.isEmpty()) {
                                Text("Find in Your Library...", color = appColors.onSurfaceVariant, fontSize = 14.sp)
                            }
                            innerTextField()
                        }
                    )
                    if (searchFilterText.isNotEmpty()) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_close),
                            contentDescription = "Clear",
                            tint = appColors.onSurfaceVariant,
                            modifier = Modifier
                                .size(16.dp)
                                .clickable { searchFilterText = "" }
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Cancel",
                        color = appColors.onBackground,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.clickable {
                            searchFilterText = ""
                            isSearchActive = false
                            keyboardController?.hide()
                        }
                    )
                }
            }

            // ── Filter Chips Row ────────────────────────────────────────────
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (selectedFilter != null) {
                    Box(
                        modifier = Modifier
                            .heightIn(min = AppDimens.FilterChipMinHeight)
                            .clip(RoundedCornerShape(percent = 50))
                            .background(appColors.surface)
                            .clickable { selectedFilter = null }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_close),
                            contentDescription = "Clear filter",
                            tint = appColors.onBackground,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
                val filters = listOf("Playlists", "Artists", "Downloaded")
                filters.forEach { filter ->
                    val isSelected = selectedFilter == filter
                    val pillBg = when {
                        isSelected && appColors.isLight -> appColors.primaryAccent
                        isSelected -> Color.White
                        appColors.isLight -> appColors.surface
                        else -> Color.White.copy(alpha = 0.11f)
                    }
                    val pillTextColor = when {
                        isSelected && appColors.isLight -> Color.White
                        isSelected -> Color(0xFF121212)
                        else -> appColors.onBackground
                    }
                    Box(
                        modifier = Modifier
                            .heightIn(min = AppDimens.FilterChipMinHeight)
                            .clip(RoundedCornerShape(percent = 50))
                            .background(pillBg)
                            .then(
                                if (!isSelected) {
                                    Modifier.border(
                                        1.dp,
                                        if (appColors.isLight) appColors.divider else Color.White.copy(alpha = 0.08f),
                                        RoundedCornerShape(percent = 50)
                                    )
                                } else Modifier
                            )
                            .clickable {
                                selectedFilter = if (isSelected) null else filter
                            }
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = filter,
                            color = pillTextColor,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // ── Sort & Arrangement Row ───────────────────────────────────────
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .clickable { showSortDialog = true }
                        .padding(vertical = 4.dp, horizontal = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.encore_icon_sort_by_16),
                        contentDescription = "Sort",
                        tint = appColors.onBackground,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = sortLabel,
                        color = appColors.onBackground,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
                IconButton(
                    onClick = {
                        isGridView = !isGridView
                        prefs.edit().putBoolean("library_grid_view", isGridView).apply()
                    },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        painter = painterResource(
                            id = if (isGridView) R.drawable.encore_icon_list_view_16 else R.drawable.encore_icon_grid_view_16
                        ),
                        contentDescription = if (isGridView) "Show List view" else "Show Grid view",
                        tint = appColors.onBackground,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            // ── Library Content List or Grid ─────────────────────────────────
            if (selectedFilter == "Artists") {
                val filteredArtists = uniqueArtists.filter {
                    searchFilterText.isEmpty() || it.contains(searchFilterText, ignoreCase = true)
                }
                if (isGridView) {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = AppDimens.LibraryGridMinCellWidth),
                        modifier = Modifier
                            .fillMaxSize()
                            .weight(1f),
                        contentPadding = PaddingValues(bottom = 160.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        items(filteredArtists, key = { "artist_grid_" + it }) { artistName ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable { onCategoryChange("playlists") }
                                    .padding(4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(1f)
                                        .clip(CircleShape)
                                        .background(appColors.surface),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = artistName.take(1).uppercase(),
                                        color = appColors.onBackground,
                                        fontSize = 32.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = artistName,
                                    color = appColors.onBackground,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "Artist",
                                    color = appColors.onSurfaceVariant,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .weight(1f),
                        contentPadding = PaddingValues(bottom = 160.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(filteredArtists, key = { "artist_" + it }) { artistName ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onCategoryChange("playlists") }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clip(CircleShape)
                                        .background(appColors.surface),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = artistName.take(1).uppercase(),
                                        color = appColors.onBackground,
                                        fontSize = 22.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Spacer(modifier = Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = artistName,
                                        color = appColors.onBackground,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Artist",
                                        color = appColors.onSurfaceVariant,
                                        fontSize = 13.sp
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                if (isGridView) {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = AppDimens.LibraryGridMinCellWidth),
                        modifier = Modifier
                            .fillMaxSize()
                            .weight(1f),
                        contentPadding = PaddingValues(bottom = 160.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        items(libraryEntries, key = { "grid_" + it.id }) { entry ->
                            when (entry) {
                                is LibraryEntry.LikedSongs -> {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(6.dp))
                                            .combinedClickable(
                                                onClick = { onCategoryChange("favorites") },
                                                onLongClick = { showLikedSongsMenu = true }
                                            )
                                            .padding(4.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .aspectRatio(1f)
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(
                                                    Brush.linearGradient(
                                                        colors = listOf(SpotifyLikedPurpleTop, SpotifyLikedPurpleBottom)
                                                    )
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                painter = painterResource(id = R.drawable.encore_icon_heart_24),
                                                contentDescription = "Liked Songs",
                                                tint = Color.White,
                                                modifier = Modifier.size(42.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text = "Liked Songs",
                                            color = appColors.onBackground,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            if (entry.isPinned) {
                                                Icon(
                                                    painter = painterResource(id = R.drawable.encore_icon_pin_16),
                                                    contentDescription = "Pinned",
                                                    tint = appColors.primaryAccent,
                                                    modifier = Modifier.size(11.dp)
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                            }
                                            Text(
                                                text = "Playlist • ${entry.count} songs",
                                                color = appColors.onSurfaceVariant,
                                                fontSize = 12.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                                is LibraryEntry.DownloadedSongs -> {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(6.dp))
                                            .combinedClickable(
                                                onClick = { onCategoryChange("downloads") },
                                                onLongClick = { showDownloadsMenu = true }
                                            )
                                            .padding(4.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .aspectRatio(1f)
                                                .clip(RoundedCornerShape(18.dp))
                                                .background(
                                                    Brush.linearGradient(
                                                        colors = listOf(Color(0xFF1DB954), Color(0xFF0E6B33))
                                                    )
                                                )
                                                .border(1.dp, glassBtnBorder, RoundedCornerShape(18.dp)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                painter = painterResource(id = R.drawable.encore_icon_downloaded_24),
                                                contentDescription = "Downloaded Songs",
                                                tint = Color.White,
                                                modifier = Modifier.size(42.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text = "Downloaded Songs",
                                            color = appColors.onBackground,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            if (entry.isPinned) {
                                                Icon(
                                                    painter = painterResource(id = R.drawable.encore_icon_pin_16),
                                                    contentDescription = "Pinned",
                                                    tint = appColors.primaryAccent,
                                                    modifier = Modifier.size(11.dp)
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                            }
                                            Text(
                                                text = "Playlist • ${entry.count} songs",
                                                color = appColors.onSurfaceVariant,
                                                fontSize = 12.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                                is LibraryEntry.DeviceMedia -> {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(6.dp))
                                            .combinedClickable(
                                                onClick = { onCategoryChange("device_media") },
                                                onLongClick = { showLocalFilesMenu = true }
                                            )
                                            .padding(4.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .aspectRatio(1f)
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(
                                                    Brush.linearGradient(
                                                        colors = listOf(SpotifyLocalGoldTop, SpotifyLocalGoldBottom)
                                                    )
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                painter = painterResource(id = R.drawable.encore_icon_folder_24),
                                                contentDescription = "Local Files",
                                                tint = Color.White,
                                                modifier = Modifier.size(42.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text = "Local files",
                                            color = appColors.onBackground,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            if (entry.isPinned) {
                                                Icon(
                                                    painter = painterResource(id = R.drawable.encore_icon_pin_16),
                                                    contentDescription = "Pinned",
                                                    tint = appColors.primaryAccent,
                                                    modifier = Modifier.size(11.dp)
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                            }
                                            Text(
                                                text = "Playlist • ${entry.count} tracks",
                                                color = appColors.onSurfaceVariant,
                                                fontSize = 12.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                                is LibraryEntry.UserPlaylist -> {
                                    val pl = entry.playlist
                                    val plSongs = remember(pl.id, playlistUpdateTrigger) {
                                        com.snitrix.snitify.data.db.DatabaseManager.getPlaylistSongs(pl.id)
                                    }
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(6.dp))
                                            .combinedClickable(
                                                onClick = { onPlaylistClick(pl) },
                                                onLongClick = { selectedPlaylistForMenu = pl }
                                            )
                                            .padding(4.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .aspectRatio(1f)
                                                .clip(RoundedCornerShape(18.dp))
                                                .background(appColors.surface)
                                                .border(1.dp, glassBtnBorder, RoundedCornerShape(18.dp)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            com.snitrix.snitify.ui.component.PlaylistCollageCover(
                                                logoPath = pl.logoPath,
                                                songs = plSongs,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text = pl.name,
                                            color = appColors.onBackground,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            if (entry.isPinned) {
                                                Icon(
                                                    painter = painterResource(id = R.drawable.encore_icon_pin_16),
                                                    contentDescription = "Pinned",
                                                    tint = SpotifyGreen,
                                                    modifier = Modifier.size(11.dp)
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                            }
                                            Text(
                                                text = "Playlist • ${entry.songCount} songs",
                                                color = appColors.onSurfaceVariant,
                                                fontSize = 12.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .weight(1f),
                        contentPadding = PaddingValues(bottom = 160.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(libraryEntries, key = { it.id }) { entry ->
                            when (entry) {
                                is LibraryEntry.LikedSongs -> {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .combinedClickable(
                                                onClick = { onCategoryChange("favorites") },
                                                onLongClick = { showLikedSongsMenu = true }
                                            )
                                            .padding(vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(64.dp)
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(
                                                    Brush.linearGradient(
                                                        colors = listOf(SpotifyLikedPurpleTop, SpotifyLikedPurpleBottom)
                                                    )
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                painter = painterResource(id = R.drawable.encore_icon_heart_24),
                                                contentDescription = "Liked Songs",
                                                tint = Color.White,
                                                modifier = Modifier.size(26.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(14.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Liked Songs",
                                                color = appColors.onBackground,
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                if (entry.isPinned) {
                                                    Icon(
                                                        painter = painterResource(id = R.drawable.encore_icon_pin_16),
                                                        contentDescription = "Pinned",
                                                        tint = appColors.primaryAccent,
                                                        modifier = Modifier.size(12.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                }
                                                Text(
                                                    text = "Playlist • ${entry.count} songs",
                                                    color = appColors.onSurfaceVariant,
                                                    fontSize = 13.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        IconButton(onClick = { showLikedSongsMenu = true }) {
                                            Icon(
                                                painter = painterResource(id = R.drawable.encore_icon_more_android_24),
                                                contentDescription = "Options",
                                                tint = appColors.onSurfaceVariant,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }
                                is LibraryEntry.DownloadedSongs -> {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .combinedClickable(
                                                onClick = { onCategoryChange("downloads") },
                                                onLongClick = { showDownloadsMenu = true }
                                            )
                                            .padding(vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(64.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(
                                                    Brush.linearGradient(
                                                        colors = listOf(Color(0xFF1DB954), Color(0xFF0E6B33))
                                                    )
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                painter = painterResource(id = R.drawable.encore_icon_downloaded_24),
                                                contentDescription = "Downloaded",
                                                tint = Color.White,
                                                modifier = Modifier.size(26.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(14.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Downloaded Songs",
                                                color = appColors.onBackground,
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                if (entry.isPinned) {
                                                    Icon(
                                                        painter = painterResource(id = R.drawable.encore_icon_pin_16),
                                                        contentDescription = "Pinned",
                                                        tint = appColors.primaryAccent,
                                                        modifier = Modifier.size(12.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                }
                                                Text(
                                                    text = "Playlist • ${entry.count} songs",
                                                    color = appColors.onSurfaceVariant,
                                                    fontSize = 13.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        IconButton(onClick = { showDownloadsMenu = true }) {
                                            Icon(
                                                painter = painterResource(id = R.drawable.encore_icon_more_android_24),
                                                contentDescription = "Options",
                                                tint = appColors.onSurfaceVariant,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }
                                is LibraryEntry.DeviceMedia -> {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .combinedClickable(
                                                onClick = { onCategoryChange("device_media") },
                                                onLongClick = { showLocalFilesMenu = true }
                                            )
                                            .padding(vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(64.dp)
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(
                                                    Brush.linearGradient(
                                                        colors = listOf(SpotifyLocalGoldTop, SpotifyLocalGoldBottom)
                                                    )
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                painter = painterResource(id = R.drawable.encore_icon_folder_24),
                                                contentDescription = "Local Files",
                                                tint = Color.White,
                                                modifier = Modifier.size(28.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(14.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Local files",
                                                color = appColors.onBackground,
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                if (entry.isPinned) {
                                                    Icon(
                                                        painter = painterResource(id = R.drawable.encore_icon_pin_16),
                                                        contentDescription = "Pinned",
                                                        tint = appColors.primaryAccent,
                                                        modifier = Modifier.size(12.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                }
                                                Text(
                                                    text = "Playlist • ${entry.count} tracks",
                                                    color = appColors.onSurfaceVariant,
                                                    fontSize = 13.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        IconButton(onClick = { showLocalFilesMenu = true }) {
                                            Icon(
                                                painter = painterResource(id = R.drawable.encore_icon_more_android_24),
                                                contentDescription = "Options",
                                                tint = appColors.onSurfaceVariant,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }
                                is LibraryEntry.UserPlaylist -> {
                                    val pl = entry.playlist
                                    val plSongs = remember(pl.id, playlistUpdateTrigger) {
                                        com.snitrix.snitify.data.db.DatabaseManager.getPlaylistSongs(pl.id)
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .combinedClickable(
                                                onClick = { onPlaylistClick(pl) },
                                                onLongClick = { selectedPlaylistForMenu = pl }
                                            )
                                            .padding(vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(64.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(appColors.surface),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            com.snitrix.snitify.ui.component.PlaylistCollageCover(
                                                logoPath = pl.logoPath,
                                                songs = plSongs,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(14.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = pl.name,
                                                color = appColors.onBackground,
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                if (entry.isPinned) {
                                                    Icon(
                                                        painter = painterResource(id = R.drawable.encore_icon_pin_16),
                                                        contentDescription = "Pinned",
                                                        tint = appColors.primaryAccent,
                                                        modifier = Modifier.size(12.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                }
                                                Text(
                                                    text = "Playlist • ${entry.songCount} songs",
                                                    color = appColors.onSurfaceVariant,
                                                    fontSize = 13.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        IconButton(onClick = { selectedPlaylistForMenu = pl }) {
                                            Icon(
                                                painter = painterResource(id = R.drawable.encore_icon_more_android_24),
                                                contentDescription = "Options",
                                                tint = appColors.onSurfaceVariant,
                                                modifier = Modifier.size(20.dp)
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

        // ── Create Playlist Sheet ──────────────────────────────────────────
        if (showCreatePlaylistDialog) {
            com.snitrix.snitify.ui.component.EditPlaylistBottomSheet(
                isCreateMode = true,
                onSave = { name, logoPath ->
                    val success = viewModel.createPlaylist(name, logoPath)
                    if (success) {
                        showCreatePlaylistDialog = false
                    } else {
                        Toast.makeText(context, "A playlist named '$name' already exists!", Toast.LENGTH_SHORT).show()
                    }
                },
                onDismiss = { showCreatePlaylistDialog = false }
            )
        }

        // ── Playlist Options Bottom Sheet on Long Press or 3-Dots ─────────
        if (selectedPlaylistForMenu != null) {
            val currentPl = selectedPlaylistForMenu!!
            val isPinned = pinnedPlaylistIds.contains(currentPl.id.toString())
            val sheetSongs = remember(currentPl.id) {
                com.snitrix.snitify.data.db.DatabaseManager.getPlaylistSongs(currentPl.id)
            }
            ModalBottomSheet(
                onDismissRequest = { selectedPlaylistForMenu = null },
                containerColor = if (appColors.isLight) appColors.surfaceLowest else Color(0xFF1E1E1E),
                scrimColor = Color.Black.copy(alpha = 0.5f),
                contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
                dragHandle = {
                    Box(
                        modifier = Modifier
                            .padding(vertical = 10.dp)
                            .width(36.dp)
                            .height(4.dp)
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            com.snitrix.snitify.ui.component.PlaylistCollageCover(
                                songs = sheetSongs,
                                logoPath = currentPl.logoPath,
                                modifier = Modifier.clip(RoundedCornerShape(4.dp))
                            )
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = currentPl.name,
                                color = appColors.onBackground,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Playlist • ${sheetSongs.size} songs",
                                color = appColors.onSurfaceVariant,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    HorizontalDivider(color = appColors.divider, thickness = 0.5.dp)
                    Spacer(modifier = Modifier.height(8.dp))

                    // Option 1: Share
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                selectedPlaylistForMenu = null
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, currentPl.name)
                                    putExtra(Intent.EXTRA_TEXT, "Listen to ${currentPl.name} on Snitify")
                                }
                                context.startActivity(Intent.createChooser(shareIntent, "Share ${currentPl.name}"))
                            }
                            .padding(vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.encore_icon_share_android_24),
                            contentDescription = "Share",
                            tint = appColors.onBackground,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(18.dp))
                        Text(
                            text = "Share",
                            color = appColors.onBackground,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    // Option 2: Pin / Unpin playlist
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                val updated = pinnedPlaylistIds.toMutableSet()
                                if (isPinned) {
                                    updated.remove(currentPl.id.toString())
                                    Toast.makeText(context, "Unpinned from Your Library", Toast.LENGTH_SHORT).show()
                                } else {
                                    updated.add(currentPl.id.toString())
                                    Toast.makeText(context, "Pinned to Your Library", Toast.LENGTH_SHORT).show()
                                }
                                pinnedPlaylistIds = updated
                                prefs.edit().putStringSet("pinned_playlist_ids", updated).apply()
                                selectedPlaylistForMenu = null
                            }
                            .padding(vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            painter = painterResource(
                                id = if (isPinned) R.drawable.encore_icon_pin_active_24 else R.drawable.encore_icon_pin_24
                            ),
                            contentDescription = if (isPinned) "Unpin playlist" else "Pin playlist",
                            tint = appColors.onBackground,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(18.dp))
                        Text(
                            text = if (isPinned) "Unpin playlist" else "Pin playlist",
                            color = appColors.onBackground,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    // Option 3: Edit playlist
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                playlistToEdit = currentPl
                                selectedPlaylistForMenu = null
                            }
                            .padding(vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.encore_icon_edit_24),
                            contentDescription = "Edit playlist",
                            tint = appColors.onBackground,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(18.dp))
                        Text(
                            text = "Edit playlist",
                            color = appColors.onBackground,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    // Option 4: Delete playlist
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                playlistToDelete = currentPl
                                selectedPlaylistForMenu = null
                            }
                            .padding(vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_delete),
                            contentDescription = "Delete playlist",
                            tint = appColors.onBackground,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(18.dp))
                        Text(
                            text = "Delete playlist",
                            color = appColors.onBackground,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }

        // ── Liked Songs Options Bottom Sheet ───────────────────────────────
        if (showLikedSongsMenu) {
            ModalBottomSheet(
                onDismissRequest = { showLikedSongsMenu = false },
                containerColor = if (appColors.isLight) appColors.surfaceLowest else Color(0xFF1E1E1E),
                scrimColor = Color.Black.copy(alpha = 0.5f),
                contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
                dragHandle = {
                    Box(
                        modifier = Modifier
                            .padding(vertical = 10.dp)
                            .width(36.dp)
                            .height(4.dp)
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(SpotifyLikedPurpleTop, SpotifyLikedPurpleBottom)
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.encore_icon_heart_24),
                                contentDescription = "Liked Songs",
                                tint = Color.White,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Liked Songs",
                                color = appColors.onBackground,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Playlist • ${favorites.size} songs",
                                color = appColors.onSurfaceVariant,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    HorizontalDivider(color = appColors.divider, thickness = 0.5.dp)
                    Spacer(modifier = Modifier.height(8.dp))

                    // Option 1: Share
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                showLikedSongsMenu = false
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, "Liked Songs")
                                    putExtra(Intent.EXTRA_TEXT, "Listen to my Liked Songs on Snitify")
                                }
                                context.startActivity(Intent.createChooser(shareIntent, "Share Liked Songs"))
                            }
                            .padding(vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.encore_icon_share_android_24),
                            contentDescription = "Share",
                            tint = appColors.onBackground,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(18.dp))
                        Text(
                            text = "Share",
                            color = appColors.onBackground,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    // Option 2: Pin / Unpin playlist
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                isLikedSongsPinned = !isLikedSongsPinned
                                prefs.edit().putBoolean("pin_liked_songs", isLikedSongsPinned).apply()
                                showLikedSongsMenu = false
                                Toast.makeText(
                                    context,
                                    if (isLikedSongsPinned) "Pinned to Your Library" else "Unpinned from Your Library",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                            .padding(vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            painter = painterResource(
                                id = if (isLikedSongsPinned) R.drawable.encore_icon_pin_active_24 else R.drawable.encore_icon_pin_24
                            ),
                            contentDescription = if (isLikedSongsPinned) "Unpin playlist" else "Pin playlist",
                            tint = appColors.onBackground,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(18.dp))
                        Text(
                            text = if (isLikedSongsPinned) "Unpin playlist" else "Pin playlist",
                            color = appColors.onBackground,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    // Option 3: Clear all Favorites
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                showLikedSongsMenu = false
                                showClearFavoritesDialog = true
                            }
                            .padding(vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.encore_icon_clear_24),
                            contentDescription = "Clear all Favorites",
                            tint = appColors.onBackground,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(18.dp))
                        Text(
                            text = "Clear all Favorites",
                            color = appColors.onBackground,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }

        // ── Downloaded Songs Options Bottom Sheet ──────────────────────────
        if (showDownloadsMenu) {
            ModalBottomSheet(
                onDismissRequest = { showDownloadsMenu = false },
                containerColor = if (appColors.isLight) appColors.surfaceLowest else Color(0xFF1E1E1E),
                scrimColor = Color.Black.copy(alpha = 0.5f),
                contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
                dragHandle = {
                    Box(
                        modifier = Modifier
                            .padding(vertical = 10.dp)
                            .width(36.dp)
                            .height(4.dp)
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(SpotifyCardGrey),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.encore_icon_downloaded_24),
                                contentDescription = "Downloaded Songs",
                                tint = SpotifyGreen,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Downloaded Songs",
                                color = appColors.onBackground,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Playlist • ${downloads.size} songs",
                                color = appColors.onSurfaceVariant,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    HorizontalDivider(color = appColors.divider, thickness = 0.5.dp)
                    Spacer(modifier = Modifier.height(8.dp))

                    // Option 1: Share
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                showDownloadsMenu = false
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, "Downloaded Songs")
                                    putExtra(Intent.EXTRA_TEXT, "Listen to my Downloaded Songs on Snitify")
                                }
                                context.startActivity(Intent.createChooser(shareIntent, "Share Downloaded Songs"))
                            }
                            .padding(vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.encore_icon_share_android_24),
                            contentDescription = "Share",
                            tint = appColors.onBackground,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(18.dp))
                        Text(
                            text = "Share",
                            color = appColors.onBackground,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    // Option 2: Pin / Unpin playlist
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                isDownloadsPinned = !isDownloadsPinned
                                prefs.edit().putBoolean("pin_downloaded_songs", isDownloadsPinned).apply()
                                showDownloadsMenu = false
                                Toast.makeText(
                                    context,
                                    if (isDownloadsPinned) "Pinned to Your Library" else "Unpinned from Your Library",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                            .padding(vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            painter = painterResource(
                                id = if (isDownloadsPinned) R.drawable.encore_icon_pin_active_24 else R.drawable.encore_icon_pin_24
                            ),
                            contentDescription = if (isDownloadsPinned) "Unpin playlist" else "Pin playlist",
                            tint = appColors.onBackground,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(18.dp))
                        Text(
                            text = if (isDownloadsPinned) "Unpin playlist" else "Pin playlist",
                            color = appColors.onBackground,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    // Option 3: Delete all downloads
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                showDownloadsMenu = false
                                showDeleteDownloadsDialog = true
                            }
                            .padding(vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_delete),
                            contentDescription = "Delete all downloads",
                            tint = appColors.onBackground,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(18.dp))
                        Text(
                            text = "Delete all downloads",
                            color = appColors.onBackground,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }

        // ── Local Files Options Bottom Sheet ───────────────────────────────
        if (showLocalFilesMenu) {
            ModalBottomSheet(
                onDismissRequest = { showLocalFilesMenu = false },
                containerColor = if (appColors.isLight) appColors.surfaceLowest else Color(0xFF1E1E1E),
                scrimColor = Color.Black.copy(alpha = 0.5f),
                contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
                dragHandle = {
                    Box(
                        modifier = Modifier
                            .padding(vertical = 10.dp)
                            .width(36.dp)
                            .height(4.dp)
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(SpotifyCardGrey),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.encore_icon_folder_24),
                                contentDescription = "Local Files",
                                tint = SpotifyGreen,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Local files",
                                color = appColors.onBackground,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Playlist • ${deviceSongs.size} tracks",
                                color = appColors.onSurfaceVariant,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    HorizontalDivider(color = appColors.divider, thickness = 0.5.dp)
                    Spacer(modifier = Modifier.height(8.dp))

                    // Option 1: Share
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                showLocalFilesMenu = false
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, "Local files")
                                    putExtra(Intent.EXTRA_TEXT, "Listen to Local files on Snitify")
                                }
                                context.startActivity(Intent.createChooser(shareIntent, "Share Local files"))
                            }
                            .padding(vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.encore_icon_share_android_24),
                            contentDescription = "Share",
                            tint = appColors.onBackground,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(18.dp))
                        Text(
                            text = "Share",
                            color = appColors.onBackground,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    // Option 2: Pin / Unpin playlist
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                isDeviceMediaPinned = !isDeviceMediaPinned
                                prefs.edit().putBoolean("pin_device_media", isDeviceMediaPinned).apply()
                                showLocalFilesMenu = false
                                Toast.makeText(
                                    context,
                                    if (isDeviceMediaPinned) "Pinned to Your Library" else "Unpinned from Your Library",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                            .padding(vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            painter = painterResource(
                                id = if (isDeviceMediaPinned) R.drawable.encore_icon_pin_active_24 else R.drawable.encore_icon_pin_24
                            ),
                            contentDescription = if (isDeviceMediaPinned) "Unpin playlist" else "Pin playlist",
                            tint = appColors.onBackground,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(18.dp))
                        Text(
                            text = if (isDeviceMediaPinned) "Unpin playlist" else "Pin playlist",
                            color = appColors.onBackground,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }

        // ── Sort Order Sheet ───────────────────────────────────────────────
        if (showSortDialog) {
            com.snitrix.snitify.ui.component.SortByBottomSheet(
                selectedKey = sortOption,
                onOptionSelected = { newSort ->
                    sortOption = newSort
                    prefs.edit().putString("library_sort_option", newSort).apply()
                    showSortDialog = false
                },
                onDismiss = { showSortDialog = false }
            )
        }

        // ── Clear Favorites Confirmation Dialog ────────────────────────────
        if (showClearFavoritesDialog) {
            AlertDialog(
                onDismissRequest = { showClearFavoritesDialog = false },
                containerColor = if (appColors.isLight) appColors.surfaceLowest else appColors.surfaceLow,
                title = { Text("Clear Favorites", color = appColors.onBackground, fontWeight = FontWeight.Bold) },
                text = { Text("Are you sure you want to clear all Favorites? This action cannot be undone.", color = appColors.onSurfaceVariant) },
                confirmButton = {
                    Button(
                        onClick = {
                            showClearFavoritesDialog = false
                            favorites.forEach { viewModel.toggleLike(it) }
                            Toast.makeText(context, "Cleared Favorites", Toast.LENGTH_SHORT).show()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = appColors.primaryAccent)
                    ) {
                        Text("Clear All", color = if (appColors.isLight) Color.White else SpotifyBlack, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    Button(
                        onClick = { showClearFavoritesDialog = false },
                        colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent)
                    ) {
                        Text("Cancel", color = appColors.onSurfaceVariant)
                    }
                }
            )
        }

        // ── Delete All Downloads Confirmation Dialog ───────────────────────
        if (showDeleteDownloadsDialog) {
            AlertDialog(
                onDismissRequest = { showDeleteDownloadsDialog = false },
                containerColor = if (appColors.isLight) appColors.surfaceLowest else appColors.surfaceLow,
                title = { Text("Delete All Downloads", color = appColors.onBackground, fontWeight = FontWeight.Bold) },
                text = { Text("Are you sure you want to delete all downloaded tracks?", color = appColors.onSurfaceVariant) },
                confirmButton = {
                    Button(
                        onClick = {
                            showDeleteDownloadsDialog = false
                            downloads.forEach { viewModel.deleteDownloadedTrack(it.id) }
                            Toast.makeText(context, "Deleted all downloads", Toast.LENGTH_SHORT).show()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = appColors.primaryAccent)
                    ) {
                        Text("Delete All", color = if (appColors.isLight) Color.White else SpotifyBlack, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    Button(
                        onClick = { showDeleteDownloadsDialog = false },
                        colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent)
                    ) {
                        Text("Cancel", color = appColors.onSurfaceVariant)
                    }
                }
            )
        }

        // ── Edit Playlist Info Sheet ───────────────────────────────────────
        if (playlistToEdit != null) {
            val targetPl = playlistToEdit!!
            com.snitrix.snitify.ui.component.EditPlaylistBottomSheet(
                playlist = targetPl,
                onSave = { newName, newLogoPath ->
                    if (newName.isNotBlank()) {
                        com.snitrix.snitify.data.db.DatabaseManager.updatePlaylist(targetPl.id, newName, newLogoPath)
                        viewModel.refreshPlaylists()
                        Toast.makeText(context, "Playlist updated", Toast.LENGTH_SHORT).show()
                    }
                },
                onDeletePlaylist = {
                    playlistToDelete = targetPl
                },
                onDismiss = { playlistToEdit = null }
            )
        }

        // ── Delete Playlist Confirmation Dialog ────────────────────────────
        if (playlistToDelete != null) {
            val pl = playlistToDelete!!
            AlertDialog(
                onDismissRequest = { playlistToDelete = null },
                containerColor = if (appColors.isLight) appColors.surfaceLowest else Color(0xFF1E1E1E),
                title = { Text("Delete Playlist", color = appColors.onBackground, fontWeight = FontWeight.Bold) },
                text = { Text("Are you sure you want to delete '${pl.name}'? This action cannot be undone.", color = appColors.onSurfaceVariant) },
                confirmButton = {
                    Button(
                        onClick = {
                            viewModel.deletePlaylist(pl.id)
                            playlistToDelete = null
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = SpotifyGreen)
                    ) {
                        Text("Delete", color = SpotifyBlack, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    Button(
                        onClick = { playlistToDelete = null },
                        colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent)
                    ) {
                        Text("Cancel", color = appColors.onSurfaceVariant)
                    }
                }
            )
        }
    }
}

// Dedicated Playlists Category Screen with "+" FAB Button
@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun PlaylistsCategoryScreen(
    viewModel: MusicViewModel,
    onPlaylistClick: (Playlist) -> Unit,
    onBack: () -> Unit
) {
    val playlists by viewModel.playlists.collectAsState()
    val context = androidx.compose.ui.platform.LocalContext.current
    val appColors = LocalAppThemeColors.current
    var showCreateDialog by remember { mutableStateOf(false) }

    var selectedPlaylistForMenu by remember { mutableStateOf<Playlist?>(null) }
    var playlistToEdit by remember { mutableStateOf<Playlist?>(null) }
    var playlistToDelete by remember { mutableStateOf<Playlist?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(appColors.background)
            .statusBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp)
        ) {
            // Header Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = AppDimens.TopBarMinHeight),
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
                    text = "Playlists",
                    color = TextPrimary,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            if (playlists.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No playlists created yet. Tap '+' to create one!",
                        color = TextSecondary,
                        fontSize = 14.sp
                    )
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = AppDimens.LibraryGridMinCellWidth),
                    modifier = Modifier
                        .fillMaxSize()
                        .weight(1f),
                    contentPadding = PaddingValues(bottom = 160.dp, top = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    items(playlists, key = { "pl_cat_" + it.id }) { pl ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .combinedClickable(
                                    onClick = { onPlaylistClick(pl) },
                                    onLongClick = { selectedPlaylistForMenu = pl }
                                )
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(140.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(GlassSurface)
                                    .border(1.dp, GlassBorder, RoundedCornerShape(16.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                val plSongs = remember(pl.id, pl) { com.snitrix.snitify.data.db.DatabaseManager.getPlaylistSongs(pl.id) }
                                com.snitrix.snitify.ui.component.PlaylistCollageCover(
                                    logoPath = pl.logoPath,
                                    songs = plSongs,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = pl.name,
                                color = TextPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        val currentTrack by viewModel.currentTrack.collectAsState()

        // Floating Action Button anchored on PlaylistsScreen
        FloatingActionButton(
            onClick = { showCreateDialog = true },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 20.dp, bottom = if (currentTrack != null) 160.dp else 96.dp)
                .size(56.dp),
            shape = CircleShape,
            containerColor = appColors.primaryAccent,
            contentColor = Color.White
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_plus),
                contentDescription = "Create Playlist",
                modifier = Modifier.size(24.dp)
            )
        }

        // Selection Menu BottomSheet on Long Press
        if (selectedPlaylistForMenu != null) {
            val currentPl = selectedPlaylistForMenu!!
            val sheetSongs = remember(currentPl.id) {
                com.snitrix.snitify.data.db.DatabaseManager.getPlaylistSongs(currentPl.id)
            }
            ModalBottomSheet(
                onDismissRequest = { selectedPlaylistForMenu = null },
                containerColor = if (appColors.isLight) appColors.surfaceLowest else Color(0xFF1E1E1E),
                scrimColor = Color.Black.copy(alpha = 0.5f),
                contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
                dragHandle = {
                    Box(
                        modifier = Modifier
                            .padding(vertical = 10.dp)
                            .width(36.dp)
                            .height(4.dp)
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
                    // Header Row: Playlist collage cover + Name & Song count
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(RoundedCornerShape(10.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            com.snitrix.snitify.ui.component.PlaylistCollageCover(
                                songs = sheetSongs,
                                logoPath = currentPl.logoPath,
                                modifier = Modifier.clip(RoundedCornerShape(10.dp))
                            )
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = currentPl.name,
                                color = TextPrimary,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "${sheetSongs.size} songs",
                                color = TextSecondary,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    HorizontalDivider(color = DividerColor, thickness = 0.5.dp)
                    Spacer(modifier = Modifier.height(8.dp))

                    // Button 1: Edit playlist
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                playlistToEdit = currentPl
                                selectedPlaylistForMenu = null
                            }
                            .padding(vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.encore_icon_edit_24),
                            contentDescription = "Edit playlist",
                            tint = TextPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(18.dp))
                        Text(
                            text = "Edit playlist",
                            color = TextPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    // Button 2: Delete playlist
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                playlistToDelete = currentPl
                                selectedPlaylistForMenu = null
                            }
                            .padding(vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_delete),
                            contentDescription = "Delete playlist",
                            tint = TextPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(18.dp))
                        Text(
                            text = "Delete playlist",
                            color = TextPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }

        // Edit Playlist Info Sheet (Matching Screenshot 1)
        if (playlistToEdit != null) {
            val targetPl = playlistToEdit!!
            com.snitrix.snitify.ui.component.EditPlaylistBottomSheet(
                playlist = targetPl,
                onSave = { newName, newLogoPath ->
                    if (newName.isNotBlank()) {
                        com.snitrix.snitify.data.db.DatabaseManager.updatePlaylist(targetPl.id, newName, newLogoPath)
                        viewModel.refreshPlaylists()
                        Toast.makeText(context, "Playlist updated", Toast.LENGTH_SHORT).show()
                    }
                },
                onDeletePlaylist = {
                    playlistToDelete = targetPl
                },
                onDismiss = { playlistToEdit = null }
            )
        }

        // Delete Confirmation Dialog
        if (playlistToDelete != null) {
            val pl = playlistToDelete!!
            AlertDialog(
                onDismissRequest = { playlistToDelete = null },
                containerColor = if (appColors.isLight) appColors.surfaceLowest else Color(0xFF1E1E1E),
                title = { Text("Delete Playlist", color = TextPrimary, fontWeight = FontWeight.Bold) },
                text = { Text("Are you sure you want to delete '${pl.name}'? This action cannot be undone.", color = TextSecondary) },
                confirmButton = {
                    Button(
                        onClick = {
                            viewModel.deletePlaylist(pl.id)
                            playlistToDelete = null
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = SpotifyGreen)
                    ) {
                        Text("Delete", color = SpotifyBlack, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    Button(
                        onClick = { playlistToDelete = null },
                        colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent)
                    ) {
                        Text("Cancel", color = TextSecondary)
                    }
                }
            )
        }

        if (showCreateDialog) {
            com.snitrix.snitify.ui.component.EditPlaylistBottomSheet(
                isCreateMode = true,
                onSave = { name, logoPath ->
                    val success = viewModel.createPlaylist(name, logoPath)
                    if (success) {
                        showCreateDialog = false
                    } else {
                        Toast.makeText(context, "A playlist named '$name' already exists!", Toast.LENGTH_SHORT).show()
                    }
                },
                onDismiss = { showCreateDialog = false }
            )
        }
    }
}


