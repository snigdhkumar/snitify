package com.snitrix.snitify.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.snitrix.snitify.ui.component.SpotifyAsyncImage
import com.snitrix.snitify.R
import com.snitrix.snitify.data.model.Song
import com.snitrix.snitify.playback.PlaybackManager
import com.snitrix.snitify.ui.theme.AppDimens
import com.snitrix.snitify.ui.theme.GlassBorder
import com.snitrix.snitify.ui.theme.responsiveSheetContent
import com.snitrix.snitify.ui.theme.GlassSurface
import com.snitrix.snitify.ui.theme.LocalAppThemeColors
import com.snitrix.snitify.ui.theme.SpotifyBlack
import com.snitrix.snitify.ui.theme.SpotifyCardGrey
import com.snitrix.snitify.ui.theme.SpotifyGreen
import com.snitrix.snitify.ui.theme.SpotifyTextSubdued
import com.snitrix.snitify.ui.theme.TextPrimary
import com.snitrix.snitify.ui.theme.TextSecondary
import com.snitrix.snitify.ui.viewmodel.MusicViewModel
import com.snitrix.snitify.ui.component.backdrop.backdrops.layerBackdrop
import com.snitrix.snitify.ui.component.backdrop.backdrops.rememberLayerBackdrop
import com.snitrix.snitify.ui.component.backdrop.drawBackdrop
import com.snitrix.snitify.ui.component.backdrop.effects.blur
import com.snitrix.snitify.ui.component.backdrop.effects.colorControls
import com.snitrix.snitify.ui.component.backdrop.effects.lens
import com.snitrix.snitify.ui.component.backdrop.highlight.Highlight
import com.snitrix.snitify.ui.component.backdrop.shadow.Shadow


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    viewModel: MusicViewModel,
    modifier: Modifier = Modifier
) {
    val activeTab by viewModel.activeTab.collectAsState()
    val activeLibraryCategory by viewModel.activeLibraryCategory.collectAsState()
    val currentTrack by viewModel.currentTrack.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()
    val isTrackLoading by viewModel.isTrackLoading.collectAsState()
    val isVoiceSearchOpen by viewModel.isVoiceSearchOpen.collectAsState()
    val likedTrackIds by viewModel.likedTrackIds.collectAsState()
    val progressMs by viewModel.progressMs.collectAsState()
    val durationMs by viewModel.durationMs.collectAsState()
    val appColors = LocalAppThemeColors.current
    val haptic = LocalHapticFeedback.current

    var showNowPlaying by remember { mutableStateOf(false) }

    var showSearchScreen by remember { mutableStateOf(false) }
    var searchScreenMode by remember { mutableStateOf(SearchScreenMode.GLOBAL) }
    var activeSearchPlaylistId by remember { mutableStateOf<Long?>(null) }
    var settingsInitialSubScreen by remember { mutableStateOf(SettingsSubScreen.MAIN) }
    var showQuickCreateSheet by remember { mutableStateOf(false) }
    var showQuickCreatePlaylistDialog by remember { mutableStateOf(false) }

    // Internal sub-navigation for list screens
    var activeListTitle by remember { mutableStateOf<String?>(null) }
    var activeListTracks by remember { mutableStateOf<List<Song>>(emptyList()) }

    val coroutineScope = rememberCoroutineScope()
    val dockPagerState = rememberPagerState(
        initialPage = when (activeTab) {
            "search" -> 1
            "library" -> 2
            else -> 0
        },
        pageCount = { 3 }
    )
    var isPillDragging by remember { mutableStateOf(false) }
    val targetDockPage = when (activeTab) {
        "search" -> 1
        "library" -> 2
        "home" -> 0
        else -> -1
    }

    // Single owner for dockPagerState transitions (prevents competing animateScrollToPage coroutines
    // from cancelling each other and leaving the pager stuck between Home and Search).
    LaunchedEffect(targetDockPage, isPillDragging) {
        if (targetDockPage < 0 || isPillDragging) return@LaunchedEffect
        if (dockPagerState.currentPage != targetDockPage ||
            kotlin.math.abs(dockPagerState.currentPageOffsetFraction) > 0.001f
        ) {
            dockPagerState.animateScrollToPage(
                page = targetDockPage,
                animationSpec = spring(dampingRatio = 0.92f, stiffness = Spring.StiffnessMedium)
            )
        }
    }

    // Watchdog: if the pager ever rests mid-page (e.g., after returning from Settings), snap it cleanly.
    LaunchedEffect(dockPagerState.isScrollInProgress, targetDockPage, isPillDragging) {
        if (targetDockPage >= 0 &&
            !isPillDragging &&
            !dockPagerState.isScrollInProgress &&
            (dockPagerState.currentPage != targetDockPage ||
                kotlin.math.abs(dockPagerState.currentPageOffsetFraction) > 0.001f)
        ) {
            dockPagerState.scrollToPage(targetDockPage)
        }
    }
    var showArtistSelectionScreen by remember { mutableStateOf(false) }
    var showLanguageSelectionScreen by remember { mutableStateOf(false) }
    var showNotificationsScreen by remember { mutableStateOf(false) }
    val detailBackStack = remember { mutableStateListOf<DetailRoute>() }
    var showQueueRadioScreen by remember { mutableStateOf(false) }
    var queueRadioInitialTab by remember { mutableStateOf(QueueRadioTab.MOOD_RADIO) }
    fun pushDetail(route: DetailRoute) { detailBackStack.add(route) }
    fun popDetail() { if (detailBackStack.isNotEmpty()) detailBackStack.removeAt(detailBackStack.lastIndex) }
    fun clearDetails() { detailBackStack.clear() }

    val context = androidx.compose.ui.platform.LocalContext.current
    val onboardingDataStore = remember(context) { com.snitrix.snitify.data.datastore.OnboardingDataStore(context) }
    val selectedArtistsSet by onboardingDataStore.selectedArtists.collectAsState(initial = null)
    val selectedLanguagesSet by onboardingDataStore.selectedLanguages.collectAsState(initial = null)
    val userSelectedArtists = remember(selectedArtistsSet) {
        selectedArtistsSet?.toList() ?: emptyList()
    }
    val userSelectedLanguages = remember(selectedLanguagesSet) {
        selectedLanguagesSet?.toList() ?: emptyList()
    }
    val artistImagesMap by onboardingDataStore.artistImagesMap.collectAsState(initial = emptyMap())

    // Natively handle Android hardware back press/swipe gestures
    BackHandler(enabled = showNotificationsScreen || showArtistSelectionScreen || showLanguageSelectionScreen || showNowPlaying || detailBackStack.isNotEmpty() || showSearchScreen || activeListTitle != null || activeLibraryCategory != null || activeTab != "home") {
        if (showNotificationsScreen) {
            showNotificationsScreen = false
        } else if (showArtistSelectionScreen) {
            showArtistSelectionScreen = false
        } else if (showLanguageSelectionScreen) {
            showLanguageSelectionScreen = false
        } else if (showNowPlaying) {
            showNowPlaying = false
        } else if (detailBackStack.isNotEmpty()) {
            popDetail()
        } else if (showSearchScreen) {
            showSearchScreen = false
        } else if (activeTab != "home") {
            activeListTitle = null
            viewModel.selectLibraryCategory(null)
            viewModel.selectPlaylist(null)
            viewModel.selectTab("home")
        } else if (activeListTitle != null) {
            activeListTitle = null
        } else if (activeLibraryCategory != null) {
            viewModel.selectLibraryCategory(null)
        }
    }

    val glassBackdrop = rememberLayerBackdrop()
    val downloadBannerSong by viewModel.downloadBannerEvent.collectAsState()
    var availableUpdateInfo by remember { mutableStateOf<com.snitrix.snitify.utils.UpdateInfo?>(null) }

    // Background OTA Version Update Checker (silently downloads APK before prompting)
    LaunchedEffect(Unit) {
        val info = com.snitrix.snitify.utils.UpdateManager.checkForUpdates()
        if (info != null && com.snitrix.snitify.utils.UpdateManager.shouldShowUpdateDialog(context, info)) {
            val apkFile = com.snitrix.snitify.utils.UpdateManager.downloadUpdate(context, info)
            if (apkFile != null && com.snitrix.snitify.utils.UpdateManager.shouldShowUpdateDialog(context, info)) {
                availableUpdateInfo = info
            }
        }
    }

    LaunchedEffect(downloadBannerSong) {
        if (downloadBannerSong != null) {
            kotlinx.coroutines.delay(4000)
            viewModel.dismissDownloadBanner()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(appColors.background)
    ) {
        // Download Toast Banner Overlay
        AnimatedVisibility(
            visible = downloadBannerSong != null,
            enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 16.dp, start = 16.dp, end = 16.dp)
        ) {
            downloadBannerSong?.let { song ->
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = Color(0xFF1E1E1E),
                    shadowElevation = 8.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_download),
                            contentDescription = "Download",
                            tint = appColors.primaryAccent,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Downloading Track...",
                                color = TextSecondary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = song.title,
                                color = TextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = appColors.primaryAccent,
                            modifier = Modifier.clickable {
                                viewModel.dismissDownloadBanner()
                                showSearchScreen = false
                                activeListTitle = null
                                viewModel.selectTab("library")
                                viewModel.selectLibraryCategory("downloads")
                            }
                        ) {
                            Text(
                                text = "VIEW",
                                color = Color.Black,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }
        // Active Tab Screen Content (captured by liquid glass backdrop layer)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(appColors.background)
                .layerBackdrop(glassBackdrop)
        ) {
            AnimatedContent(
                targetState = activeTab == "settings",
                transitionSpec = {
                    if (targetState) {
                        (fadeIn(tween(220)) + slideInHorizontally(tween(240)) { it / 5 })
                            .togetherWith(fadeOut(tween(180)) + slideOutHorizontally(tween(220)) { -it / 5 })
                    } else {
                        (fadeIn(tween(220)) + slideInHorizontally(tween(240)) { -it / 5 })
                            .togetherWith(fadeOut(tween(180)) + slideOutHorizontally(tween(220)) { it / 5 })
                    }
                },
                modifier = Modifier
                    .fillMaxSize()
                    .background(appColors.background),
                label = "SettingsTransition"
            ) { isSettings ->
                if (isSettings) {
                    SettingsScreen(
                        initialSubScreen = settingsInitialSubScreen,
                        onBackToHome = { viewModel.selectTab("home") },
                        onNavigateToArtist = { idOrName ->
                            viewModel.selectTab("home")
                            pushDetail(DetailRoute.Artist(idOrName))
                        },
                        viewModel = viewModel,
                        isPlayerOpen = showNowPlaying
                    )
                } else {
                    HorizontalPager(
                        state = dockPagerState,
                        userScrollEnabled = false,
                        beyondViewportPageCount = 1,
                        modifier = Modifier
                            .fillMaxSize()
                            .background(appColors.background)
                    ) { page ->
                        when (page) {
                            0 -> {
                                AnimatedContent(
                                    targetState = activeListTitle,
                                    transitionSpec = {
                                        (fadeIn(animationSpec = tween(180)) + slideInVertically { height -> height / 20 }).togetherWith(
                                            fadeOut(animationSpec = tween(140)) + slideOutVertically { height -> -height / 20 }
                                        )
                                    },
                                    label = "HomeListTransition"
                                ) { listTitle ->
                                    if (listTitle != null) {
                                        TrackListScreen(
                                            title = listTitle,
                                            tracks = activeListTracks,
                                            currentTrack = currentTrack,
                                            onTrackSelect = { song, trackList -> viewModel.playSongFromList(song, trackList) },
                                            onBack = { activeListTitle = null },
                                            viewModel = viewModel,
                                            onNavigateToDownloads = {
                                                activeListTitle = null
                                                viewModel.selectTab("library")
                                                viewModel.selectLibraryCategory("downloads")
                                            }
                                        )
                                    } else {
                                        HomeScreen(
                                            viewModel = viewModel,
                                            onNavigateToTrackList = { title, tracks ->
                                                activeListTitle = title
                                                activeListTracks = tracks
                                            },
                                            onOpenSearch = {
                                                activeSearchPlaylistId = null
                                                searchScreenMode = SearchScreenMode.GLOBAL
                                                showSearchScreen = true
                                            },
                                            onOpenSettings = {
                                                settingsInitialSubScreen = SettingsSubScreen.MAIN
                                                viewModel.selectTab("settings")
                                            },
                                            onOpenProfile = {
                                                settingsInitialSubScreen = SettingsSubScreen.PROFILE
                                                viewModel.selectTab("settings")
                                            },
                                            onOpenArtistSelection = {
                                                showArtistSelectionScreen = true
                                            },
                                            onOpenLanguageSelection = {
                                                showLanguageSelectionScreen = true
                                            },
                                            onOpenNotifications = {
                                                showNotificationsScreen = true
                                            },
                                            onNavigateToArtist = { idOrName ->
                                                pushDetail(DetailRoute.Artist(idOrName))
                                            },
                                            onNavigateToLanguage = { lang, bannerUrl ->
                                                pushDetail(DetailRoute.Language(lang, bannerUrl))
                                            },
                                            onOpenPodcasts = {
                                                pushDetail(DetailRoute.Podcast(null))
                                            }
                                        )
                                    }
                                }
                            }
                            1 -> SearchScreen(
                                viewModel = viewModel,
                                mode = SearchScreenMode.GLOBAL,
                                playlistId = null,
                                isPlayerOpen = showNowPlaying,
                                onOpenProfile = {
                                    settingsInitialSubScreen = SettingsSubScreen.PROFILE
                                    viewModel.selectTab("settings")
                                },
                                onNavigateToArtist = { id -> pushDetail(DetailRoute.Artist(id)) },
                                onNavigateToAlbum = { id -> pushDetail(DetailRoute.Album(id)) },
                                onNavigateToPlaylist = { id -> pushDetail(DetailRoute.RemotePlaylist(id)) },
                                onNavigateToPodcast = { id -> pushDetail(DetailRoute.Podcast(id)) },
                                onOpenMoodRadio = {
                                    queueRadioInitialTab = QueueRadioTab.MOOD_RADIO
                                    showQueueRadioScreen = true
                                },
                                onOpenPodcastsHome = {
                                    pushDetail(DetailRoute.Podcast(null))
                                },
                                onDismiss = {
                                    viewModel.selectTab("home")
                                }
                            )
                            else -> LibraryScreen(
                                viewModel = viewModel,
                                isSearchActive = showSearchScreen || showNowPlaying,
                                onOpenProfile = {
                                    settingsInitialSubScreen = SettingsSubScreen.PROFILE
                                    viewModel.selectTab("settings")
                                },
                                onOpenSearch = { playlistId ->
                                    activeSearchPlaylistId = playlistId
                                    searchScreenMode = SearchScreenMode.ADD_TO_PLAYLIST
                                    showSearchScreen = true
                                }
                            )
                        }
                    }
                }
            }

            // Full Screen Search Screen Overlay
            AnimatedVisibility(
                visible = showSearchScreen,
                enter = fadeIn(animationSpec = tween(180)) + slideInVertically(animationSpec = tween(180)) { height -> height / 20 },
                exit = fadeOut(animationSpec = tween(140)) + slideOutVertically(animationSpec = tween(140)) { height -> height / 20 }
            ) {
                SearchScreen(
                    viewModel = viewModel,
                    mode = searchScreenMode,
                    playlistId = activeSearchPlaylistId,
                    isPlayerOpen = showNowPlaying,
                    onOpenProfile = {
                        showSearchScreen = false
                        settingsInitialSubScreen = SettingsSubScreen.PROFILE
                        viewModel.selectTab("settings")
                    },
                    onNavigateToArtist = { id ->
                        pushDetail(DetailRoute.Artist(id))
                    },
                    onNavigateToAlbum = { id ->
                        pushDetail(DetailRoute.Album(id))
                    },
                    onNavigateToPlaylist = { id ->
                        pushDetail(DetailRoute.RemotePlaylist(id))
                    },
                    onNavigateToPodcast = { id ->
                        pushDetail(DetailRoute.Podcast(id))
                    },
                    onOpenMoodRadio = {
                        showSearchScreen = false
                        queueRadioInitialTab = QueueRadioTab.MOOD_RADIO
                        showQueueRadioScreen = true
                    },
                    onOpenPodcastsHome = {
                        showSearchScreen = false
                        pushDetail(DetailRoute.Podcast(null))
                    },
                    onDismiss = {
                        showSearchScreen = false
                        viewModel.setSearchQuery("")
                    }
                )
            }

            AnimatedContent(
                targetState = detailBackStack.lastOrNull(),
                transitionSpec = {
                    if (initialState != null && targetState != null) {
                        slideInHorizontally(tween(220)) { it / 5 }
                            .togetherWith(slideOutHorizontally(tween(200)) { -it / 6 })
                    } else if (targetState != null) {
                        (fadeIn(tween(180)) + slideInHorizontally(tween(220)) { it / 6 })
                            .togetherWith(fadeOut(tween(140)))
                    } else {
                        fadeIn(tween(160))
                            .togetherWith(fadeOut(tween(150)) + slideOutHorizontally(tween(180)) { it / 6 })
                    }
                },
                label = "detail_overlay_transition"
            ) { topRoute ->
                if (topRoute != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(appColors.background)
                    ) {
                        key(topRoute) {
                                when (topRoute) {
                                    is DetailRoute.Artist -> {
                                        ArtistDetailScreen(
                                            browseIdOrName = topRoute.idOrName,
                                            viewModel = viewModel,
                                            isFollowed = userSelectedArtists.any { it.equals(topRoute.idOrName, ignoreCase = true) },
                                            followedArtists = userSelectedArtists,
                                            onToggleFollow = { name ->
                                                coroutineScope.launch {
                                                    val current = selectedArtistsSet ?: emptySet()
                                                    if (current.any { it.equals(name, ignoreCase = true) }) {
                                                        val exact = current.first { it.equals(name, ignoreCase = true) }
                                                        onboardingDataStore.removeArtist(exact)
                                                        viewModel.removeArtistFromFeed(exact)
                                                    } else {
                                                        onboardingDataStore.updateArtists(current + name)
                                                    }
                                                }
                                            },
                                            onNavigateToAlbum = { albumId -> pushDetail(DetailRoute.Album(albumId)) },
                                            onNavigateToArtist = { idOrName -> pushDetail(DetailRoute.Artist(idOrName)) },
                                            onBackClick = { popDetail() }
                                        )
                                    }
                                    is DetailRoute.Album -> {
                                        AlbumDetailScreen(
                                            browseId = topRoute.id,
                                            viewModel = viewModel,
                                            onNavigateToArtist = { idOrName -> pushDetail(DetailRoute.Artist(idOrName)) },
                                            onNavigateToAlbum = { id -> pushDetail(DetailRoute.Album(id)) },
                                            onBackClick = { popDetail() }
                                        )
                                    }
                                    is DetailRoute.RemotePlaylist -> {
                                        RemotePlaylistDetailScreen(
                                            playlistId = topRoute.id,
                                            viewModel = viewModel,
                                            onNavigateToArtist = { idOrName -> pushDetail(DetailRoute.Artist(idOrName)) },
                                            onBackClick = { popDetail() }
                                        )
                                    }
                                    is DetailRoute.Podcast -> {
                                        PodcastScreen(
                                            podcastId = topRoute.id,
                                            viewModel = viewModel,
                                            onSelectPodcast = { id -> pushDetail(DetailRoute.Podcast(id)) },
                                            onBackClick = { popDetail() }
                                        )
                                    }
                                    is DetailRoute.Language -> {
                                        LanguageDetailScreen(
                                            languageName = topRoute.name,
                                            bannerImageUrl = topRoute.bannerUrl,
                                            viewModel = viewModel,
                                            isFollowed = (selectedLanguagesSet ?: emptySet()).any { it.equals(topRoute.name, ignoreCase = true) },
                                            onToggleFollow = { lang ->
                                                coroutineScope.launch {
                                                    val current = selectedLanguagesSet ?: emptySet()
                                                    if (current.any { it.equals(lang, ignoreCase = true) }) {
                                                        val exact = current.first { it.equals(lang, ignoreCase = true) }
                                                        onboardingDataStore.removeLanguage(exact)
                                                    } else {
                                                        onboardingDataStore.updateLanguages(current + lang)
                                                    }
                                                }
                                            },
                                            onNavigateToAlbum = { albumId -> pushDetail(DetailRoute.Album(albumId)) },
                                            onNavigateToArtist = { idOrName -> pushDetail(DetailRoute.Artist(idOrName)) },
                                            onBackClick = { popDetail() }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

            if (showQueueRadioScreen) {
                QueueRadioScreen(
                    initialTab = queueRadioInitialTab,
                    viewModel = viewModel,
                    onAddTrackToQueue = {
                        showQueueRadioScreen = false
                        activeSearchPlaylistId = null
                        searchScreenMode = SearchScreenMode.GLOBAL
                        showSearchScreen = true
                    },
                    onBackClick = { showQueueRadioScreen = false }
                )
            }
        }

        // Mini Player & Bottom Navigation overlay block
        AnimatedVisibility(
            visible = !showNowPlaying && !showArtistSelectionScreen && !showLanguageSelectionScreen && !isVoiceSearchOpen,
            enter = slideInVertically(initialOffsetY = { it }),
            exit = slideOutVertically(targetOffsetY = { it }),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth()
            ) {
                // ─── Spotify Docked Mini Player ───
                var lastTrack by remember { mutableStateOf<Song?>(null) }
                var isFadingOut by remember { mutableStateOf(false) }
                LaunchedEffect(currentTrack) {
                    if (currentTrack != null) {
                        lastTrack = currentTrack
                        isFadingOut = false
                    }
                }
                val displayTrack by remember { derivedStateOf { currentTrack ?: lastTrack } }

                AnimatedVisibility(
                    visible = currentTrack != null && !isFadingOut,
                    enter = fadeIn(tween(200)) + slideInVertically(tween(200)) { it / 2 },
                    exit = fadeOut(tween(150)) + slideOutVertically(tween(150)) { it / 2 }
                ) {
                    displayTrack?.let { track ->
                        val isLiked = track.id in likedTrackIds
                        val progressFraction = remember(progressMs, durationMs) {
                            if (durationMs > 0) (progressMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
                        }

                        val liquidGlassShape = RoundedCornerShape(31.dp)

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 2.dp)
                                .heightIn(min = AppDimens.MiniPlayerMinHeight)
                                .drawBackdrop(
                                    backdrop = glassBackdrop,
                                    shape = { liquidGlassShape },
                                    effects = {
                                        colorControls(saturation = 1.45f)
                                        blur(radius = 3.dp.toPx())
                                        lens(
                                            refractionHeight = 14.dp.toPx(),
                                            refractionAmount = 20.dp.toPx(),
                                            depthEffect = true
                                        )
                                    },
                                    highlight = {
                                        Highlight(
                                            width = 0.9.dp,
                                            alpha = if (appColors.isLight) 0.95f else 0.55f
                                        )
                                    },
                                    shadow = {
                                        Shadow(
                                            radius = 14.dp,
                                            color = if (appColors.isLight) Color(0x1E1E1C14) else Color(0x70000000)
                                        )
                                    },
                                    onDrawSurface = {
                                        drawRect(
                                            if (appColors.isLight) Color.White.copy(alpha = 0.22f)
                                            else Color.White.copy(alpha = 0.14f)
                                        )
                                    }
                                )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 9.dp, end = 10.dp, top = 7.dp, bottom = 9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // Left: Concentric circular album cover
                                SpotifyAsyncImage(
                                    model = track.finalCover,
                                    contentDescription = "Cover",
                                    contentScale = ContentScale.Crop,
                                    shape = CircleShape,
                                    modifier = Modifier.size(44.dp)
                                )

                                Spacer(modifier = Modifier.width(10.dp))

                                // Middle: Title + Artist with Tap to open & Swipe gestures
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clipToBounds()
                                        .pointerInput(track.id) {
                                            detectTapGestures(
                                                onTap = { showNowPlaying = true },
                                                onLongPress = {
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    isFadingOut = true
                                                    PlaybackManager.fadeAndStop {
                                                        viewModel.stopPlaybackAndClear()
                                                        isFadingOut = false
                                                    }
                                                }
                                            )
                                        }
                                        .pointerInput(track.id) {
                                            var totalX = 0f
                                            var totalY = 0f
                                            detectDragGestures(
                                                onDragStart = {
                                                    totalX = 0f
                                                    totalY = 0f
                                                },
                                                onDrag = { change, dragAmount ->
                                                    change.consume()
                                                    totalX += dragAmount.x
                                                    totalY += dragAmount.y
                                                },
                                                onDragEnd = {
                                                    val absX = kotlin.math.abs(totalX)
                                                    val absY = kotlin.math.abs(totalY)
                                                    when {
                                                        totalY > 60f && absY > absX -> {
                                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                            isFadingOut = true
                                                            PlaybackManager.fadeAndStop {
                                                                viewModel.stopPlaybackAndClear()
                                                                isFadingOut = false
                                                            }
                                                        }
                                                        totalX < -50f && absX > absY -> {
                                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                            viewModel.playNext(forceNext = true)
                                                        }
                                                        totalX > 50f && absX > absY -> {
                                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                            viewModel.playPrevious(forcePrev = true)
                                                        }
                                                    }
                                                }
                                            )
                                        },
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    Column(
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Text(
                                            text = track.title,
                                            color = appColors.onBackground,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = track.artist,
                                            color = appColors.onSurfaceVariant,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Normal,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                // Right Action 1: Heart (Favourite) Button with Like/Unlike Effect
                                com.snitrix.snitify.ui.component.AnimatedLikeButton(
                                    isLiked = isLiked,
                                    onToggle = { viewModel.toggleLike(track) },
                                    showCircleBackground = false,
                                    hitSize = 42.dp,
                                    iconSize = 22.dp
                                )

                                // Right Action 2: Play/Pause Button
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = null
                                        ) {
                                            viewModel.togglePlay()
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    val isCurrentlyLoading = isTrackLoading && (isPlaying || PlaybackManager.isPlayRequested)
                                    if (isCurrentlyLoading) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(34.dp),
                                            color = appColors.primaryAccent,
                                            trackColor = appColors.primaryAccent.copy(alpha = 0.2f),
                                            strokeWidth = 2.dp
                                        )
                                        Icon(
                                            painter = painterResource(id = R.drawable.encore_icon_pause_24),
                                            contentDescription = "Pause",
                                            tint = appColors.onBackground,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    } else {
                                        Icon(
                                            painter = painterResource(
                                                id = if (isPlaying) R.drawable.encore_icon_pause_24 else R.drawable.encore_icon_play_24
                                            ),
                                            contentDescription = "Play/Pause",
                                            tint = appColors.onBackground,
                                            modifier = Modifier.size(26.dp)
                                        )
                                    }
                                }
                            }

                            // Bottom 2dp Thin Progress Bar inset within the pill's flat bottom edge
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .padding(horizontal = 24.dp)
                                    .height(2.dp)
                                    .clip(RoundedCornerShape(1.dp))
                                    .background(appColors.divider)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .fillMaxWidth(progressFraction)
                                        .background(appColors.primaryAccentBright)
                                )
                            }
                        }
                    }
                }

                // ─── Floating Liquid-Glass Bottom Navigation Dock & Pearl '+' Button ───
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    appColors.background.copy(alpha = 0.85f),
                                    appColors.background
                                )
                            )
                        )
                        .navigationBarsPadding()
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(11.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Main Frosted Liquid Glass Tab Bar Pill (GPU-smooth Animatable + Jelly squash-and-stretch)
                        val sliderAnim = remember { androidx.compose.animation.core.Animatable(
                            when {
                                showSearchScreen -> 1f
                                activeTab == "search" -> 1f
                                activeTab == "library" -> 2f
                                else -> 0f
                            }
                        ) }
                        var dragStretch by remember { mutableFloatStateOf(0f) }
                        val jellyScaleX by animateFloatAsState(
                            targetValue = if (isPillDragging) 1.07f + dragStretch else 1f,
                            animationSpec = spring(dampingRatio = 0.44f, stiffness = 360f),
                            label = "slider_jelly_sx"
                        )
                        val jellyScaleY by animateFloatAsState(
                            targetValue = if (isPillDragging) (1.06f - dragStretch * 0.42f).coerceAtLeast(0.88f) else 1f,
                            animationSpec = spring(dampingRatio = 0.44f, stiffness = 360f),
                            label = "slider_jelly_sy"
                        )

                        val targetDockIdx = when {
                            showSearchScreen -> 1
                            activeTab == "home" -> 0
                            activeTab == "search" -> 1
                            activeTab == "library" -> 2
                            else -> -1
                        }
                        LaunchedEffect(targetDockIdx, isPillDragging) {
                            if (!isPillDragging && targetDockIdx >= 0) {
                                sliderAnim.animateTo(
                                    targetValue = targetDockIdx.toFloat(),
                                    animationSpec = spring(dampingRatio = 0.56f, stiffness = 360f)
                                )
                            }
                        }

                        val liveDockProgress = sliderAnim.value.coerceIn(0f, 2f)
                        val highlightedIdx = kotlin.math.round(liveDockProgress).toInt().coerceIn(0, 2)
                        val isHomeActive = (activeTab == "home" || isPillDragging) && !showSearchScreen && highlightedIdx == 0
                        val isSearchActive = showSearchScreen || ((activeTab == "search" || isPillDragging) && highlightedIdx == 1)
                        val isLibraryActive = (activeTab == "library" || isPillDragging) && !showSearchScreen && highlightedIdx == 2
                        val activeDockIdx = if (isPillDragging) highlightedIdx else targetDockIdx
                        val switchDockTab: (Int) -> Unit = { idx ->
                            val targetTab = when (idx) {
                                1 -> "search"
                                2 -> "library"
                                else -> "home"
                            }
                            activeListTitle = null
                            clearDetails()
                            showQueueRadioScreen = false
                            showNotificationsScreen = false
                            showSearchScreen = false
                            if (targetTab != "library") {
                                viewModel.selectLibraryCategory(null)
                                viewModel.selectPlaylist(null)
                            }
                            if (activeTab != targetTab) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                viewModel.selectTab(targetTab)
                            }
                        }

                        val densityLocal = androidx.compose.ui.platform.LocalDensity.current
                        val dockHeight = (38.dp + (14.dp * densityLocal.fontScale.coerceAtLeast(1f)))
                            .coerceAtLeast(AppDimens.DockMinHeight)
                            .coerceAtMost(84.dp)
                        val dockPillShape = RoundedCornerShape(dockHeight / 2)

                        BoxWithConstraints(
                            modifier = Modifier
                                .weight(1f)
                                .height(dockHeight)
                                .drawBackdrop(
                                    backdrop = glassBackdrop,
                                    shape = { dockPillShape },
                                    effects = {
                                        colorControls(saturation = if (appColors.isLight) 1.35f else 1.45f)
                                        blur(radius = 8.dp.toPx())
                                        lens(
                                            refractionHeight = 16.dp.toPx(),
                                            refractionAmount = 22.dp.toPx(),
                                            depthEffect = true
                                        )
                                    },
                                    highlight = {
                                        Highlight(
                                            width = 0.85.dp,
                                            alpha = if (appColors.isLight) 0.90f else 0.42f
                                        )
                                    },
                                    shadow = {
                                        Shadow(
                                            radius = 14.dp,
                                            color = if (appColors.isLight) Color(0x1E1E1C14) else Color(0x70000000)
                                        )
                                    },
                                    onDrawSurface = {
                                        drawRect(
                                            if (appColors.isLight) Color.White.copy(alpha = 0.48f)
                                            else Color(0xFF141518).copy(alpha = 0.45f)
                                        )
                                    }
                                )
                                .padding(5.dp)
                        ) {
                            val pillWidth = maxWidth
                            val slotWidth = pillWidth / 3f
                            val slotWidthPx = with(densityLocal) { slotWidth.toPx() }.coerceAtLeast(1f)
                            val latestDockIdx by androidx.compose.runtime.rememberUpdatedState(activeDockIdx)
                            var dragStartIdx by remember { mutableStateOf(0) }
                            var lastDragDelta by remember { mutableFloatStateOf(0f) }
                            var lastHapticSlot by remember { mutableStateOf(0) }

                            // Sliding Apple Liquid Glass Jelly Lens Indicator (GPU-composited + refractive)
                            if (activeDockIdx >= 0) {
                                val sliderLensShape = RoundedCornerShape(26.dp)
                                Box(
                                    modifier = Modifier
                                        .graphicsLayer {
                                            translationX = slotWidthPx * sliderAnim.value.coerceIn(0f, 2f)
                                            scaleX = jellyScaleX
                                            scaleY = jellyScaleY
                                        }
                                        .width(slotWidth)
                                        .fillMaxHeight()
                                        .drawBackdrop(
                                            backdrop = glassBackdrop,
                                            shape = { sliderLensShape },
                                            effects = {
                                                colorControls(saturation = 1.45f)
                                                blur(radius = 3.dp.toPx())
                                                lens(
                                                    refractionHeight = 14.dp.toPx(),
                                                    refractionAmount = 20.dp.toPx(),
                                                    depthEffect = true
                                                )
                                            },
                                            highlight = {
                                                Highlight(
                                                    width = 0.9.dp,
                                                    alpha = if (appColors.isLight) 0.95f else 0.55f
                                                )
                                            },
                                            shadow = null,
                                            onDrawSurface = {
                                                drawRect(
                                                    if (appColors.isLight) appColors.primaryAccent.copy(alpha = 0.14f)
                                                    else Color.White.copy(alpha = 0.14f)
                                                )
                                            }
                                        )
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .pointerInput(slotWidthPx) {
                                        detectHorizontalDragGestures(
                                            onDragStart = {
                                                val startIdx = latestDockIdx.coerceIn(0, 2)
                                                dragStartIdx = startIdx
                                                activeListTitle = null
                                                clearDetails()
                                                showQueueRadioScreen = false
                                                showNotificationsScreen = false
                                                showSearchScreen = false
                                                isPillDragging = true
                                                dragStretch = 0f
                                                lastDragDelta = 0f
                                                lastHapticSlot = startIdx
                                                coroutineScope.launch {
                                                    sliderAnim.stop()
                                                    sliderAnim.snapTo(startIdx.toFloat())
                                                }
                                            },
                                            onHorizontalDrag = { change, dragAmount ->
                                                change.consume()
                                                lastDragDelta = dragAmount
                                                val minProgress = (dragStartIdx - 1).coerceAtLeast(0).toFloat()
                                                val maxProgress = (dragStartIdx + 1).coerceAtMost(2).toFloat()
                                                val nextProgress = (sliderAnim.value + dragAmount / slotWidthPx).coerceIn(minProgress, maxProgress)
                                                dragStretch = (kotlin.math.abs(dragAmount) / 28f).coerceIn(0f, 0.14f)
                                                coroutineScope.launch {
                                                    if (isPillDragging) {
                                                        sliderAnim.snapTo(nextProgress)
                                                    }
                                                }
                                                val crossedSlot = kotlin.math.round(nextProgress).toInt().coerceIn(0, 2)
                                                if (crossedSlot != lastHapticSlot) {
                                                    lastHapticSlot = crossedSlot
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                }
                                            },
                                            onDragEnd = {
                                                val minIdx = (dragStartIdx - 1).coerceAtLeast(0)
                                                val maxIdx = (dragStartIdx + 1).coerceAtMost(2)
                                                val velocityBias = when {
                                                    lastDragDelta > 3f -> 0.22f
                                                    lastDragDelta < -3f -> -0.22f
                                                    else -> 0f
                                                }
                                                val finalIdx = kotlin.math.round(
                                                    (sliderAnim.value + velocityBias).coerceIn(minIdx.toFloat(), maxIdx.toFloat())
                                                ).toInt().coerceIn(minIdx, maxIdx)
                                                isPillDragging = false
                                                dragStretch = 0f
                                                switchDockTab(finalIdx)
                                            },
                                            onDragCancel = {
                                                val minIdx = (dragStartIdx - 1).coerceAtLeast(0)
                                                val maxIdx = (dragStartIdx + 1).coerceAtMost(2)
                                                val finalIdx = kotlin.math.round(sliderAnim.value).toInt().coerceIn(minIdx, maxIdx)
                                                isPillDragging = false
                                                dragStretch = 0f
                                                switchDockTab(finalIdx)
                                            }
                                        )
                                    },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // Tab 1: Home
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(26.dp))
                                        .clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = null
                                        ) { switchDockTab(0) },
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        painter = painterResource(
                                            id = if (isHomeActive) R.drawable.encore_icon_home_active_24 else R.drawable.encore_icon_home_24
                                        ),
                                        contentDescription = "Home",
                                        tint = if (isHomeActive) (if (appColors.isLight) appColors.primaryAccent else Color.White) else appColors.onSurfaceVariant,
                                        modifier = Modifier.size(21.dp)
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "Home",
                                        color = if (isHomeActive) (if (appColors.isLight) appColors.primaryAccent else Color.White) else appColors.onSurfaceVariant,
                                        fontSize = 11.sp,
                                        lineHeight = 13.sp,
                                        fontWeight = if (isHomeActive) FontWeight.SemiBold else FontWeight.Normal,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        softWrap = false,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(horizontal = 3.dp)
                                    )
                                }

                                // Tab 2: Search
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(26.dp))
                                        .clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = null
                                        ) { switchDockTab(1) },
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        painter = painterResource(
                                            id = if (isSearchActive) R.drawable.encore_icon_search_active_24 else R.drawable.encore_icon_search_24
                                        ),
                                        contentDescription = "Search",
                                        tint = if (isSearchActive) (if (appColors.isLight) appColors.primaryAccent else Color.White) else appColors.onSurfaceVariant,
                                        modifier = Modifier.size(21.dp)
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "Search",
                                        color = if (isSearchActive) (if (appColors.isLight) appColors.primaryAccent else Color.White) else appColors.onSurfaceVariant,
                                        fontSize = 11.sp,
                                        lineHeight = 13.sp,
                                        fontWeight = if (isSearchActive) FontWeight.SemiBold else FontWeight.Normal,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        softWrap = false,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(horizontal = 3.dp)
                                    )
                                }

                                // Tab 3: Your Library
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(26.dp))
                                        .clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = null
                                        ) { switchDockTab(2) },
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        painter = painterResource(id = R.drawable.ic_eis_your_library),
                                        contentDescription = "Your Library",
                                        tint = if (isLibraryActive) (if (appColors.isLight) appColors.primaryAccent else Color.White) else appColors.onSurfaceVariant,
                                        modifier = Modifier.size(21.dp)
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "Your Library",
                                        color = if (isLibraryActive) (if (appColors.isLight) appColors.primaryAccent else Color.White) else appColors.onSurfaceVariant,
                                        fontSize = 11.sp,
                                        lineHeight = 13.sp,
                                        fontWeight = if (isLibraryActive) FontWeight.SemiBold else FontWeight.Normal,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        softWrap = false,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(horizontal = 3.dp)
                                    )
                                }
                            }
                        }

                        // Floating Liquid Glass '+' Action Button
                        Box(
                            modifier = Modifier
                                .size(dockHeight.coerceAtMost(72.dp))
                                .drawBackdrop(
                                    backdrop = glassBackdrop,
                                    shape = { CircleShape },
                                    backdropScale = 0.75f,
                                    effects = {
                                        colorControls(saturation = 1.45f)
                                        blur(radius = 3.dp.toPx())
                                        lens(
                                            refractionHeight = 14.dp.toPx(),
                                            refractionAmount = 20.dp.toPx(),
                                            depthEffect = true
                                        )
                                    },
                                    highlight = {
                                        Highlight(
                                            width = 0.9.dp,
                                            alpha = if (appColors.isLight) 0.95f else 0.55f
                                        )
                                    },
                                    shadow = {
                                        Shadow(
                                            radius = 14.dp,
                                            color = if (appColors.isLight) Color(0x1E1E1C14) else Color(0x70000000)
                                        )
                                    },
                                    onDrawSurface = {
                                        drawRect(
                                            if (appColors.isLight) appColors.primaryAccent.copy(alpha = 0.76f)
                                            else Color.White.copy(alpha = 0.16f)
                                        )
                                    }
                                )
                                .clickable { showQuickCreateSheet = true },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.encore_icon_plus_24),
                                contentDescription = "Create",
                                tint = Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }
            }
        }

        // Full Screen Now Playing Sheet Overlay
        AnimatedVisibility(
            visible = showNowPlaying,
            enter = slideInVertically(initialOffsetY = { it }),
            exit = slideOutVertically(targetOffsetY = { it }),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(appColors.background)
            ) {
                NowPlayingScreen(
                    viewModel = viewModel,
                    onOpenQueue = {
                        showNowPlaying = false
                        queueRadioInitialTab = QueueRadioTab.QUEUE
                        showQueueRadioScreen = true
                    },
                    onDismiss = { showNowPlaying = false }
                )
            }
        }

        // Dedicated Full Screen Artist Selection Overlay
        AnimatedVisibility(
            visible = showArtistSelectionScreen,
            enter = slideInHorizontally(initialOffsetX = { it }, animationSpec = tween(250)) + fadeIn(animationSpec = tween(250)),
            exit = slideOutHorizontally(targetOffsetX = { it }, animationSpec = tween(250)) + fadeOut(animationSpec = tween(250)),
            modifier = Modifier.fillMaxSize()
        ) {
            SpotifyArtistSelectionScreen(
                initialSelectedArtists = userSelectedArtists.toSet(),
                artistImagesMap = artistImagesMap,
                userLanguages = userSelectedLanguages,
                onSave = { updatedArtists, newImageMap ->
                    coroutineScope.launch {
                        onboardingDataStore.updateArtists(updatedArtists)
                        newImageMap.forEach { (artistName, imgUrl) ->
                            if (updatedArtists.any { it.equals(artistName, ignoreCase = true) }) {
                                onboardingDataStore.saveArtistImagePath(artistName, imgUrl)
                            }
                        }
                        showArtistSelectionScreen = false
                        viewModel.syncFeedWithSelectedArtists(updatedArtists)
                        viewModel.loadHomeRecommendations(updatedArtists.toList(), userSelectedLanguages, force = true)
                    }
                },
                onDismiss = { showArtistSelectionScreen = false }
            )
        }

        // Dedicated Full Screen Language Selection Overlay
        AnimatedVisibility(
            visible = showLanguageSelectionScreen,
            enter = slideInHorizontally(initialOffsetX = { it }, animationSpec = tween(250)) + fadeIn(animationSpec = tween(250)),
            exit = slideOutHorizontally(targetOffsetX = { it }, animationSpec = tween(250)) + fadeOut(animationSpec = tween(250)),
            modifier = Modifier.fillMaxSize()
        ) {
            SpotifyLanguageSelectionScreen(
                initialSelectedLanguages = userSelectedLanguages.toSet(),
                onSave = { updatedLanguages ->
                    coroutineScope.launch {
                        onboardingDataStore.updateLanguages(updatedLanguages)
                        showLanguageSelectionScreen = false
                        viewModel.syncFeedWithSelectedLanguages(updatedLanguages)
                        viewModel.loadHomeRecommendations(userSelectedArtists, updatedLanguages.toList(), force = true)
                    }
                },
                onDismiss = { showLanguageSelectionScreen = false }
            )
        }
        // Dedicated Full Screen Notification / What's New Overlay
        AnimatedVisibility(
            visible = showNotificationsScreen,
            enter = slideInHorizontally(initialOffsetX = { it }, animationSpec = tween(250)) + fadeIn(animationSpec = tween(250)),
            exit = slideOutHorizontally(targetOffsetX = { it }, animationSpec = tween(250)) + fadeOut(animationSpec = tween(250)),
            modifier = Modifier.fillMaxSize()
        ) {
            NotificationScreen(
                onBack = { showNotificationsScreen = false }
            )
        }

        // OTA Version Update Dialog Overlay
        availableUpdateInfo?.let { updateInfo ->
            com.snitrix.snitify.ui.component.UpdateDialog(
                updateInfo = updateInfo,
                onDismissLater = {
                    com.snitrix.snitify.utils.UpdateManager.saveLaterDismissalTimestamp(context, updateInfo.versionCode)
                    availableUpdateInfo = null
                }
            )
        }

        // Modal Import Progress Overlay
        val importState by viewModel.importProgressState.collectAsState()
        importState?.let { state ->
            com.snitrix.snitify.ui.component.ImportProgressDialog(
                state = state,
                onCancel = { viewModel.cancelImport() }
            )
        }

        // Quick Create Action Sheet (from floating '+' dock button) matching other sheets
        if (showQuickCreateSheet) {
            ModalBottomSheet(
                onDismissRequest = { showQuickCreateSheet = false },
                containerColor = if (appColors.isLight) appColors.surfaceLowest else Color(0xFF181818),
                shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                scrimColor = Color.Black.copy(alpha = 0.55f),
                contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
                tonalElevation = 0.dp,
                dragHandle = {
                    Box(
                        modifier = Modifier
                            .padding(vertical = 10.dp)
                            .width(36.dp)
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(if (appColors.isLight) appColors.divider else Color(0xFF555555))
                    )
                }
            ) {
                com.snitrix.snitify.ui.component.TransparentSystemBarsForDialog()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .responsiveSheetContent(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Create",
                            color = appColors.onBackground,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Done",
                            color = appColors.onSurfaceVariant,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { showQuickCreateSheet = false }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (appColors.isLight) appColors.surface else Color(0xFF282828))
                            .clickable {
                                showQuickCreateSheet = false
                                showQuickCreatePlaylistDialog = true
                            }
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(appColors.primaryAccent.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.encore_icon_plus_24),
                                contentDescription = null,
                                tint = appColors.primaryAccentBright,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "Playlist",
                                color = appColors.onBackground,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "Build a playlist with your favorite tracks",
                                color = appColors.onSurfaceVariant,
                                fontSize = 12.sp
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (appColors.isLight) appColors.surface else Color(0xFF282828))
                            .clickable {
                                showQuickCreateSheet = false
                                showSearchScreen = false
                                activeListTitle = null
                                viewModel.selectLibraryCategory(null)
                                viewModel.selectPlaylist(null)
                                viewModel.selectTab("search")
                            }
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(if (appColors.isLight) appColors.surfaceHigh else Color.White.copy(alpha = 0.1f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.encore_icon_search_24),
                                contentDescription = null,
                                tint = appColors.onBackground,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "Discover Music",
                                color = appColors.onBackground,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "Search songs, artists, and genres",
                                color = appColors.onSurfaceVariant,
                                fontSize = 12.sp
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (appColors.isLight) appColors.surface else Color(0xFF282828))
                            .clickable {
                                showQuickCreateSheet = false
                                queueRadioInitialTab = QueueRadioTab.MOOD_RADIO
                                showQueueRadioScreen = true
                            }
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(appColors.primaryAccent.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.encore_icon_track_24),
                                contentDescription = null,
                                tint = appColors.primaryAccent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "Mood Radio & Queue",
                                color = appColors.onBackground,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "Start a vibe mix or manage your Up Next queue",
                                color = appColors.onSurfaceVariant,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }
        }

        if (showQuickCreatePlaylistDialog) {
            com.snitrix.snitify.ui.component.EditPlaylistBottomSheet(
                isCreateMode = true,
                onSave = { newName, logoPath ->
                    viewModel.createPlaylist(newName, logoPath)
                    showQuickCreatePlaylistDialog = false
                    showSearchScreen = false
                    viewModel.selectTab("library")
                },
                onDismiss = { showQuickCreatePlaylistDialog = false }
            )
        }
    }
}

private sealed interface DetailRoute {
    data class Artist(val idOrName: String) : DetailRoute
    data class Album(val id: String) : DetailRoute
    data class RemotePlaylist(val id: String) : DetailRoute
    data class Podcast(val id: String? = null) : DetailRoute
    data class Language(val name: String, val bannerUrl: String? = null) : DetailRoute
}

