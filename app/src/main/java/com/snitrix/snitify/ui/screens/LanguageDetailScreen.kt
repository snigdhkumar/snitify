package com.snitrix.snitify.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import com.snitrix.snitify.R
import com.snitrix.snitify.data.model.Song
import com.snitrix.snitify.ui.component.playlist.PlayPauseLoadingIcon
import com.snitrix.snitify.ui.component.RowVisualizer
import com.snitrix.snitify.ui.component.SpotifyAsyncImage
import com.snitrix.snitify.ui.component.player.PlayerOptionsMenuBottomSheet
import com.snitrix.snitify.ui.theme.CircularSp
import com.snitrix.snitify.ui.theme.LocalAppThemeColors
import com.snitrix.snitify.ui.viewmodel.MusicViewModel
import com.snitrix.snitify.ui.screens.onboarding.GLOBAL_LANGUAGES
import com.snitrix.snitify.utils.toHighResThumbnail

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LanguageDetailScreen(
    languageName: String,
    bannerImageUrl: String?,
    viewModel: MusicViewModel,
    isFollowed: Boolean,
    onToggleFollow: (String) -> Unit,
    onNavigateToAlbum: (String) -> Unit,
    onNavigateToArtist: (String) -> Unit,
    onBackClick: () -> Unit,
    bottomPadding: Dp = 140.dp,
    modifier: Modifier = Modifier
) {
    BackHandler { onBackClick() }

    val appColors = LocalAppThemeColors.current
    val context = LocalContext.current
    val languagePageRaw by viewModel.languagePage.collectAsState()
    val loadedKey by viewModel.loadedLanguageKey.collectAsState()
    val isLoading by viewModel.isLoadingLanguage.collectAsState()
    val currentTrack by viewModel.currentTrack.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()
    val isTrackLoading by viewModel.isTrackLoading.collectAsState()
    val playlists by viewModel.playlists.collectAsState()
    var selectedSongForOptions by remember { mutableStateOf<Song?>(null) }

    val languagePage = if (loadedKey == languageName) languagePageRaw else null

    LaunchedEffect(languageName) {
        viewModel.loadLanguagePage(languageName)
    }

    val lazyListState = remember(languageName) { LazyListState() }
    val density = LocalDensity.current
    val collapseThresholdPx = with(density) { 260.dp.toPx() }
    val collapseFraction by remember(lazyListState) {
        derivedStateOf {
            if (lazyListState.firstVisibleItemIndex > 0) 1f
            else (lazyListState.firstVisibleItemScrollOffset.toFloat() / collapseThresholdPx).coerceIn(0f, 1f)
        }
    }

    val langInfo = remember(languageName) {
        GLOBAL_LANGUAGES.find { it.title.equals(languageName, ignoreCase = true) }
    }
    val fallbackGradient = if (langInfo != null && langInfo.gradientColors.size >= 2) {
        Brush.linearGradient(langInfo.gradientColors + appColors.background)
    } else {
        Brush.verticalGradient(listOf(appColors.gradientTop, appColors.background))
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(appColors.background)
    ) {
        when {
            isLoading || loadedKey != languageName -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = appColors.primaryAccent)
                }
            }
            languagePage == null -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = "Couldn't load $languageName hits",
                        color = appColors.onBackground,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = CircularSp
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(appColors.primaryAccent)
                            .clickable { viewModel.loadLanguagePage(languageName) }
                            .padding(horizontal = 20.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = "Retry",
                            color = if (appColors.isLight) Color.White else Color(0xFF0B0B0B),
                            fontWeight = FontWeight.Bold,
                            fontFamily = CircularSp
                        )
                    }
                }
            }
            else -> {
                val songs = languagePage.songs.take(15)
                val albums = languagePage.albums
                val artists = languagePage.artists
                val heroImage = bannerImageUrl?.takeIf { it.isNotBlank() }?.toHighResThumbnail(1080)
                    ?: songs.firstOrNull()?.coverUrl?.takeIf { it.isNotBlank() }?.toHighResThumbnail(1080)

                LazyColumn(
                    state = lazyListState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = bottomPadding)
                ) {
                    // Full-bleed Hero Header with Scroll-to-Fade
                    item {
                        val heroAlpha = lerp(1f, 0.2f, collapseFraction)
                        val heroScale = lerp(1f, 0.92f, collapseFraction)
                        val heroTranslateY = lerp(0f, -80f, collapseFraction)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(280.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(fallbackGradient)
                            )
                            if (!heroImage.isNullOrBlank()) {
                                SpotifyAsyncImage(
                                    model = heroImage,
                                    contentDescription = "$languageName Hits",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .graphicsLayer {
                                            alpha = heroAlpha
                                            scaleX = heroScale
                                            scaleY = heroScale
                                            translationY = heroTranslateY
                                        }
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            colors = listOf(
                                                if (appColors.isLight) appColors.background.copy(alpha = 0.72f) else Color.Black.copy(alpha = 0.32f),
                                                Color.Transparent,
                                                appColors.background.copy(alpha = 0.85f),
                                                appColors.background
                                            )
                                        )
                                    )
                            )
                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(horizontal = 20.dp, vertical = 12.dp)
                            ) {
                                Text(
                                    text = "$languageName Hits",
                                    color = appColors.onBackground,
                                    fontSize = 32.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = CircularSp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Top songs, albums & artists in $languageName",
                                    color = appColors.onSurfaceVariant,
                                    fontSize = 13.sp,
                                    fontFamily = CircularSp
                                )
                            }
                        }
                    }

                    // Action Bar: Follow, Shuffle, Play
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(
                                        if (isFollowed) appColors.primaryAccent.copy(alpha = 0.16f)
                                        else if (appColors.isLight) appColors.surface else Color(0xFF1E1E21)
                                    )
                                    .border(
                                        1.dp,
                                        if (isFollowed) appColors.primaryAccent else appColors.divider,
                                        CircleShape
                                    )
                                    .clickable { onToggleFollow(languageName) }
                                    .padding(horizontal = 16.dp, vertical = 9.dp)
                            ) {
                                Text(
                                    text = if (isFollowed) "Following" else "Follow",
                                    color = if (isFollowed) appColors.primaryAccent else appColors.onBackground,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFamily = CircularSp
                                )
                            }

                            Spacer(modifier = Modifier.weight(1f))

                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(if (appColors.isLight) appColors.surface else Color(0xFF1E1E21))
                                    .clickable(enabled = songs.isNotEmpty()) {
                                        val shuffled = songs.shuffled()
                                        viewModel.playSongFromList(
                                            shuffled.first(),
                                            shuffled,
                                            sourceHeader = "PLAYING LANGUAGE",
                                            sourceTitle = "$languageName Hits"
                                        )
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = painterResource(id = R.drawable.encore_icon_shuffle_24),
                                    contentDescription = "Shuffle",
                                    tint = appColors.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            val isCurrentLanguageTrack = songs.any { it.id == currentTrack?.id }
                            val isLanguagePlaying = isCurrentLanguageTrack && isPlaying
                            Box(
                                modifier = Modifier
                                    .size(50.dp)
                                    .clip(CircleShape)
                                    .background(if (appColors.isLight) appColors.primaryAccent else Color.White)
                                    .clickable(enabled = songs.isNotEmpty()) {
                                        if (isCurrentLanguageTrack) {
                                            viewModel.togglePlay()
                                        } else {
                                            viewModel.playSongFromList(
                                                songs.first(),
                                                songs,
                                                sourceHeader = "PLAYING LANGUAGE",
                                                sourceTitle = "$languageName Hits"
                                            )
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                PlayPauseLoadingIcon(
                                    isPlaying = isLanguagePlaying,
                                    isLoading = isCurrentLanguageTrack && isTrackLoading,
                                    tint = if (appColors.isLight) Color.White else Color(0xFF0B0B0B),
                                    iconSize = 22.dp,
                                    spinnerSize = 40.dp
                                )
                            }
                        }
                    }

                    // Popular Songs
                    if (songs.isNotEmpty()) {
                        item {
                            Text(
                                text = "Popular in $languageName",
                                color = appColors.onBackground,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = CircularSp,
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                            )
                        }

                        itemsIndexed(songs, key = { idx, s -> "lang_song_${idx}_${s.id}" }) { index, song ->
                            val isActive = currentTrack?.id == song.id
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .combinedClickable(
                                        onClick = {
                                            if (isActive) viewModel.togglePlay()
                                            else viewModel.playSongFromList(
                                                song,
                                                songs,
                                                sourceHeader = "PLAYING LANGUAGE",
                                                sourceTitle = "$languageName Hits"
                                            )
                                        },
                                        onLongClick = { selectedSongForOptions = song }
                                    )
                                    .padding(horizontal = 20.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${index + 1}",
                                    color = if (isActive) appColors.primaryAccent else appColors.onSurfaceVariant,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.width(26.dp)
                                )
                                SpotifyAsyncImage(
                                    model = song.coverUrl.toHighResThumbnail(540),
                                    contentDescription = song.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = song.title,
                                        color = if (isActive) appColors.primaryAccent else appColors.onBackground,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Medium,
                                        fontFamily = CircularSp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = song.artist,
                                        color = appColors.onSurfaceVariant,
                                        fontSize = 12.sp,
                                        fontFamily = CircularSp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (isActive) {
                                    RowVisualizer(isPlaying = isPlaying, color = appColors.primaryAccent)
                                    Spacer(modifier = Modifier.width(8.dp))
                                } else if (song.duration > 0) {
                                    val mins = song.duration / 60
                                    val secs = song.duration % 60
                                    Text(
                                        text = "$mins:${secs.toString().padStart(2, '0')}",
                                        color = appColors.onSurfaceVariant,
                                        fontSize = 12.sp,
                                        fontFamily = CircularSp
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                }
                                Icon(
                                    painter = painterResource(id = R.drawable.encore_icon_more_android_24),
                                    contentDescription = "Song options",
                                    tint = appColors.onSurfaceVariant,
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .clickable { selectedSongForOptions = song }
                                        .padding(7.dp)
                                )
                            }
                        }
                    }

                    // Albums Carousel
                    if (albums.isNotEmpty()) {
                        item {
                            Column(modifier = Modifier.padding(top = 18.dp)) {
                                Text(
                                    text = "Albums in $languageName",
                                    color = appColors.onBackground,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = CircularSp,
                                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                                )
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 20.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    items(albums, key = { it.id }) { album ->
                                        Column(
                                            modifier = Modifier
                                                .width(132.dp)
                                                .clickable { onNavigateToAlbum(album.id) }
                                        ) {
                                            SpotifyAsyncImage(
                                                model = album.thumbnail?.toHighResThumbnail(540),
                                                contentDescription = album.title,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .size(132.dp)
                                                    .clip(RoundedCornerShape(14.dp))
                                            )
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(
                                                text = album.title,
                                                color = appColors.onBackground,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                fontFamily = CircularSp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            album.year?.let { year ->
                                                Text(
                                                    text = year.toString(),
                                                    color = appColors.onSurfaceVariant,
                                                    fontSize = 11.sp,
                                                    fontFamily = CircularSp
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Top Artists Carousel
                    if (artists.isNotEmpty()) {
                        item {
                            Column(modifier = Modifier.padding(top = 20.dp)) {
                                Text(
                                    text = "Top $languageName artists",
                                    color = appColors.onBackground,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = CircularSp,
                                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                                )
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 20.dp),
                                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    items(artists, key = { it.id }) { artist ->
                                        Column(
                                            modifier = Modifier
                                                .width(88.dp)
                                                .clickable { onNavigateToArtist(artist.id) },
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            SpotifyAsyncImage(
                                                model = artist.thumbnail?.toHighResThumbnail(540),
                                                contentDescription = artist.title,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .size(84.dp)
                                                    .clip(CircleShape)
                                            )
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(
                                                text = artist.title,
                                                color = appColors.onBackground,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Medium,
                                                fontFamily = CircularSp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                textAlign = TextAlign.Center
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

        // Sticky Collapsing Top Bar + Back Button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(appColors.background.copy(alpha = (collapseFraction * 1.15f).coerceIn(0f, 0.96f)))
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(
                        if (appColors.isLight) appColors.surfaceLowest.copy(alpha = 0.88f)
                        else Color.Black.copy(alpha = 0.55f)
                    )
                    .clickable { onBackClick() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.encore_icon_arrow_left_24),
                    contentDescription = "Back",
                    tint = appColors.onBackground,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = "$languageName Hits",
                color = appColors.onBackground,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = CircularSp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.graphicsLayer {
                    alpha = ((collapseFraction - 0.55f) / 0.45f).coerceIn(0f, 1f)
                }
            )
        }

        if (selectedSongForOptions != null) {
            val targetSong = selectedSongForOptions!!
            PlayerOptionsMenuBottomSheet(
                song = targetSong,
                viewModel = viewModel,
                onAddToPlaylist = {
                    if (playlists.isNotEmpty()) {
                        viewModel.addSongToPlaylist(playlists.first().id, targetSong)
                        Toast.makeText(context, "Added to ${playlists.first().name}", Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(context, "Create a playlist in Library first", Toast.LENGTH_SHORT).show()
                    }
                    selectedSongForOptions = null
                },
                onDismiss = { selectedSongForOptions = null }
            )
        }
    }
}
