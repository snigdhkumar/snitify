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
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.snitrix.snitify.ui.component.SpotifyAsyncImage
import com.snitrix.snitify.R
import com.snitrix.snitify.data.model.Song
import com.snitrix.snitify.playback.PlaybackManager
import com.snitrix.snitify.ui.theme.GlassBorder
import com.snitrix.snitify.ui.theme.GlassSurface
import com.snitrix.snitify.ui.theme.LocalAppThemeColors
import com.snitrix.snitify.ui.theme.SpotifyBlack
import com.snitrix.snitify.ui.theme.SpotifyCardGrey
import com.snitrix.snitify.ui.theme.SpotifyGreen
import com.snitrix.snitify.ui.theme.SpotifyTextSubdued
import com.snitrix.snitify.ui.theme.TextPrimary
import com.snitrix.snitify.ui.theme.TextSecondary
import com.snitrix.snitify.ui.viewmodel.MusicViewModel
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.haze
import dev.chrisbanes.haze.hazeChild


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

    // Internal sub-navigation for list screens
    var activeListTitle by remember { mutableStateOf<String?>(null) }
    var activeListTracks by remember { mutableStateOf<List<Song>>(emptyList()) }

    val coroutineScope = rememberCoroutineScope()
    var showArtistSelectionScreen by remember { mutableStateOf(false) }
    var showLanguageSelectionScreen by remember { mutableStateOf(false) }
    var showNotificationsScreen by remember { mutableStateOf(false) }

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
    BackHandler(enabled = showNotificationsScreen || showArtistSelectionScreen || showLanguageSelectionScreen || showNowPlaying || showSearchScreen || activeListTitle != null || activeLibraryCategory != null || activeTab != "home") {
        if (showNotificationsScreen) {
            showNotificationsScreen = false
        } else if (showArtistSelectionScreen) {
            showArtistSelectionScreen = false
        } else if (showLanguageSelectionScreen) {
            showLanguageSelectionScreen = false
        } else if (showNowPlaying) {
            showNowPlaying = false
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

    val hazeState = remember { HazeState() }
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
        // Active Tab Screen Content (wrapped in haze receiver with dark background to prevent white flashes)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(appColors.background)
                .haze(state = hazeState)
        ) {
            AnimatedContent(
                targetState = Pair(activeTab, activeListTitle),
                transitionSpec = {
                    (fadeIn(animationSpec = tween(180)) + slideInVertically { height -> height / 20 }).togetherWith(
                        fadeOut(animationSpec = tween(140)) + slideOutVertically { height -> -height / 20 }
                    )
                },
                modifier = Modifier
                    .fillMaxSize()
                    .background(appColors.background),
                label = "ScreenTransition"
            ) { (tab, listTitle) ->
                when (tab) {
                    "home" -> {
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
                                    settingsInitialSubScreen = SettingsSubScreen.MAIN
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
                                }
                            )
                        }
                    }
                    "search" -> SearchScreen(
                        viewModel = viewModel,
                        mode = SearchScreenMode.GLOBAL,
                        playlistId = null,
                        isPlayerOpen = showNowPlaying,
                        onOpenProfile = {
                            settingsInitialSubScreen = SettingsSubScreen.MAIN
                            viewModel.selectTab("settings")
                        },
                        onDismiss = {
                            viewModel.selectTab("home")
                        }
                    )
                    "library" -> LibraryScreen(
                        viewModel = viewModel,
                        isSearchActive = showSearchScreen || showNowPlaying,
                        onOpenProfile = {
                            settingsInitialSubScreen = SettingsSubScreen.MAIN
                            viewModel.selectTab("settings")
                        },
                        onOpenSearch = { playlistId ->
                            activeSearchPlaylistId = playlistId
                            searchScreenMode = SearchScreenMode.ADD_TO_PLAYLIST
                            showSearchScreen = true
                        }
                    )
                    "settings" -> SettingsScreen(
                        initialSubScreen = settingsInitialSubScreen,
                        onBackToHome = { viewModel.selectTab("home") },
                        viewModel = viewModel,
                        isPlayerOpen = showNowPlaying
                    )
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
                        settingsInitialSubScreen = SettingsSubScreen.MAIN
                        viewModel.selectTab("settings")
                    },
                    onDismiss = {
                        showSearchScreen = false
                        viewModel.setSearchQuery("")
                    }
                )
            }
        }

        // Mini Player & Bottom Navigation overlay block
        AnimatedVisibility(
            visible = !showNowPlaying && !showArtistSelectionScreen && !showLanguageSelectionScreen,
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

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                .height(56.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(SpotifyCardGrey)
                                .border(0.5.dp, Color(0x22FFFFFF), RoundedCornerShape(8.dp))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(start = 8.dp, end = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // Left: Album cover (42dp x 42dp, 4dp rounded corners)
                                SpotifyAsyncImage(
                                    model = track.finalCover,
                                    contentDescription = "Cover",
                                    contentScale = ContentScale.Crop,
                                    shape = RoundedCornerShape(4.dp),
                                    modifier = Modifier.size(42.dp)
                                )

                                Spacer(modifier = Modifier.width(10.dp))

                                // Middle: Title + Artist with Tap to open & Swipe gestures
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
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
                                            color = Color.White,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = track.artist,
                                            color = SpotifyTextSubdued,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Normal,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                // Right Action 1: Heart (Favourite) Button
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = null
                                        ) {
                                            viewModel.toggleLike(track)
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        painter = painterResource(
                                            id = if (isLiked) R.drawable.encore_icon_heart_active_24 else R.drawable.encore_icon_heart_24
                                        ),
                                        contentDescription = "Like",
                                        tint = if (isLiked) SpotifyGreen else Color.White,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }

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
                                            color = SpotifyGreen,
                                            trackColor = SpotifyGreen.copy(alpha = 0.2f),
                                            strokeWidth = 2.dp
                                        )
                                        Icon(
                                            painter = painterResource(id = R.drawable.encore_icon_pause_24),
                                            contentDescription = "Pause",
                                            tint = Color.White,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    } else {
                                        Icon(
                                            painter = painterResource(
                                                id = if (isPlaying) R.drawable.encore_icon_pause_24 else R.drawable.encore_icon_play_24
                                            ),
                                            contentDescription = "Play/Pause",
                                            tint = Color.White,
                                            modifier = Modifier.size(26.dp)
                                        )
                                    }
                                }
                            }

                            // Bottom 2dp Thin Progress Bar across the card
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .fillMaxWidth()
                                    .height(2.dp)
                                    .background(Color(0x33FFFFFF))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .fillMaxWidth(progressFraction)
                                        .background(Color.White)
                                )
                            }
                        }
                    }
                }

                // ─── Spotify Standard 3-Tab Bottom Navigation Bar ───
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SpotifyBlack)
                        .navigationBarsPadding()
                ) {
                    // Top 0.5dp divider
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(0.5.dp)
                            .background(Color(0xFF282828))
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceAround
                    ) {
                        // Tab 1: Home
                        val isHomeActive = activeTab == "home" && !showSearchScreen
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) {
                                    activeListTitle = null
                                    viewModel.selectLibraryCategory(null)
                                    viewModel.selectPlaylist(null)
                                    viewModel.selectTab("home")
                                    showSearchScreen = false
                                },
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                painter = painterResource(
                                    id = if (isHomeActive) R.drawable.encore_icon_home_active_24 else R.drawable.encore_icon_home_24
                                ),
                                contentDescription = "Home",
                                tint = if (isHomeActive) Color.White else SpotifyTextSubdued,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = "Home",
                                color = if (isHomeActive) Color.White else SpotifyTextSubdued,
                                fontSize = 10.sp,
                                fontWeight = if (isHomeActive) FontWeight.Bold else FontWeight.Normal
                            )
                        }

                        // Tab 2: Search
                        val isSearchActive = activeTab == "search" || showSearchScreen
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) {
                                    activeListTitle = null
                                    viewModel.selectLibraryCategory(null)
                                    viewModel.selectPlaylist(null)
                                    showSearchScreen = false
                                    viewModel.selectTab("search")
                                },
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                painter = painterResource(
                                    id = if (isSearchActive) R.drawable.encore_icon_search_active_24 else R.drawable.encore_icon_search_24
                                ),
                                contentDescription = "Search",
                                tint = if (isSearchActive) Color.White else SpotifyTextSubdued,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = "Search",
                                color = if (isSearchActive) Color.White else SpotifyTextSubdued,
                                fontSize = 10.sp,
                                fontWeight = if (isSearchActive) FontWeight.Bold else FontWeight.Normal
                            )
                        }

                        // Tab 3: Your Library
                        val isLibraryActive = activeTab == "library" && !showSearchScreen
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) {
                                    showSearchScreen = false
                                    activeListTitle = null
                                    viewModel.selectTab("library")
                                },
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_eis_your_library),
                                contentDescription = "Your Library",
                                tint = if (isLibraryActive) Color.White else SpotifyTextSubdued,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = "Your Library",
                                color = if (isLibraryActive) Color.White else SpotifyTextSubdued,
                                fontSize = 10.sp,
                                fontWeight = if (isLibraryActive) FontWeight.Bold else FontWeight.Normal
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
                    .background(Color(0xFF121212))
            ) {
                NowPlayingScreen(
                    viewModel = viewModel,
                    hazeState = hazeState,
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
    }
}
