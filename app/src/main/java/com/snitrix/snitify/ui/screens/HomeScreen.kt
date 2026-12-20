package com.snitrix.snitify.ui.screens

import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.snitrix.snitify.playback.DownloadStatus
import com.snitrix.snitify.ui.component.DownloadProgressWidget
import com.snitrix.snitify.ui.component.TransparentDialogSystemBars
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import com.snitrix.snitify.ui.component.player.PlayerOptionsMenuBottomSheet
import com.snitrix.snitify.ui.component.playlist.SaveToPlaylistBottomSheet
import com.snitrix.snitify.ui.viewmodel.HomeSectionType
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import com.snitrix.snitify.ui.theme.BackgroundBlack
import com.snitrix.snitify.ui.theme.DividerColor
import com.snitrix.snitify.ui.theme.GlassSurface
import com.snitrix.snitify.ui.component.SpotifyShortcutsGridSkeleton
import com.snitrix.snitify.ui.component.SpotifyHomeShelvesSkeleton
import com.snitrix.snitify.ui.screens.onboarding.GLOBAL_LANGUAGES
import coil.compose.AsyncImage
import com.snitrix.snitify.ui.component.SpotifyAsyncImage
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.text.style.TextAlign
import com.snitrix.snitify.ui.viewmodel.MusicViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(
    viewModel: MusicViewModel,
    onNavigateToTrackList: (title: String, tracks: List<Song>) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenProfile: () -> Unit = onOpenSettings,
    onOpenArtistSelection: () -> Unit = {},
    onOpenLanguageSelection: () -> Unit = {},
    onOpenNotifications: () -> Unit = {},
    onNavigateToArtist: (String) -> Unit = { title -> onNavigateToTrackList(title, emptyList()) },
    onNavigateToLanguage: (languageName: String, bannerUrl: String?) -> Unit = { lang, _ -> onNavigateToTrackList("$lang Hits", emptyList()) },
    onOpenPodcasts: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val currentTrack by viewModel.currentTrack.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()
    val recentlyPlayed by viewModel.recentlyPlayed.collectAsState()
    val homePage by viewModel.homePage.collectAsState()
    val recommendedSongs by viewModel.recommendedSongs.collectAsState()
    val isRefreshing by viewModel.isRefreshingHome.collectAsState()
    val isHomeLoading by viewModel.isHomeLoading.collectAsState()
    val homeShelves by viewModel.homeShelves.collectAsState()
    val fallbackShortcuts by viewModel.fallbackShortcuts.collectAsState()
    val context = LocalContext.current

    val appColors = LocalAppThemeColors.current
    val downloadStatusMap by viewModel.downloadStatusFlow.collectAsState()
    val likedTrackIds by viewModel.likedTrackIds.collectAsState()
    val queue by viewModel.queue.collectAsState()
    val realUpNextSong = remember(currentTrack, queue) {
        val curr = currentTrack
        if (curr == null || queue.isEmpty()) null
        else {
            val idx = queue.indexOfFirst { it.id == curr.id }
            if (idx >= 0 && idx + 1 < queue.size) queue[idx + 1] else null
        }
    }

    val quickPicksList = remember(recentlyPlayed) {
        recentlyPlayed.filter { song ->
            !song.id.startsWith("content://") &&
                    !song.id.startsWith("/") &&
                    song.id.toLongOrNull() == null &&
                    !(song.coverUrl.startsWith("/") && !song.coverUrl.endsWith(".jpg", ignoreCase = true) && !song.coverUrl.endsWith(".png", ignoreCase = true))
        }
    }

    var isRecentlyPlayedExpanded by remember { mutableStateOf(false) }
    val displayedQuickPicksCount = if (isRecentlyPlayedExpanded) 20 else 5

    val coroutineScope = rememberCoroutineScope()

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
    val languageImagesMap by onboardingDataStore.languageImagesMap.collectAsState(initial = emptyMap())

    LaunchedEffect(selectedArtistsSet, selectedLanguagesSet) {
        val artists = selectedArtistsSet ?: return@LaunchedEffect
        val languages = selectedLanguagesSet ?: return@LaunchedEffect
        viewModel.syncFeedWithSelectedArtists(artists)
        viewModel.syncFeedWithSelectedLanguages(languages)
        viewModel.loadHomeRecommendations(artists.toList(), languages.toList())
    }

    val artistPoolCacheManager = remember(context) { com.snitrix.snitify.data.repository.ArtistPoolCacheManager(context) }
    val cachedArtistsList by androidx.compose.runtime.produceState(
        initialValue = artistPoolCacheManager.getMemoryCachedOrNull() ?: emptyList(),
        userSelectedArtists,
        artistPoolCacheManager
    ) {
        if (value.isEmpty()) {
            value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                artistPoolCacheManager.loadCache()
            }
        }
    }

    val artistsRowState = rememberLazyListState()

    LaunchedEffect(userSelectedArtists) {
        artistsRowState.scrollToItem(0)
    }

    val languagesRowState = rememberLazyListState()

    LaunchedEffect(userSelectedLanguages) {
        languagesRowState.scrollToItem(0)
    }

    var artistForOptions by remember { mutableStateOf<String?>(null) }
    var languageForOptions by remember { mutableStateOf<String?>(null) }
    var selectedSongForOptions by remember { mutableStateOf<Song?>(null) }
    var songOptionsContext by remember { mutableStateOf<String?>("shortcuts") }
    var showAddToPlaylistModalForSong by remember { mutableStateOf<Song?>(null) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(appColors.background)
    ) {
        // Consistent Top Ambient Lighting Glow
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
        ) {
            // ─── Top Liquid Glass Bar: Avatar + Filter Pills + Notifications/Settings ───
            val greeting = remember {
                val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
                when (hour) {
                    in 5..11 -> "Good morning"
                    in 12..17 -> "Good afternoon"
                    else -> "Good evening"
                }
            }
            var selectedFilterChip by remember { mutableStateOf("All") }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                com.snitrix.snitify.ui.component.ProfileAvatarButton(
                    onClick = onOpenProfile,
                    modifier = Modifier.size(36.dp)
                )

                Spacer(modifier = Modifier.width(8.dp))

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf("All", "Music", "Podcasts").forEach { chip ->
                        val isSelected = selectedFilterChip == chip
                        val pillBg by animateColorAsState(
                            targetValue = when {
                                isSelected && appColors.isLight -> appColors.primaryAccent
                                isSelected -> Color.White
                                appColors.isLight -> appColors.surface
                                else -> Color.White.copy(alpha = 0.11f)
                            },
                            animationSpec = tween(220),
                            label = "home_chip_bg"
                        )
                        val pillTextColor by animateColorAsState(
                            targetValue = when {
                                isSelected && appColors.isLight -> Color.White
                                isSelected -> Color(0xFF121212)
                                else -> appColors.onBackground
                            },
                            animationSpec = tween(220),
                            label = "home_chip_text"
                        )
                        Box(
                            modifier = Modifier
                                .heightIn(min = AppDimens.HomeFilterChipMinHeight)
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
                                    if (chip == "Podcasts") {
                                        onOpenPodcasts()
                                    } else {
                                        selectedFilterChip = chip
                                    }
                                }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = chip,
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

                Spacer(modifier = Modifier.width(4.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .clickable { onOpenNotifications() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.encore_icon_notifications_24),
                            contentDescription = "Notifications",
                            tint = appColors.onBackground,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .clickable { onOpenSettings() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.encore_icon_gears_24),
                            contentDescription = "Settings",
                            tint = appColors.onBackground,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            PullToRefreshBox(
                isRefreshing = isRefreshing,
                onRefresh = {
                    viewModel.loadHomeRecommendations(userSelectedArtists, userSelectedLanguages, force = true)
                },
                modifier = Modifier.fillMaxSize()
            ) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 170.dp, top = 8.dp)
                ) {
                    // ─── Hero Greeting Headline ───
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 16.dp)
                        ) {
                            Text(
                                text = greeting,
                                color = appColors.onBackground,
                                fontSize = 27.sp,
                                fontWeight = FontWeight.Light,
                                letterSpacing = (-0.5).sp
                            )
                            Text(
                                text = "Pick up where you left off",
                                color = appColors.onSurfaceVariant.copy(alpha = 0.78f),
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Light,
                                letterSpacing = (-0.4).sp
                            )
                        }
                    }

                    // ─── Section 1: Horizontal Squircle "Pick up where you left off" Carousel ───
                    val shortcuts = if (quickPicksList.isNotEmpty()) quickPicksList.take(6) else fallbackShortcuts.take(6)
                    if (shortcuts.isNotEmpty()) {
                        item {
                            val quickPicksListState = rememberLazyListState()
                            val firstQuickPickId = shortcuts.firstOrNull()?.id
                            LaunchedEffect(firstQuickPickId) {
                                if (firstQuickPickId != null) {
                                    quickPicksListState.animateScrollToItem(0)
                                }
                            }
                            LazyRow(
                                state = quickPicksListState,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 22.dp),
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(shortcuts, key = { "pickup_${it.id}" }) { song ->
                                    val isCurrent = currentTrack?.id == song.id
                                    Column(
                                        modifier = Modifier
                                            .width(114.dp)
                                            .combinedClickable(
                                                onClick = {
                                                    viewModel.playFromHomeSection(
                                                        song = song,
                                                        sectionType = HomeSectionType.SHORTCUTS,
                                                        sectionSongs = shortcuts,
                                                        sourceTitle = if (quickPicksList.isNotEmpty()) "Quick Picks" else "Recommended"
                                                    )
                                                },
                                                onLongClick = {
                                                    selectedSongForOptions = song
                                                    songOptionsContext = "shortcuts"
                                                }
                                            )
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(114.dp)
                                                .clip(RoundedCornerShape(18.dp))
                                                .border(
                                                    1.dp,
                                                    if (appColors.isLight) appColors.divider else Color.White.copy(alpha = 0.08f),
                                                    RoundedCornerShape(18.dp)
                                                )
                                        ) {
                                            SpotifyAsyncImage(
                                                model = song.finalCover,
                                                contentDescription = song.title,
                                                contentScale = ContentScale.Crop,
                                                shape = RoundedCornerShape(18.dp),
                                                fallbackIconRes = R.drawable.encore_icon_track_24,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.BottomEnd)
                                                    .padding(8.dp)
                                                    .size(34.dp)
                                                    .clip(CircleShape)
                                                    .background(Color(0xFF090A0C).copy(alpha = 0.82f))
                                                    .border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    painter = painterResource(
                                                        id = if (isCurrent && isPlaying) R.drawable.encore_icon_pause_24 else R.drawable.encore_icon_play_24
                                                    ),
                                                    contentDescription = "Play",
                                                    tint = if (isCurrent) appColors.primaryAccentBright else Color.White,
                                                    modifier = Modifier.size(15.dp)
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text = song.title,
                                            color = if (isCurrent) appColors.primaryAccentBright else appColors.onBackground,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = song.artist,
                                            color = appColors.onSurfaceVariant,
                                            fontSize = 12.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    } else if (isHomeLoading) {
                        item {
                            Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                                SpotifyShortcutsGridSkeleton()
                            }
                        }
                    }

                    // ─── Featured Glass Card ("Up next") ───
                    val firstShelf = homeShelves.firstOrNull()
                    val featuredFromShelf = firstShelf?.songs?.firstOrNull()
                    val featuredList = when {
                        realUpNextSong != null -> queue
                        featuredFromShelf != null -> firstShelf.songs
                        quickPicksList.size > 6 -> quickPicksList.drop(6)
                        else -> fallbackShortcuts
                    }
                    val featuredSong = realUpNextSong ?: featuredFromShelf ?: featuredList.firstOrNull()
                    val featuredSectionType = if (realUpNextSong != null) HomeSectionType.JUMP_BACK_IN else if (featuredFromShelf != null) HomeSectionType.SHELF else HomeSectionType.SHORTCUTS
                    val featuredShelfIndex = if (realUpNextSong == null && featuredFromShelf != null) 0 else -1
                    val featuredSourceTitle = if (realUpNextSong != null) "Up Next" else if (featuredFromShelf != null) firstShelf.title else "Featured"
                    if (featuredSong != null) {
                        item {
                            val isFeaturedCurrent = currentTrack?.id == featuredSong.id
                            val isFeaturedLiked = featuredSong.id in likedTrackIds
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 16.dp, end = 16.dp, bottom = 22.dp)
                            ) {
                                Text(
                                    text = "Up next for you",
                                    color = appColors.onBackground,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(bottom = 10.dp)
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(24.dp))
                                        .background(if (appColors.isLight) appColors.surfaceLowest else Color(0xFF1A1A1C).copy(alpha = 0.95f))
                                        .border(
                                            1.dp,
                                            if (appColors.isLight) appColors.divider else Color.White.copy(alpha = 0.06f),
                                            RoundedCornerShape(24.dp)
                                        )
                                        .combinedClickable(
                                            onClick = {
                                                viewModel.playFromHomeSection(
                                                    song = featuredSong,
                                                    sectionType = featuredSectionType,
                                                    sectionSongs = featuredList,
                                                    shelfIndex = featuredShelfIndex,
                                                    sourceTitle = featuredSourceTitle
                                                )
                                            },
                                            onLongClick = {
                                                selectedSongForOptions = featuredSong
                                                songOptionsContext = "shortcuts"
                                            }
                                        )
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    SpotifyAsyncImage(
                                        model = featuredSong.finalCover,
                                        contentDescription = featuredSong.title,
                                        contentScale = ContentScale.Crop,
                                        shape = RoundedCornerShape(15.dp),
                                        fallbackIconRes = R.drawable.encore_icon_track_24,
                                        modifier = Modifier
                                            .size(106.dp)
                                            .border(
                                                1.dp,
                                                if (appColors.isLight) appColors.divider else Color.White.copy(alpha = 0.08f),
                                                RoundedCornerShape(15.dp)
                                            )
                                    )
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 106.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically)
                                    ) {
                                        Column {
                                            Text(
                                                text = "Track",
                                                color = appColors.onSurfaceVariant,
                                                fontSize = 11.5.sp
                                            )
                                            Text(
                                                text = featuredSong.title,
                                                color = appColors.onBackground,
                                                fontSize = 16.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = featuredSong.artist,
                                                color = appColors.onSurfaceVariant,
                                                fontSize = 12.5.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                com.snitrix.snitify.ui.component.AnimatedLikeButton(
                                                    isLiked = isFeaturedLiked,
                                                    onToggle = { viewModel.toggleLike(featuredSong) },
                                                    showCircleBackground = true,
                                                    hitSize = 36.dp,
                                                    circleSize = 36.dp,
                                                    iconSize = 16.dp
                                                )
                                                Box(
                                                    modifier = Modifier
                                                        .size(36.dp)
                                                        .clip(CircleShape)
                                                        .background(if (appColors.isLight) appColors.surface else Color.White.copy(alpha = 0.09f))
                                                        .clickable {
                                                            selectedSongForOptions = featuredSong
                                                            songOptionsContext = "shortcuts"
                                                        },
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        painter = painterResource(id = R.drawable.encore_icon_more_android_24),
                                                        contentDescription = "Options",
                                                        tint = appColors.onBackground,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                            }
                                            Row(
                                                modifier = Modifier
                                                    .heightIn(min = AppDimens.HomeFilterChipMinHeight)
                                                    .clip(RoundedCornerShape(percent = 50))
                                                    .background(appColors.primaryAccent)
                                                    .clickable {
                                                        if (isFeaturedCurrent) {
                                                            viewModel.togglePlay()
                                                        } else {
                                                            viewModel.playFromHomeSection(
                                                                song = featuredSong,
                                                                sectionType = featuredSectionType,
                                                                sectionSongs = featuredList,
                                                                shelfIndex = featuredShelfIndex,
                                                                sourceTitle = featuredSourceTitle
                                                            )
                                                        }
                                                    }
                                                    .padding(horizontal = 16.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Icon(
                                                    painter = painterResource(
                                                        id = if (isFeaturedCurrent && isPlaying) R.drawable.encore_icon_pause_24 else R.drawable.encore_icon_play_24
                                                    ),
                                                    contentDescription = null,
                                                    tint = if (appColors.isLight) Color.White else Color(0xFF08130B),
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Text(
                                                    text = if (isFeaturedCurrent && isPlaying) "Pause" else "Play",
                                                    color = if (appColors.isLight) Color.White else Color(0xFF08130B),
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // ─── Section 2: "Start listening" Elevated Glass Track List Container ───
                    val hasJumpBackIn = quickPicksList.size > 6
                    val startListeningSongs = when {
                        hasJumpBackIn -> quickPicksList.drop(6)
                        homeShelves.isNotEmpty() -> homeShelves.first().songs.take(5)
                        else -> emptyList()
                    }
                    val startSectionType = if (hasJumpBackIn) HomeSectionType.JUMP_BACK_IN else HomeSectionType.SHELF
                    val startSectionSongs = if (hasJumpBackIn) startListeningSongs else (homeShelves.firstOrNull()?.songs ?: startListeningSongs)
                    val startShelfIndex = if (hasJumpBackIn) -1 else 0
                    val startSourceTitle = if (hasJumpBackIn) "Jump back in" else (homeShelves.firstOrNull()?.title ?: "Start listening")
                    if (startListeningSongs.isNotEmpty()) {
                        item {
                            var visibleStartCount by remember(startListeningSongs.size) { mutableStateOf(4) }
                            val displayedStartSongs = remember(startListeningSongs, visibleStartCount) {
                                startListeningSongs.take(visibleStartCount)
                            }
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 16.dp, end = 16.dp, bottom = 16.dp)
                            ) {
                                Text(
                                    text = "Jump into a session based on your tastes",
                                    color = appColors.onSurfaceVariant,
                                    fontSize = 11.5.sp
                                )
                                Text(
                                    text = "Start listening",
                                    color = appColors.onBackground,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(top = 2.dp, bottom = 10.dp)
                                )
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .animateContentSize(animationSpec = tween(260))
                                        .clip(RoundedCornerShape(24.dp))
                                        .background(
                                            if (appColors.isLight) {
                                                Brush.verticalGradient(listOf(appColors.surfaceLowest, appColors.surfaceLow))
                                            } else {
                                                Brush.verticalGradient(
                                                    listOf(Color(0xFF1B1B1E), Color(0xFF171719), Color(0xFF131315))
                                                )
                                            }
                                        )
                                        .border(
                                            1.dp,
                                            if (appColors.isLight) appColors.divider else Color.White.copy(alpha = 0.05f),
                                            RoundedCornerShape(24.dp)
                                        )
                                        .padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    displayedStartSongs.forEach { song ->
                                        val isCurrent = currentTrack?.id == song.id
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(14.dp))
                                                .combinedClickable(
                                                    onClick = {
                                                        viewModel.playFromHomeSection(
                                                            song = song,
                                                            sectionType = startSectionType,
                                                            sectionSongs = startSectionSongs,
                                                            shelfIndex = startShelfIndex,
                                                            sourceTitle = startSourceTitle
                                                        )
                                                    },
                                                    onLongClick = {
                                                        selectedSongForOptions = song
                                                        songOptionsContext = if (hasJumpBackIn) "jump_back_in" else "shelf"
                                                    }
                                                )
                                                .padding(6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            Box(modifier = Modifier.size(48.dp)) {
                                                SpotifyAsyncImage(
                                                    model = song.finalCover,
                                                    contentDescription = song.title,
                                                    contentScale = ContentScale.Crop,
                                                    shape = RoundedCornerShape(10.dp),
                                                    fallbackIconRes = R.drawable.encore_icon_track_24,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                                if (isCurrent && isPlaying) {
                                                    Box(
                                                        modifier = Modifier
                                                            .fillMaxSize()
                                                            .clip(RoundedCornerShape(10.dp))
                                                            .background(Color.Black.copy(alpha = 0.55f)),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        com.snitrix.snitify.ui.component.RowVisualizer(
                                                            isPlaying = true,
                                                            color = appColors.primaryAccentBright
                                                        )
                                                    }
                                                }
                                            }
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = song.title,
                                                    color = if (isCurrent) appColors.primaryAccentBright else appColors.onBackground,
                                                    fontSize = 14.5.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = song.artist,
                                                    color = appColors.onSurfaceVariant,
                                                    fontSize = 12.5.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            IconButton(
                                                onClick = {
                                                    selectedSongForOptions = song
                                                    songOptionsContext = if (hasJumpBackIn) "jump_back_in" else "shelf"
                                                },
                                                modifier = Modifier.size(32.dp)
                                            ) {
                                                Icon(
                                                    painter = painterResource(id = R.drawable.encore_icon_more_android_24),
                                                    contentDescription = "Options",
                                                    tint = appColors.onSurfaceVariant,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                    }

                                    if (startListeningSongs.size > 4) {
                                        val canShowMore = visibleStartCount < startListeningSongs.size
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(top = 4.dp)
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(
                                                    if (appColors.isLight) appColors.surface else Color.White.copy(alpha = 0.06f)
                                                )
                                                .clickable {
                                                    visibleStartCount = if (canShowMore) {
                                                        (visibleStartCount + 5).coerceAtMost(startListeningSongs.size)
                                                    } else {
                                                        4
                                                    }
                                                }
                                                .padding(vertical = 9.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = if (canShowMore) {
                                                    "Show more (${startListeningSongs.size - visibleStartCount} left)"
                                                } else {
                                                    "Show less"
                                                },
                                                color = appColors.primaryAccent,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // ─── Section 3: "Your favorite artists" & Section 4: "In your languages" (Hidden when "Music" filter is selected) ───
                    if (selectedFilterChip != "Music") {
                        item {
                            Spacer(modifier = Modifier.height(16.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Your favorite artists",
                                    color = appColors.onBackground,
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                        if (userSelectedArtists.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp)
                                    .heightIn(min = 120.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(if (appColors.isLight) appColors.surface else Color(0xFF181818))
                                    .border(1.dp, Color(0x22FFFFFF), RoundedCornerShape(16.dp))
                                    .clickable { onOpenArtistSelection() }
                                    .padding(16.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(
                                        painter = painterResource(id = R.drawable.encore_icon_plus_24),
                                        contentDescription = null,
                                        tint = SpotifyGreen,
                                        modifier = Modifier.size(28.dp)
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = "Add your favourite artists now",
                                        color = Color.White,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        } else {
                            LazyRow(
                                state = artistsRowState,
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp)
                            ) {
                                items(userSelectedArtists, key = { "artist_$it" }) { artistName ->
                                    val customArtistImg = artistImagesMap[artistName]?.ifBlank { null }
                                        ?: artistImagesMap.entries.firstOrNull { it.key.equals(artistName, ignoreCase = true) }?.value?.ifBlank { null }
                                        ?: cachedArtistsList.firstOrNull { it.name.equals(artistName, ignoreCase = true) }?.imageUrl?.ifBlank { null }

                                    if (customArtistImg.isNullOrBlank()) {
                                        LaunchedEffect(artistName) {
                                            viewModel.resolveMissingArtistImages(listOf(artistName))
                                        }
                                    }

                                    Column(
                                        modifier = Modifier
                                            .width(110.dp)
                                            .combinedClickable(
                                                onClick = {
                                                    onNavigateToArtist(artistName)
                                                },
                                                onLongClick = {
                                                    artistForOptions = artistName
                                                }
                                            ),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(110.dp)
                                                .clip(CircleShape)
                                                .background(Color(0xFF282828))
                                                .border(1.dp, Color(0x33FFFFFF), CircleShape),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            SpotifyAsyncImage(
                                                model = customArtistImg,
                                                contentDescription = artistName,
                                                contentScale = ContentScale.Crop,
                                                shape = CircleShape,
                                                fallbackIconRes = R.drawable.ic_user,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text = artistName,
                                            color = appColors.onBackground,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        Text(
                                            text = "Artist",
                                            color = appColors.onSurfaceVariant,
                                            fontSize = 11.sp,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }

                                // Circular "+ Add New" Artist item at the end of the scroll list
                                item {
                                    Column(
                                        modifier = Modifier
                                            .width(110.dp)
                                            .clickable { onOpenArtistSelection() },
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(110.dp)
                                                .clip(CircleShape)
                                                .background(appColors.surface)
                                                .border(1.dp, appColors.divider, CircleShape),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                painter = painterResource(id = R.drawable.encore_icon_plus_24),
                                                contentDescription = "Add New",
                                                tint = appColors.primaryAccent,
                                                modifier = Modifier.size(32.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text = "Add artist",
                                            color = appColors.onBackground,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // ─── Section 4: "In your languages" ───
                    item {
                        Spacer(modifier = Modifier.height(16.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "In your languages",
                                color = appColors.onBackground,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        if (userSelectedLanguages.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp)
                                    .heightIn(min = 100.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(GlassSurface)
                                    .border(1.dp, GlassBorder, RoundedCornerShape(16.dp))
                                    .clickable { onOpenLanguageSelection() }
                                    .padding(16.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "+ Add Languages",
                                    color = appColors.primaryAccent,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        } else {
                            LazyRow(
                                state = languagesRowState,
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp)
                            ) {
                                items(userSelectedLanguages, key = { "lang_$it" }) { languageName ->
                                    val feedTitle = "$languageName Hits"
                                    val langInfo = GLOBAL_LANGUAGES.find { it.title.equals(languageName, ignoreCase = true) }
                                    val gradientBrush = if (langInfo != null) {
                                        Brush.linearGradient(langInfo.gradientColors)
                                    } else {
                                        Brush.linearGradient(listOf(Color(0xFF2E3440), Color(0xFF1E222A)))
                                    }
                                    val nativeScript = langInfo?.nativeTitle ?: languageName.take(2).uppercase()

                                    Column(
                                        modifier = Modifier
                                            .width(140.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .combinedClickable(
                                                onClick = {
                                                    onNavigateToLanguage(languageName, languageImagesMap[languageName])
                                                },
                                                onLongClick = {
                                                    languageForOptions = languageName
                                                }
                                            )
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(140.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(gradientBrush)
                                                .border(1.dp, GlassBorder, RoundedCornerShape(12.dp))
                                                .padding(12.dp),
                                            contentAlignment = Alignment.BottomStart
                                        ) {
                                            Text(
                                                text = nativeScript,
                                                color = Color.White.copy(alpha = 0.25f),
                                                fontSize = 36.sp,
                                                fontWeight = FontWeight.Black,
                                                modifier = Modifier.align(Alignment.TopEnd)
                                            )
                                            Text(
                                                text = languageName,
                                                color = Color.White,
                                                fontSize = 18.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text = languageName,
                                            color = appColors.onBackground,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "Language",
                                            color = appColors.onSurfaceVariant,
                                            fontSize = 12.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                item {
                                    Column(
                                        modifier = Modifier
                                            .width(140.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { onOpenLanguageSelection() },
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(140.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(if (appColors.isLight) appColors.surface else Color(0xFF181818))
                                                .border(1.dp, GlassBorder, RoundedCornerShape(12.dp)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                painter = painterResource(id = R.drawable.encore_icon_plus_24),
                                                contentDescription = "Add Language",
                                                tint = SpotifyGreen,
                                                modifier = Modifier.size(36.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text = "Add Language",
                                            color = Color.White,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                    // ─── Section 5: Spotify Recommendations Shelves ───
                    if (homeShelves.isNotEmpty()) {
                        itemsIndexed(homeShelves, key = { _, shelf -> "shelf_${shelf.title}" }) { shelfIndex, shelf ->
                            Spacer(modifier = Modifier.height(16.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = shelf.title,
                                    color = appColors.onBackground,
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            LazyRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp)
                            ) {
                                items(shelf.songs, key = { "shelf_${shelf.title}_${it.id}" }) { song ->
                                    Column(
                                        modifier = Modifier
                                            .width(135.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .combinedClickable(
                                                onClick = {
                                                    viewModel.playFromHomeSection(
                                                        song = song,
                                                        sectionType = HomeSectionType.SHELF,
                                                        sectionSongs = shelf.songs,
                                                        shelfIndex = shelfIndex,
                                                        sourceTitle = shelf.title
                                                    )
                                                },
                                                onLongClick = {
                                                    selectedSongForOptions = song
                                                    songOptionsContext = "shelf"
                                                }
                                            )
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(135.dp)
                                                .clip(RoundedCornerShape(18.dp))
                                                .border(
                                                    1.dp,
                                                    if (appColors.isLight) appColors.divider else Color.White.copy(alpha = 0.08f),
                                                    RoundedCornerShape(18.dp)
                                                )
                                        ) {
                                            SpotifyAsyncImage(
                                                model = song.finalCover,
                                                contentDescription = song.title,
                                                contentScale = ContentScale.Crop,
                                                shape = RoundedCornerShape(18.dp),
                                                fallbackIconRes = R.drawable.encore_icon_track_24,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                            IconButton(
                                                onClick = {
                                                    selectedSongForOptions = song
                                                    songOptionsContext = "shelf"
                                                },
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .size(32.dp)
                                            ) {
                                                Icon(
                                                    painter = painterResource(id = R.drawable.encore_icon_more_android_24),
                                                    contentDescription = "Options",
                                                    tint = Color.White,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text = song.title,
                                            color = if (currentTrack?.id == song.id) appColors.primaryAccent else appColors.onBackground,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = song.artist,
                                            color = appColors.onSurfaceVariant,
                                            fontSize = 11.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    } else if (isHomeLoading) {
                        item {
                            Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                                SpotifyHomeShelvesSkeleton()
                            }
                        }
                    }
                }
            }
        }
    }





    // ── Artist Options BottomSheet ─────────────────────────────────────────
    if (artistForOptions != null) {
        val targetArtist = artistForOptions!!
        ModalBottomSheet(
            onDismissRequest = { artistForOptions = null },
            containerColor = if (appColors.isLight) appColors.surfaceLowest else Color(0xFF1E1E1E),
            scrimColor = Color.Black.copy(alpha = 0.5f),
            contentWindowInsets = { androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0) },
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
                Text(
                    text = targetArtist,
                    color = appColors.onBackground,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(16.dp))
                androidx.compose.material3.HorizontalDivider(color = appColors.divider, thickness = 0.5.dp)
                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            val artist = targetArtist
                            artistForOptions = null
                            onNavigateToArtist(artist)
                        }
                        .padding(vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_user),
                        contentDescription = "Go to artist",
                        tint = appColors.onBackground,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(18.dp))
                    Text("Go to artist", color = appColors.onBackground, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            val artist = targetArtist
                            artistForOptions = null
                            onNavigateToArtist(artist)
                        }
                        .padding(vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.encore_icon_play_24),
                        contentDescription = "Play artist",
                        tint = appColors.onBackground,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(18.dp))
                    Text("Play artist", color = appColors.onBackground, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                }

                androidx.compose.material3.HorizontalDivider(color = appColors.divider, thickness = 0.5.dp)
                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            val artist = targetArtist
                            coroutineScope.launch {
                                onboardingDataStore.removeArtist(artist)
                            }
                            viewModel.removeArtistFromFeed(artist)
                            android.widget.Toast.makeText(context, "Removed $artist", android.widget.Toast.LENGTH_SHORT).show()
                            artistForOptions = null
                        }
                        .padding(vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.encore_icon_minus_circle_24),
                        contentDescription = "Remove artist",
                        tint = appColors.onBackground,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(18.dp))
                    Text("Remove artist", color = appColors.onBackground, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
    }

    // ── Language Options BottomSheet ───────────────────────────────────────
    if (languageForOptions != null) {
        val targetLang = languageForOptions!!
        ModalBottomSheet(
            onDismissRequest = { languageForOptions = null },
            containerColor = if (appColors.isLight) appColors.surfaceLowest else Color(0xFF1E1E1E),
            scrimColor = Color.Black.copy(alpha = 0.5f),
            contentWindowInsets = { androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0) },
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
                Text(
                    text = targetLang,
                    color = appColors.onBackground,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(16.dp))
                androidx.compose.material3.HorizontalDivider(color = appColors.divider, thickness = 0.5.dp)
                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            val lang = targetLang
                            languageForOptions = null
                            onNavigateToLanguage(lang, languageImagesMap[lang])
                        }
                        .padding(vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.encore_icon_play_24),
                        contentDescription = "Play Hits",
                        tint = appColors.onBackground,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(18.dp))
                    Text("Play $targetLang Hits", color = appColors.onBackground, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            val lang = targetLang
                            languageForOptions = null
                            onNavigateToLanguage(lang, languageImagesMap[lang])
                        }
                        .padding(vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.encore_icon_track_24),
                        contentDescription = "Explore songs",
                        tint = appColors.onBackground,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(18.dp))
                    Text("Explore $targetLang Songs", color = appColors.onBackground, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                }

                androidx.compose.material3.HorizontalDivider(color = appColors.divider, thickness = 0.5.dp)
                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            val lang = targetLang
                            coroutineScope.launch {
                                onboardingDataStore.removeLanguage(lang)
                            }
                            viewModel.removeLanguageFromFeed(lang)
                            android.widget.Toast.makeText(context, "Removed $lang", android.widget.Toast.LENGTH_SHORT).show()
                            languageForOptions = null
                        }
                        .padding(vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.encore_icon_minus_circle_24),
                        contentDescription = "Remove language",
                        tint = appColors.onBackground,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(18.dp))
                    Text("Remove language", color = appColors.onBackground, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
    }

    // ── Universal Song Options BottomSheet ──────────────────────────────────
    if (selectedSongForOptions != null) {
        val song = selectedSongForOptions!!
        val customActionTitle = when (songOptionsContext) {
            "jump_back_in" -> "Remove from Recent"
            else -> "Not Interested"
        }
        val customActionIcon = when (songOptionsContext) {
            "jump_back_in" -> R.drawable.encore_icon_minus_circle_24
            else -> R.drawable.encore_icon_hidden_24
        }
        PlayerOptionsMenuBottomSheet(
            song = song,
            viewModel = viewModel,
            onAddToPlaylist = {
                showAddToPlaylistModalForSong = song
                selectedSongForOptions = null
            },
            onDismiss = { selectedSongForOptions = null },
            customActionTitle = customActionTitle,
            customActionIcon = customActionIcon,
            onCustomAction = {
                if (songOptionsContext == "jump_back_in") {
                    viewModel.removeFromRecentlyPlayed(song)
                    Toast.makeText(context, "Removed from Recent", Toast.LENGTH_SHORT).show()
                } else {
                    viewModel.dismissSongFromHome(song, songOptionsContext ?: "shortcuts")
                    Toast.makeText(context, "Not Interested", Toast.LENGTH_SHORT).show()
                }
                selectedSongForOptions = null
            }
        )
    }

    // ── Save To Playlist Modal ──────────────────────────────────────────────
    if (showAddToPlaylistModalForSong != null) {
        SaveToPlaylistBottomSheet(
            song = showAddToPlaylistModalForSong!!,
            viewModel = viewModel,
            onDismiss = { showAddToPlaylistModalForSong = null }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SpotifyShortcutCard(
    song: Song,
    isCurrent: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit,
    onMoreClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cardColors = LocalAppThemeColors.current
    Box(
        modifier = modifier
            .height(56.dp)
            .clip(RoundedCornerShape(if (cardColors.isLight) 12.dp else 4.dp))
            .background(if (cardColors.isLight) cardColors.surface else Color(0xFF282828))
            .combinedClickable(
                onClick = onClick,
                onLongClick = onMoreClick
            )
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SpotifyAsyncImage(
                model = song.finalCover,
                contentDescription = song.title,
                contentScale = ContentScale.Crop,
                shape = RoundedCornerShape(topStart = if (cardColors.isLight) 12.dp else 4.dp, bottomStart = if (cardColors.isLight) 12.dp else 4.dp),
                fallbackIconRes = R.drawable.encore_icon_track_24,
                modifier = Modifier.size(56.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = song.title,
                color = if (isCurrent) cardColors.primaryAccent else cardColors.onBackground,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 4.dp)
            )
            if (isCurrent) {
                Box(
                    modifier = Modifier
                        .size(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (isPlaying) {
                        com.snitrix.snitify.ui.component.RowVisualizer(
                            isPlaying = true,
                            color = cardColors.primaryAccent
                        )
                    } else {
                        Icon(
                            painter = painterResource(id = R.drawable.encore_icon_play_24),
                            contentDescription = "Playing",
                            tint = cardColors.primaryAccent,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
            IconButton(
                onClick = onMoreClick,
                modifier = Modifier
                    .size(32.dp)
                    .padding(end = 4.dp)
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.encore_icon_more_android_24),
                    contentDescription = "More",
                    tint = cardColors.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

