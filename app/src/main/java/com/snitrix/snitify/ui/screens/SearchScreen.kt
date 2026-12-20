package com.snitrix.snitify.ui.screens

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.PlayArrow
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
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
import com.snitrix.snitify.ui.theme.AppDimens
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
import com.metrolist.innertube.models.AlbumItem
import com.metrolist.innertube.models.ArtistItem
import com.metrolist.innertube.models.EpisodeItem
import com.metrolist.innertube.models.PlaylistItem
import com.metrolist.innertube.models.PodcastItem
import com.metrolist.innertube.models.SongItem
import com.metrolist.innertube.models.YTItem
import com.snitrix.snitify.data.repository.SearchFilterType
import com.snitrix.snitify.data.repository.toSnitifySong
import com.snitrix.snitify.ui.component.playlist.PlayPauseLoadingIcon
import com.snitrix.snitify.ui.component.player.PlayerOptionsMenuBottomSheet
import com.snitrix.snitify.ui.viewmodel.MusicViewModel
import com.snitrix.snitify.utils.toHighResThumbnail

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
    onNavigateToArtist: (String) -> Unit = {},
    onNavigateToAlbum: (String) -> Unit = {},
    onNavigateToPlaylist: (String) -> Unit = {},
    onNavigateToPodcast: (String) -> Unit = {},
    onOpenMoodRadio: () -> Unit = {},
    onOpenPodcastsHome: () -> Unit = {},
    modifier: Modifier = Modifier,
    isPlayerOpen: Boolean = false
) {
    val context = LocalContext.current
    val searchQuery by viewModel.searchQuery.collectAsState()
    val searchSuggestions by viewModel.searchSuggestions.collectAsState()
    val searchResults by viewModel.searchResults.collectAsState()
    val searchSummary by viewModel.searchSummary.collectAsState()
    val perFilterResults by viewModel.perFilterResults.collectAsState()
    val loadingFilters by viewModel.loadingFilters.collectAsState()
    val hasSubmittedSearch by viewModel.hasSubmittedSearch.collectAsState()
    val searchFilter by viewModel.searchFilter.collectAsState()
    val searchHistory by viewModel.searchHistory.collectAsState()
    val isSearching by viewModel.isSearching.collectAsState()
    val currentTrack by viewModel.currentTrack.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()
    val isTrackLoading by viewModel.isTrackLoading.collectAsState()
    val playbackSourceInfo by viewModel.playbackSourceInfo.collectAsState()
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

    var showVoiceSearchOverlay by remember { mutableStateOf(false) }

    LaunchedEffect(showVoiceSearchOverlay) {
        viewModel.setVoiceSearchOpen(showVoiceSearchOverlay)
    }
    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose {
            viewModel.setVoiceSearchOpen(false)
        }
    }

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
        // Gradient overlay matching Home & Library
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(320.dp)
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
                        .heightIn(min = AppDimens.SearchPillMinHeight)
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
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.encore_icon_search_24),
                                contentDescription = null,
                                tint = if (searchQuery.isNotEmpty()) appColors.onBackground else appColors.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Box(modifier = Modifier.weight(1f)) {
                                if (textFieldValue.text.isEmpty()) {
                                    Text(
                                        text = if (mode == SearchScreenMode.ADD_TO_PLAYLIST)
                                            "Search Snitify to add..."
                                        else
                                            "What do you want to listen to?",
                                        color = appColors.onSurfaceVariant,
                                        fontSize = 15.sp,
                                        fontFamily = CircularSp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                innerTextField()
                            }
                            if (textFieldValue.text.isNotEmpty()) {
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
                            } else if (mode == SearchScreenMode.GLOBAL) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .background(appColors.primaryAccent.copy(alpha = 0.14f))
                                        .clickable {
                                            focusManager.clearFocus()
                                            keyboardController?.hide()
                                            showVoiceSearchOverlay = true
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        painter = painterResource(id = R.drawable.ic_mic),
                                        contentDescription = "Voice search",
                                        tint = appColors.primaryAccent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                )
            }

            val pagerScope = rememberCoroutineScope()
            val filterRowState = rememberLazyListState()
            val filterPagerState = rememberPagerState(
                initialPage = SearchFilterType.entries.indexOf(searchFilter).coerceAtLeast(0),
                pageCount = { SearchFilterType.entries.size }
            )
            LaunchedEffect(filterPagerState.currentPage, hasSubmittedSearch) {
                val pageIdx = filterPagerState.currentPage
                val targetFilter = SearchFilterType.entries[pageIdx]
                if (hasSubmittedSearch && mode == SearchScreenMode.GLOBAL && searchQuery.isNotEmpty()) {
                    filterRowState.animateScrollToItem(pageIdx)
                    viewModel.ensureFilterLoaded(targetFilter)
                }
            }
            LaunchedEffect(filterPagerState.settledPage) {
                val targetFilter = SearchFilterType.entries[filterPagerState.settledPage]
                if (searchFilter != targetFilter && hasSubmittedSearch && mode == SearchScreenMode.GLOBAL) {
                    viewModel.setSearchFilter(targetFilter)
                }
            }
            LaunchedEffect(searchFilter, hasSubmittedSearch) {
                val targetIdx = SearchFilterType.entries.indexOf(searchFilter).coerceAtLeast(0)
                if (filterPagerState.currentPage != targetIdx) {
                    if (!hasSubmittedSearch) {
                        filterPagerState.scrollToPage(targetIdx)
                        filterRowState.scrollToItem(targetIdx)
                    } else {
                        filterPagerState.animateScrollToPage(targetIdx)
                    }
                }
            }

            if (mode == SearchScreenMode.GLOBAL && hasSubmittedSearch && searchQuery.isNotEmpty()) {
                LazyRow(
                    state = filterRowState,
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(SearchFilterType.entries) { idx, filter ->
                        val isSelected = filterPagerState.currentPage == idx
                        val chipBg by animateColorAsState(
                            targetValue = if (isSelected) appColors.primaryAccent
                            else if (appColors.isLight) appColors.surface else Color(0xFF1E1E21),
                            animationSpec = tween(220),
                            label = "filter_chip_bg"
                        )
                        val chipText by animateColorAsState(
                            targetValue = if (isSelected) {
                                if (appColors.isLight) Color.White else Color(0xFF0B0B0B)
                            } else appColors.onBackground,
                            animationSpec = tween(220),
                            label = "filter_chip_text"
                        )
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(chipBg)
                                .border(
                                    1.dp,
                                    if (isSelected) appColors.primaryAccent else appColors.divider,
                                    CircleShape
                                )
                                .clickable {
                                    viewModel.setSearchFilter(filter)
                                    pagerScope.launch { filterPagerState.animateScrollToPage(idx) }
                                }
                                .padding(horizontal = 14.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = filter.label,
                                color = chipText,
                                fontSize = 13.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                fontFamily = CircularSp
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // ── Body content (edge-to-edge so HorizontalPager never clips at 16dp) ──
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                val showPagedGlobalResults = mode == SearchScreenMode.GLOBAL &&
                    hasSubmittedSearch &&
                    searchQuery.isNotEmpty()

                val navigateTopResult: (YTItem) -> Unit = { item ->
                    when (item) {
                        is ArtistItem -> onNavigateToArtist(item.id)
                        is AlbumItem -> onNavigateToAlbum(item.id)
                        is PodcastItem -> onNavigateToPodcast(item.id)
                        is PlaylistItem -> onNavigateToPlaylist(item.id)
                        is SongItem -> {
                            val albumId = item.album?.id
                            val artistId = item.artists.firstOrNull()?.id
                            when {
                                !albumId.isNullOrBlank() -> onNavigateToAlbum(albumId)
                                !artistId.isNullOrBlank() -> onNavigateToArtist(artistId)
                                else -> selectedSongForBottomSheet = item.toSnitifySong()
                            }
                        }
                        is EpisodeItem -> {
                            val podcastId = item.podcast?.id
                            if (!podcastId.isNullOrBlank()) onNavigateToPodcast(podcastId)
                            else selectedSongForBottomSheet = item.toSnitifySong()
                        }
                    }
                }

                val playTopResult: (YTItem) -> Unit = { item ->
                    when (item) {
                        is SongItem -> {
                            val song = item.toSnitifySong()
                            if (currentTrack?.id == song.id) viewModel.togglePlay()
                            else viewModel.playSongFromList(
                                song,
                                searchResults.ifEmpty { listOf(song) },
                                sourceHeader = "PLAYING FROM SEARCH",
                                sourceTitle = "\"$searchQuery\""
                            )
                        }
                        is EpisodeItem -> {
                            val ep = item.toSnitifySong()
                            if (currentTrack?.id == ep.id) viewModel.togglePlay()
                            else viewModel.playSong(ep, sourceHeader = "PLAYING PODCAST", sourceTitle = ep.album)
                        }
                        is AlbumItem -> {
                            if (currentTrack != null && playbackSourceInfo.title.equals(item.title, ignoreCase = true)) {
                                viewModel.togglePlay()
                            } else {
                                viewModel.playAlbumById(item.id, item.title)
                            }
                        }
                        is PlaylistItem -> {
                            if (currentTrack != null && playbackSourceInfo.title.equals(item.title, ignoreCase = true)) {
                                viewModel.togglePlay()
                            } else {
                                viewModel.playRemotePlaylistById(item.id, item.title)
                            }
                        }
                        is ArtistItem -> {
                            if (currentTrack != null && playbackSourceInfo.title.equals(item.title, ignoreCase = true)) {
                                viewModel.togglePlay()
                            } else {
                                viewModel.playArtistById(item.id, item.title)
                            }
                        }
                        is PodcastItem -> {
                            if (currentTrack != null && playbackSourceInfo.title.equals(item.title, ignoreCase = true)) {
                                viewModel.togglePlay()
                            } else {
                                viewModel.playPodcastById(item.id, item.title)
                            }
                        }
                    }
                }

                val playYTItem: (YTItem) -> Unit = { item ->
                    when (item) {
                        is SongItem -> {
                            val song = item.toSnitifySong()
                            if (currentTrack?.id == song.id) viewModel.togglePlay()
                            else viewModel.playSongFromList(
                                song,
                                searchResults.ifEmpty { listOf(song) },
                                sourceHeader = "PLAYING FROM SEARCH",
                                sourceTitle = "\"$searchQuery\""
                            )
                        }
                        is EpisodeItem -> {
                            val ep = item.toSnitifySong()
                            if (currentTrack?.id == ep.id) viewModel.togglePlay()
                            else viewModel.playSong(ep, sourceHeader = "PLAYING PODCAST", sourceTitle = ep.album)
                        }
                        is ArtistItem -> onNavigateToArtist(item.id)
                        is AlbumItem -> onNavigateToAlbum(item.id)
                        is PodcastItem -> onNavigateToPodcast(item.id)
                        is PlaylistItem -> onNavigateToPlaylist(item.id)
                    }
                }

                val uiPhaseKey = when {
                    showPagedGlobalResults -> "RESULTS"
                    isSearching -> "LOADING"
                    searchResults.isNotEmpty() -> "ADD_TO_PLAYLIST_RESULTS"
                    searchSuggestions.isNotEmpty() -> "SUGGESTIONS"
                    else -> "EXPLORE"
                }

                AnimatedContent(
                    targetState = uiPhaseKey,
                    transitionSpec = {
                        fadeIn(tween(180)) togetherWith fadeOut(tween(140))
                    },
                    label = "search_phase_transition"
                ) { phase ->
                when (phase) {
                    "RESULTS" -> {
                        HorizontalPager(
                            state = filterPagerState,
                            beyondViewportPageCount = 1,
                            modifier = Modifier.fillMaxSize()
                        ) { pageIdx ->
                            val pageFilter = SearchFilterType.entries[pageIdx]
                            val isPageLoading = loadingFilters.contains(pageFilter)
                            when (pageFilter) {
                                SearchFilterType.ALL -> {
                                    val summaryPage = searchSummary
                                    if (isPageLoading && summaryPage == null) {
                                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                            CircularProgressIndicator(color = appColors.primaryAccent)
                                        }
                                    } else if (summaryPage != null) {
                                        val summaries = summaryPage.summaries
                                        val explicitTopIdx = summaries.indexOfFirst {
                                            it.title.contains("top result", ignoreCase = true)
                                        }
                                        val topResultCards: List<YTItem>
                                        val remainingSummaries: List<Pair<String, List<YTItem>>>
                                        if (explicitTopIdx >= 0) {
                                            topResultCards = summaries[explicitTopIdx].items
                                            remainingSummaries = summaries.mapIndexedNotNull { idx, s ->
                                                if (idx == explicitTopIdx || s.items.isEmpty()) null else s.title to s.items
                                            }
                                        } else {
                                            val firstItem = summaries.firstOrNull()?.items?.firstOrNull()
                                            topResultCards = if (firstItem != null) listOf(firstItem) else emptyList()
                                            remainingSummaries = summaries.mapIndexedNotNull { idx, s ->
                                                val items = if (idx == 0 && firstItem != null) s.items.drop(1) else s.items
                                                if (items.isEmpty()) null else s.title to items
                                            }
                                        }

                                        LazyColumn(
                                            modifier = Modifier.fillMaxSize(),
                                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 140.dp),
                                            verticalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            if (topResultCards.isNotEmpty()) {
                                                item(key = "top_result_header") {
                                                    Text(
                                                        text = "Top result",
                                                        color = appColors.onBackground,
                                                        fontSize = 17.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        fontFamily = CircularSp,
                                                        modifier = Modifier.padding(top = 4.dp)
                                                    )
                                                }
                                                itemsIndexed(topResultCards, key = { idx, item -> "top_card_${idx}_${item.id}" }) { _, topItem ->
                                                    val topSong = when (topItem) {
                                                        is SongItem -> topItem.toSnitifySong()
                                                        is EpisodeItem -> topItem.toSnitifySong()
                                                        else -> null
                                                    }
                                                    val isActive = if (topSong != null) {
                                                        currentTrack?.id == topSong.id
                                                    } else {
                                                        currentTrack != null && playbackSourceInfo.title.equals(topItem.title, ignoreCase = true)
                                                    }
                                                    SearchTopResultCard(
                                                        item = topItem,
                                                        isCurrentTrack = isActive,
                                                        isPlaying = isActive && isPlaying,
                                                        isLoading = isActive && isTrackLoading,
                                                        appColors = appColors,
                                                        onClick = { navigateTopResult(topItem) },
                                                        onPlay = { playTopResult(topItem) },
                                                        onOptionsClick = topSong?.let { s -> { selectedSongForBottomSheet = s } }
                                                    )
                                                }
                                            }

                                            remainingSummaries.forEachIndexed { summaryIdx, (secTitle, secItems) ->
                                                item(key = "sec_hdr_${summaryIdx}_${secTitle}") {
                                                    Text(
                                                        text = secTitle.ifBlank { "Results" },
                                                        color = appColors.onBackground,
                                                        fontSize = 16.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        fontFamily = CircularSp,
                                                        modifier = Modifier.padding(top = 8.dp)
                                                    )
                                                }
                                                itemsIndexed(secItems, key = { idx, item -> "sum_${summaryIdx}_${idx}_${item.id}" }) { _, item ->
                                                    if (item is SongItem || item is EpisodeItem) {
                                                        val song = if (item is SongItem) item.toSnitifySong() else (item as EpisodeItem).toSnitifySong()
                                                        val dlProgress = downloadStatusMap[song.id]
                                                        val isCurrentTrack = currentTrack?.id == song.id
                                                        SearchResultRow(
                                                            song = song,
                                                            isCurrentTrack = isCurrentTrack,
                                                            isPlaying = isPlaying,
                                                            dlProgress = dlProgress,
                                                            appColors = appColors,
                                                            onPlay = { playYTItem(item) },
                                                            onCancelDownload = { viewModel.cancelDownload(song.id) },
                                                            onOptionsClick = { selectedSongForBottomSheet = song }
                                                        )
                                                    } else {
                                                        SearchYTItemRow(
                                                            item = item,
                                                            appColors = appColors,
                                                            onClick = { playYTItem(item) }
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    } else {
                                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                            Text("No results found", color = appColors.onSurfaceVariant, fontFamily = CircularSp)
                                        }
                                    }
                                }
                                SearchFilterType.SONGS -> {
                                    if (isPageLoading && searchResults.isEmpty()) {
                                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                            CircularProgressIndicator(color = appColors.primaryAccent)
                                        }
                                    } else if (searchResults.isNotEmpty()) {
                                        LazyColumn(
                                            modifier = Modifier.fillMaxSize(),
                                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 140.dp),
                                            verticalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            items(searchResults, key = { "song_page_${it.id}" }) { song ->
                                                val dlProgress = downloadStatusMap[song.id]
                                                val isCurrentTrack = currentTrack?.id == song.id
                                                SearchResultRow(
                                                    song = song,
                                                    isCurrentTrack = isCurrentTrack,
                                                    isPlaying = isPlaying,
                                                    dlProgress = dlProgress,
                                                    appColors = appColors,
                                                    onPlay = {
                                                        if (isCurrentTrack) viewModel.togglePlay()
                                                        else viewModel.playSongFromList(
                                                            song,
                                                            searchResults,
                                                            sourceHeader = "PLAYING FROM SEARCH",
                                                            sourceTitle = "\"$searchQuery\""
                                                        )
                                                    },
                                                    onCancelDownload = { viewModel.cancelDownload(song.id) },
                                                    onOptionsClick = { selectedSongForBottomSheet = song }
                                                )
                                            }
                                        }
                                    } else {
                                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                            Text("No songs found", color = appColors.onSurfaceVariant, fontFamily = CircularSp)
                                        }
                                    }
                                }
                                else -> {
                                    val itemsForTab = perFilterResults[pageFilter].orEmpty()
                                    if (isPageLoading && itemsForTab.isEmpty()) {
                                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                            CircularProgressIndicator(color = appColors.primaryAccent)
                                        }
                                    } else if (itemsForTab.isNotEmpty()) {
                                        LazyColumn(
                                            modifier = Modifier.fillMaxSize(),
                                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 140.dp),
                                            verticalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            items(itemsForTab, key = { "${pageFilter.name}_${it::class.simpleName}_${it.id}" }) { item ->
                                                if (item is SongItem || item is EpisodeItem) {
                                                    val song = if (item is SongItem) item.toSnitifySong() else (item as EpisodeItem).toSnitifySong()
                                                    val dlProgress = downloadStatusMap[song.id]
                                                    val isCurrentTrack = currentTrack?.id == song.id
                                                    SearchResultRow(
                                                        song = song,
                                                        isCurrentTrack = isCurrentTrack,
                                                        isPlaying = isPlaying,
                                                        dlProgress = dlProgress,
                                                        appColors = appColors,
                                                        onPlay = { playYTItem(item) },
                                                        onCancelDownload = { viewModel.cancelDownload(song.id) },
                                                        onOptionsClick = { selectedSongForBottomSheet = song }
                                                    )
                                                } else {
                                                    SearchYTItemRow(
                                                        item = item,
                                                        appColors = appColors,
                                                        onClick = { playYTItem(item) }
                                                    )
                                                }
                                            }
                                        }
                                    } else {
                                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                            Text("No ${pageFilter.label.lowercase()} found", color = appColors.onSurfaceVariant, fontFamily = CircularSp)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    "LOADING" -> {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = appColors.primaryAccent)
                        }
                    }

                    "ADD_TO_PLAYLIST_RESULTS" -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 140.dp),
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

                    "SUGGESTIONS" -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 140.dp)
                        ) {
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
                                        tint = appColors.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(14.dp))
                                    Text(
                                        text = suggestion,
                                        color = appColors.onBackground,
                                        fontSize = 15.sp,
                                        fontFamily = CircularSp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Icon(
                                        painter = painterResource(id = R.drawable.encore_icon_arrow_left_24),
                                        contentDescription = "Fill suggestion",
                                        tint = appColors.onSurfaceVariant,
                                        modifier = Modifier
                                            .size(20.dp)
                                            .rotate(45f)
                                            .clickable {
                                                textFieldValue = TextFieldValue(
                                                    text = suggestion,
                                                    selection = TextRange(suggestion.length)
                                                )
                                                viewModel.setSearchQuery(suggestion)
                                            }
                                    )
                                }
                                HorizontalDivider(color = appColors.divider, thickness = 0.5.dp)
                            }
                        }
                    }

                    "EXPLORE" -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 140.dp)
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
                                items(searchHistory.take(5)) { query ->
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
                                            painter = painterResource(id = R.drawable.encore_icon_arrow_left_24),
                                            contentDescription = "Fill search query",
                                            tint = appColors.onSurfaceVariant,
                                            modifier = Modifier
                                                .size(20.dp)
                                                .rotate(45f)
                                                .clickable {
                                                    textFieldValue = TextFieldValue(
                                                        text = query,
                                                        selection = TextRange(query.length)
                                                    )
                                                    viewModel.setSearchQuery(query)
                                                }
                                        )
                                    }
                                }
                                item {
                                    Spacer(modifier = Modifier.height(16.dp))
                                }
                            }

                            // Quick Discovery Shortcuts (Mood Radio & Podcasts)
                            if (mode == SearchScreenMode.GLOBAL) {
                                item {
                                    Text(
                                        text = "Explore your vibe",
                                        color = appColors.onBackground,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = CircularSp,
                                        modifier = Modifier.padding(top = 6.dp, bottom = 10.dp)
                                    )
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(bottom = 14.dp),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(16.dp))
                                                .background(
                                                    Brush.linearGradient(
                                                        listOf(Color(0xFF7B1F2A), Color(0xFF145338))
                                                    )
                                                )
                                                .clickable { onOpenMoodRadio() }
                                                .padding(horizontal = 14.dp, vertical = 14.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                painter = painterResource(id = R.drawable.encore_icon_track_24),
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = "Mood Radio",
                                                color = Color.White,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Bold,
                                                fontFamily = CircularSp
                                            )
                                        }
                                        Row(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(16.dp))
                                                .background(
                                                    Brush.linearGradient(
                                                        listOf(Color(0xFF5C4B39), Color(0xFF2A2118))
                                                    )
                                                )
                                                .clickable { onOpenPodcastsHome() }
                                                .padding(horizontal = 14.dp, vertical = 14.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                painter = painterResource(id = R.drawable.encore_icon_volume_24),
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = "Podcasts",
                                                color = Color.White,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Bold,
                                                fontFamily = CircularSp
                                            )
                                        }
                                    }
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
        }

        if (showVoiceSearchOverlay) {
            com.snitrix.snitify.ui.component.VoiceSearchOverlay(
                onResult = { spokenQuery ->
                    showVoiceSearchOverlay = false
                    textFieldValue = TextFieldValue(spokenQuery, TextRange(spokenQuery.length))
                    viewModel.performVoiceOrSongSearch(spokenQuery)
                    focusManager.clearFocus()
                },
                onDismiss = { showVoiceSearchOverlay = false }
            )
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

    // ── Long-press Remove Centered Dialog ───────────────────────────────────
    historyItemToRemove?.let { query ->
        AlertDialog(
            onDismissRequest = { historyItemToRemove = null },
            containerColor = if (appColors.isLight) appColors.surfaceLowest else Color(0xFF1E1E1E),
            shape = RoundedCornerShape(20.dp),
            title = {
                Text(
                    text = query,
                    color = appColors.onBackground,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = CircularSp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            },
            text = {
                Text(
                    text = "Remove from search history?",
                    color = appColors.onSurfaceVariant,
                    fontSize = 14.sp,
                    fontFamily = CircularSp
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.removeSearchHistoryItem(query)
                        historyItemToRemove = null
                    }
                ) {
                    Text(
                        text = "Remove",
                        color = Color(0xFFFF5252),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = CircularSp
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { historyItemToRemove = null }) {
                    Text(
                        text = "Cancel",
                        color = appColors.onSurfaceVariant,
                        fontSize = 14.sp,
                        fontFamily = CircularSp
                    )
                }
            }
        )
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
            .heightIn(min = 112.dp)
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

@Composable
private fun SearchTopResultCard(
    item: YTItem,
    isCurrentTrack: Boolean,
    isPlaying: Boolean,
    isLoading: Boolean,
    appColors: com.snitrix.snitify.ui.theme.AppThemeColors,
    onClick: () -> Unit,
    onPlay: () -> Unit,
    onOptionsClick: (() -> Unit)? = null
) {
    val isArtist = item is ArtistItem
    val typeLabel = when (item) {
        is ArtistItem -> "Artist"
        is AlbumItem -> "Album"
        is PodcastItem -> "Podcast"
        is PlaylistItem -> "Playlist"
        is EpisodeItem -> "Episode"
        is SongItem -> "Song"
        else -> ""
    }
    val subtitle = when (item) {
        is SongItem -> item.artists.joinToString(", ") { it.name }
        is EpisodeItem -> item.author?.name ?: item.podcast?.name.orEmpty()
        is AlbumItem -> item.artists?.joinToString(", ") { it.name }.orEmpty()
        is PodcastItem -> item.author?.name.orEmpty()
        is PlaylistItem -> item.author?.name.orEmpty()
        else -> ""
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(
                if (isCurrentTrack) appColors.primaryAccent.copy(alpha = if (appColors.isLight) 0.12f else 0.16f)
                else if (appColors.isLight) appColors.surface else Color(0xFF1A1A1D)
            )
            .border(
                1.dp,
                if (isCurrentTrack) appColors.primaryAccent else appColors.divider,
                RoundedCornerShape(18.dp)
            )
            .clickable { onClick() }
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SpotifyAsyncImage(
            model = item.thumbnail?.toHighResThumbnail(540),
            contentDescription = item.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(68.dp)
                .clip(if (isArtist) CircleShape else RoundedCornerShape(12.dp))
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.title,
                color = if (isCurrentTrack) appColors.primaryAccent else appColors.onBackground,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = CircularSp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(4.dp))
            val subText = if (isCurrentTrack) {
                val status = when {
                    isLoading -> "Loading..."
                    isPlaying -> "Now Playing"
                    else -> "Paused"
                }
                listOfNotNull(status, subtitle.takeIf { it.isNotBlank() }).joinToString(" · ")
            } else {
                listOfNotNull(typeLabel.takeIf { it.isNotBlank() }, subtitle.takeIf { it.isNotBlank() }).joinToString(" · ")
            }
            Text(
                text = subText,
                color = if (isCurrentTrack) appColors.primaryAccent else appColors.onSurfaceVariant,
                fontSize = 13.sp,
                fontFamily = CircularSp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (isCurrentTrack) {
            RowVisualizer(isPlaying = isPlaying, color = appColors.primaryAccent)
            Spacer(modifier = Modifier.width(6.dp))
        }
        if (onOptionsClick != null) {
            Icon(
                painter = painterResource(id = R.drawable.encore_icon_more_android_24),
                contentDescription = "Options",
                tint = appColors.onSurfaceVariant,
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .clickable { onOptionsClick() }
                    .padding(7.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
        }
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(appColors.primaryAccent)
                .clickable { onPlay() },
            contentAlignment = Alignment.Center
        ) {
            PlayPauseLoadingIcon(
                isPlaying = isCurrentTrack && isPlaying,
                isLoading = isLoading,
                tint = if (appColors.isLight) Color.White else Color(0xFF0B0B0B),
                iconSize = 20.dp,
                spinnerSize = 32.dp,
                strokeWidth = 2.dp
            )
        }
    }
}

@Composable
private fun SearchYTItemRow(
    item: YTItem,
    appColors: com.snitrix.snitify.ui.theme.AppThemeColors,
    onClick: () -> Unit
) {
    val isArtist = item is ArtistItem
    val subtitle = when (item) {
        is ArtistItem -> "Artist"
        is AlbumItem -> listOfNotNull("Album", item.year?.toString(), item.artists?.joinToString(", ") { it.name }).joinToString(" · ")
        is PodcastItem -> listOfNotNull("Podcast", item.author?.name).joinToString(" · ")
        is PlaylistItem -> listOfNotNull("Playlist", item.author?.name).joinToString(" · ")
        is SongItem -> item.artists.joinToString(", ") { it.name }
        else -> ""
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { onClick() }
            .padding(vertical = 6.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SpotifyAsyncImage(
            model = item.thumbnail?.toHighResThumbnail(540),
            contentDescription = item.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(52.dp)
                .clip(if (isArtist) CircleShape else RoundedCornerShape(8.dp))
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.title,
                color = appColors.onBackground,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                fontFamily = CircularSp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    color = appColors.onSurfaceVariant,
                    fontSize = 12.sp,
                    fontFamily = CircularSp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}


