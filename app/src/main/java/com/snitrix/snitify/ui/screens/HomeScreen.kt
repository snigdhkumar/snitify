package com.snitrix.snitify.ui.screens

import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.Image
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
import com.snitrix.snitify.ui.theme.GlassBorder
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
    val cachedArtistsList = remember(userSelectedArtists) {
        artistPoolCacheManager.loadCache()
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(horizontal = 16.dp)
        ) {
            // ─── Top Spotify Header: Time Greeting & Action Icons ───
            val greeting = remember {
                val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
                when (hour) {
                    in 5..11 -> "Good morning"
                    in 12..17 -> "Good afternoon"
                    else -> "Good evening"
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                com.snitrix.snitify.ui.component.ProfileAvatarButton(
                    onClick = onOpenProfile,
                    modifier = Modifier.size(34.dp)
                )

                Spacer(modifier = Modifier.width(12.dp))

                Text(
                    text = greeting,
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.encore_icon_notifications_24),
                        contentDescription = "Notifications",
                        tint = Color.White,
                        modifier = Modifier
                            .size(24.dp)
                            .clickable { onOpenNotifications() }
                    )

                    Icon(
                        painter = painterResource(id = R.drawable.encore_icon_gears_24),
                        contentDescription = "Settings",
                        tint = Color.White,
                        modifier = Modifier
                            .size(24.dp)
                            .clickable { onOpenSettings() }
                    )
                }
            }

            // ─── Filter Chips Row: "All", "Music" ───
            var selectedFilterChip by remember { mutableStateOf("All") }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("All", "Music").forEach { chip ->
                    val isSelected = selectedFilterChip == chip
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (isSelected) SpotifyGreen else Color(0xFF282828))
                            .clickable { selectedFilterChip = chip }
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = chip,
                            color = if (isSelected) Color.Black else Color.White,
                            fontSize = 12.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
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
                    contentPadding = PaddingValues(bottom = 160.dp, top = 4.dp)
                ) {
                    // ─── Section 1: Spotify Shortcuts Grid (2 cols x 3 rows = 6 items) ───
                    val shortcuts = if (quickPicksList.isNotEmpty()) quickPicksList.take(6) else fallbackShortcuts.take(6)
                    val shortcutSourceList = if (quickPicksList.isNotEmpty()) quickPicksList else fallbackShortcuts
                    if (shortcuts.isNotEmpty()) {
                        item {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                shortcuts.chunked(2).forEach { rowSongs ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        rowSongs.forEach { song ->
                                            SpotifyShortcutCard(
                                                song = song,
                                                isCurrent = currentTrack?.id == song.id,
                                                isPlaying = isPlaying,
                                                onClick = {
                                                    viewModel.playFromHomeSection(
                                                        song = song,
                                                        sectionType = HomeSectionType.SHORTCUTS,
                                                        sectionSongs = shortcuts,
                                                        sourceTitle = if (quickPicksList.isNotEmpty()) "Quick Picks" else "Recommended"
                                                    )
                                                },
                                                onMoreClick = {
                                                    selectedSongForOptions = song
                                                    songOptionsContext = "shortcuts"
                                                },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        if (rowSongs.size == 1) {
                                            Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }
                    } else if (isHomeLoading) {
                        item {
                            SpotifyShortcutsGridSkeleton()
                        }
                    }

                    // ─── Section 2: "Jump back in" (Horizontal Carousel if > 6 Recents) ───
                    if (quickPicksList.size > 6) {
                        val jumpBackInSongs = quickPicksList.drop(6)
                        item {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Jump back in",
                                color = Color.White,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(vertical = 10.dp)
                            )
                            LazyRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                contentPadding = PaddingValues(vertical = 4.dp)
                            ) {
                                items(jumpBackInSongs, key = { "jump_${it.id}" }) { song ->
                                    Column(
                                        modifier = Modifier
                                            .width(130.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .combinedClickable(
                                                onClick = {
                                                    viewModel.playFromHomeSection(
                                                        song = song,
                                                        sectionType = HomeSectionType.JUMP_BACK_IN,
                                                        sectionSongs = jumpBackInSongs,
                                                        sourceTitle = "Jump back in"
                                                    )
                                                },
                                                onLongClick = {
                                                    selectedSongForOptions = song
                                                    songOptionsContext = "jump_back_in"
                                                }
                                            )
                                    ) {
                                        Box(modifier = Modifier.size(130.dp)) {
                                            SpotifyAsyncImage(
                                                model = song.finalCover,
                                                contentDescription = song.title,
                                                contentScale = ContentScale.Crop,
                                                shape = RoundedCornerShape(8.dp),
                                                fallbackIconRes = R.drawable.encore_icon_track_24,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                            IconButton(
                                                onClick = {
                                                    selectedSongForOptions = song
                                                    songOptionsContext = "jump_back_in"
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
                                            color = if (currentTrack?.id == song.id) SpotifyGreen else Color.White,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = song.artist,
                                            color = SpotifyTextSubdued,
                                            fontSize = 11.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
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
                                    .padding(vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Your favorite artists",
                                    color = Color.White,
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                        if (userSelectedArtists.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(120.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color(0xFF181818))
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
                                contentPadding = PaddingValues(vertical = 4.dp)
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
                                                    onNavigateToTrackList(artistName, emptyList())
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
                                            color = Color.White,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        Text(
                                            text = "Artist",
                                            color = SpotifyTextSubdued,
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
                                                .background(Color(0xFF242424))
                                                .border(1.dp, Color(0x33FFFFFF), CircleShape),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                painter = painterResource(id = R.drawable.encore_icon_plus_24),
                                                contentDescription = "Add New",
                                                tint = SpotifyGreen,
                                                modifier = Modifier.size(32.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text = "Add artist",
                                            color = Color.White,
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
                                .padding(vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "In your languages",
                                color = Color.White,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        if (userSelectedLanguages.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(100.dp)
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
                                contentPadding = PaddingValues(vertical = 4.dp)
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
                                                    onNavigateToTrackList(feedTitle, emptyList())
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
                                            color = TextPrimary,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "Language",
                                            color = TextSecondary,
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
                                                .background(Color(0xFF181818))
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
                                    .padding(vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = shelf.title,
                                    color = Color.White,
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            LazyRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                contentPadding = PaddingValues(vertical = 4.dp)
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
                                        Box(modifier = Modifier.size(135.dp)) {
                                            SpotifyAsyncImage(
                                                model = song.finalCover,
                                                contentDescription = song.title,
                                                contentScale = ContentScale.Crop,
                                                shape = RoundedCornerShape(8.dp),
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
                                            color = if (currentTrack?.id == song.id) SpotifyGreen else Color.White,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = song.artist,
                                            color = SpotifyTextSubdued,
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
                            SpotifyHomeShelvesSkeleton()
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
            containerColor = BackgroundBlack,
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
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 36.dp)
            ) {
                Text(
                    text = targetArtist,
                    color = TextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(16.dp))
                androidx.compose.material3.HorizontalDivider(color = DividerColor, thickness = 0.5.dp)
                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            val artist = targetArtist
                            artistForOptions = null
                            onNavigateToTrackList(artist, emptyList())
                        }
                        .padding(vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_user),
                        contentDescription = "Go to artist",
                        tint = TextPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(18.dp))
                    Text("Go to artist", color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            val artist = targetArtist
                            artistForOptions = null
                            onNavigateToTrackList(artist, emptyList())
                        }
                        .padding(vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.encore_icon_play_24),
                        contentDescription = "Play artist",
                        tint = TextPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(18.dp))
                    Text("Play artist", color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                }

                androidx.compose.material3.HorizontalDivider(color = DividerColor, thickness = 0.5.dp)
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
                        tint = TextPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(18.dp))
                    Text("Remove artist", color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
    }

    // ── Language Options BottomSheet ───────────────────────────────────────
    if (languageForOptions != null) {
        val targetLang = languageForOptions!!
        ModalBottomSheet(
            onDismissRequest = { languageForOptions = null },
            containerColor = BackgroundBlack,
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
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 36.dp)
            ) {
                Text(
                    text = targetLang,
                    color = TextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(16.dp))
                androidx.compose.material3.HorizontalDivider(color = DividerColor, thickness = 0.5.dp)
                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            val lang = targetLang
                            languageForOptions = null
                            onNavigateToTrackList("$lang Hits", emptyList())
                        }
                        .padding(vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.encore_icon_play_24),
                        contentDescription = "Play Hits",
                        tint = TextPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(18.dp))
                    Text("Play $targetLang Hits", color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            val lang = targetLang
                            languageForOptions = null
                            onNavigateToTrackList("$lang Hits", emptyList())
                        }
                        .padding(vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.encore_icon_track_24),
                        contentDescription = "Explore songs",
                        tint = TextPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(18.dp))
                    Text("Explore $targetLang Songs", color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                }

                androidx.compose.material3.HorizontalDivider(color = DividerColor, thickness = 0.5.dp)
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
                        tint = TextPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(18.dp))
                    Text("Remove language", color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Medium)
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
    Box(
        modifier = modifier
            .height(56.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(Color(0xFF282828))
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
                shape = RoundedCornerShape(topStart = 4.dp, bottomStart = 4.dp),
                fallbackIconRes = R.drawable.encore_icon_track_24,
                modifier = Modifier.size(56.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = song.title,
                color = if (isCurrent) SpotifyGreen else Color.White,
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
                            color = SpotifyGreen
                        )
                    } else {
                        Icon(
                            painter = painterResource(id = R.drawable.encore_icon_play_24),
                            contentDescription = "Playing",
                            tint = SpotifyGreen,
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
                    tint = SpotifyTextSubdued,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

