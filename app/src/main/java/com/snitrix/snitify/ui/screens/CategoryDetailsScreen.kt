package com.snitrix.snitify.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import com.snitrix.snitify.ui.theme.AppDimens
import com.snitrix.snitify.ui.theme.responsiveSheetContent
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.derivedStateOf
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.zIndex
import coil.compose.SubcomposeAsyncImage
import coil.compose.SubcomposeAsyncImageContent
import com.snitrix.snitify.R
import com.snitrix.snitify.data.model.Song
import com.snitrix.snitify.playback.DownloadStatus
import com.snitrix.snitify.ui.component.DownloadProgressWidget
import com.snitrix.snitify.ui.component.PlaylistCollageCover
import com.snitrix.snitify.ui.component.RowVisualizer
import com.snitrix.snitify.ui.component.SpotifyAsyncImage
import com.snitrix.snitify.ui.component.TrackListSkeleton
import com.snitrix.snitify.ui.theme.BackgroundBlack
import com.snitrix.snitify.ui.theme.CircularSp
import com.snitrix.snitify.ui.theme.DividerColor
import com.snitrix.snitify.ui.theme.GlassBorder
import com.snitrix.snitify.ui.theme.GlassSurface
import com.snitrix.snitify.ui.theme.LocalAppThemeColors
import com.snitrix.snitify.ui.component.player.PlayerOptionsMenuBottomSheet
import com.snitrix.snitify.ui.component.playlist.PlayPauseLoadingIcon
import com.snitrix.snitify.ui.component.playlist.SaveToPlaylistBottomSheet
import com.snitrix.snitify.ui.theme.SpotifyBlack
import com.snitrix.snitify.ui.theme.SpotifyBorderGrey
import com.snitrix.snitify.ui.theme.SpotifyCardGrey
import com.snitrix.snitify.ui.theme.SpotifyGreen
import com.snitrix.snitify.ui.theme.SpotifyLikedPurpleBottom
import com.snitrix.snitify.ui.theme.SpotifyLikedPurpleTop
import com.snitrix.snitify.ui.theme.SpotifyLocalGoldBottom
import com.snitrix.snitify.ui.theme.SpotifyLocalGoldTop
import com.snitrix.snitify.ui.theme.SpotifyTextSubdued
import com.snitrix.snitify.ui.theme.TextPrimary
import com.snitrix.snitify.ui.theme.TextSecondary
import com.snitrix.snitify.ui.viewmodel.MusicViewModel
import kotlinx.coroutines.delay

enum class CategoryType {
    FAVORITES,
    DOWNLOADS,
    LOCAL_FILES
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun CategoryDetailsScreen(
    categoryType: CategoryType,
    viewModel: MusicViewModel,
    onBack: () -> Unit,
    onOpenSearch: ((Long) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    val permissionToRequest = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
        android.Manifest.permission.READ_MEDIA_AUDIO
    } else {
        android.Manifest.permission.READ_EXTERNAL_STORAGE
    }

    var isPermissionGranted by remember(categoryType) {
        mutableStateOf(
            if (categoryType == CategoryType.LOCAL_FILES) {
                androidx.core.content.ContextCompat.checkSelfPermission(
                    context,
                    permissionToRequest
                ) == android.content.pm.PackageManager.PERMISSION_GRANTED
            } else true
        )
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, categoryType) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (categoryType == CategoryType.LOCAL_FILES && event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                val granted = androidx.core.content.ContextCompat.checkSelfPermission(
                    context,
                    permissionToRequest
                ) == android.content.pm.PackageManager.PERMISSION_GRANTED
                isPermissionGranted = granted
                if (granted) {
                    viewModel.scanDeviceSongs()
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    fun openAppSettings() {
        try {
            val intent = android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = android.net.Uri.fromParts("package", context.packageName, null)
            }
            context.startActivity(intent)
        } catch (e: Exception) {
            Toast.makeText(context, "Please enable Audio permission in App Settings", Toast.LENGTH_SHORT).show()
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (categoryType == CategoryType.LOCAL_FILES) {
            isPermissionGranted = granted
            if (granted) {
                viewModel.scanDeviceSongs()
            } else {
                Toast.makeText(context, "Please allow audio permission to access local music", Toast.LENGTH_SHORT).show()
            }
        }
    }

    LaunchedEffect(categoryType) {
        if (categoryType == CategoryType.LOCAL_FILES) {
            if (!isPermissionGranted) {
                permissionLauncher.launch(permissionToRequest)
            } else {
                viewModel.scanDeviceSongs()
            }
        }
    }

    val favorites by viewModel.favoriteTracks.collectAsState()
    val downloads by viewModel.downloadedTracks.collectAsState()
    val deviceSongs by viewModel.deviceSongs.collectAsState()

    val rawSongs = remember(categoryType, favorites, downloads, deviceSongs) {
        when (categoryType) {
            CategoryType.FAVORITES -> favorites
            CategoryType.DOWNLOADS -> downloads
            CategoryType.LOCAL_FILES -> deviceSongs
        }
    }

    val title = when (categoryType) {
        CategoryType.FAVORITES -> "Liked Songs"
        CategoryType.DOWNLOADS -> "Downloaded Songs"
        CategoryType.LOCAL_FILES -> "Local Files"
    }

    val sourceHeader = when (categoryType) {
        CategoryType.FAVORITES -> "PLAYING FROM PLAYLIST"
        CategoryType.DOWNLOADS -> "PLAYING FROM DOWNLOADS"
        CategoryType.LOCAL_FILES -> "PLAYING FROM LOCAL FILES"
    }
    val sourceTitle = when (categoryType) {
        CategoryType.FAVORITES -> "Liked Songs"
        CategoryType.DOWNLOADS -> "Downloaded Songs"
        CategoryType.LOCAL_FILES -> "Local Files"
    }

    val subtitle = when (categoryType) {
        CategoryType.FAVORITES -> "Playlist"
        CategoryType.DOWNLOADS -> "Offline Media"
        CategoryType.LOCAL_FILES -> "Device Media"
    }

    var showSortDialog by remember { mutableStateOf(false) }
    var showDownloadConfirm by remember { mutableStateOf(false) }
    var showClearConfirmDialog by remember { mutableStateOf(false) }
    var showCategoryOptionsBottomSheet by remember { mutableStateOf(false) }

    var showAddSourcePicker by remember { mutableStateOf(false) }
    var showDevicePicker by remember { mutableStateOf(false) }

    var songToRemove by remember { mutableStateOf<Song?>(null) }
    var selectedSongForBottomSheet by remember { mutableStateOf<Song?>(null) }
    var songForAddToPlaylist by remember { mutableStateOf<Song?>(null) }

    var searchQuery by remember { mutableStateOf("") }
    var isSearchInListActive by remember { mutableStateOf(false) }
    var savedScrollIndex by remember { mutableStateOf(0) }
    var savedScrollOffset by remember { mutableStateOf(0) }
    val searchFocusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current

    val lazyListState = rememberLazyListState()

    LaunchedEffect(isSearchInListActive) {
        if (isSearchInListActive) {
            delay(100)
            searchFocusRequester.requestFocus()
            keyboardController?.show()
        } else {
            keyboardController?.hide()
            if (savedScrollIndex > 0 || savedScrollOffset > 0) {
                lazyListState.scrollToItem(savedScrollIndex, savedScrollOffset)
                savedScrollIndex = 0
                savedScrollOffset = 0
            }
        }
    }

    BackHandler(enabled = isSearchInListActive) {
        keyboardController?.hide()
        if (searchQuery.isNotEmpty()) {
            searchQuery = ""
        } else {
            isSearchInListActive = false
        }
    }

    var showGlobalOnlineSearch by remember { mutableStateOf(false) }

    val prefs = remember(context) { context.getSharedPreferences("snitify_sort_prefs", android.content.Context.MODE_PRIVATE) }
    var sortOption by remember(categoryType) {
        mutableStateOf(prefs.getString("sort_category_${categoryType.name}", "adding_time_new_old") ?: "adding_time_new_old")
    }

    val filteredSongs = remember(rawSongs, sortOption, categoryType) {
        when (sortOption) {
            "adding_time_new_old" -> {
                if (categoryType == CategoryType.LOCAL_FILES) {
                    rawSongs.sortedByDescending { it.dateAdded }
                } else {
                    rawSongs
                }
            }
            "adding_time_old_new" -> {
                if (categoryType == CategoryType.LOCAL_FILES) {
                    rawSongs.sortedBy { it.dateAdded }
                } else {
                    rawSongs.reversed()
                }
            }
            "title_az" -> rawSongs.sortedBy { it.title.lowercase() }
            "title_za" -> rawSongs.sortedByDescending { it.title.lowercase() }
            else -> rawSongs
        }
    }

    val searchFilteredSongs = remember(filteredSongs, searchQuery) {
        if (searchQuery.isBlank()) filteredSongs
        else filteredSongs.filter {
            it.title.contains(searchQuery, ignoreCase = true) ||
            it.artist.contains(searchQuery, ignoreCase = true)
        }
    }

    val currentTrack by viewModel.currentTrack.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()
    val isTrackLoading by viewModel.isTrackLoading.collectAsState()
    val downloadStatusMap by viewModel.downloadStatusFlow.collectAsState()
    val downloadedTracks by viewModel.downloadedTracks.collectAsState()
    val likedTrackIds by viewModel.likedTrackIds.collectAsState()

    val isCategoryPlaying = remember(rawSongs, currentTrack, isPlaying) {
        rawSongs.any { it.id == currentTrack?.id } && isPlaying
    }

    val appColors = LocalAppThemeColors.current

    val infiniteTransition = rememberInfiniteTransition(label = "categoryShimmer")
    val shimmerAlpha by infiniteTransition.animateFloat(
        initialValue = 0.3f,
        targetValue = 0.7f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 750, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "shimmerAlpha"
    )

    LaunchedEffect(categoryType, rawSongs.size) {
        if (categoryType == CategoryType.FAVORITES) {
            val hasUnresolved = rawSongs.any {
                it.coverUrl.isBlank() || it.coverUrl == "defaultthumbnail" ||
                it.coverUrl == "null" || it.id.startsWith("import") || it.id.contains("spotify")
            }
            if (hasUnresolved) {
                viewModel.resolveMissingFavoritesCovers()
            }
        }
    }

    // Scroll collapse ratio calculation
    val density = LocalDensity.current
    val collapseFraction by remember {
        derivedStateOf {
            val firstItemOffset = lazyListState.firstVisibleItemScrollOffset
            val firstItemIndex = lazyListState.firstVisibleItemIndex
            if (firstItemIndex > 0) 1.0f
            else {
                val maxOffsetPx = with(density) { 180.dp.toPx() }
                (firstItemOffset / maxOffsetPx).coerceIn(0f, 1f)
            }
        }
    }

    val animatedArtworkSize by remember {
        derivedStateOf { lerp(220.dp.value, 110.dp.value, collapseFraction).dp }
    }
    val animatedCornerRadius by remember {
        derivedStateOf { lerp(18.dp.value, 24.dp.value, collapseFraction).dp }
    }
    val animatedOpacity by remember {
        derivedStateOf { lerp(1.0f, 0.0f, collapseFraction * 1.5f).coerceIn(0f, 1f) }
    }
    val animatedTranslateYPx by remember {
        derivedStateOf { with(density) { lerp(0.dp.toPx(), (-40).dp.toPx(), collapseFraction) } }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(appColors.background)
    ) {

        // Collapsible Top App Bar — hidden when global search overlay is active
        if (!showGlobalOnlineSearch) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .heightIn(min = AppDimens.TopBarMinHeight)
                    .zIndex(10f)
                    .background(
                        if (isSearchInListActive || collapseFraction > 0.6f) appColors.background.copy(alpha = if (isSearchInListActive) 0.95f else (collapseFraction - 0.6f) * 2.5f)
                        else Color.Transparent
                    )
            ) {
                if (isSearchInListActive) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = AppDimens.TopBarMinHeight)
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = {
                            keyboardController?.hide()
                            if (searchQuery.isNotEmpty()) {
                                searchQuery = ""
                            }
                            isSearchInListActive = false
                        }) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_back),
                                contentDescription = "Back",
                                tint = appColors.onBackground,
                                modifier = Modifier.size(24.dp)
                            )
                        }

                        BasicTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            singleLine = true,
                            textStyle = TextStyle(
                                color = appColors.onBackground,
                                fontSize = 16.sp,
                                fontFamily = CircularSp,
                                fontWeight = FontWeight.Normal
                            ),
                            cursorBrush = SolidColor(appColors.primaryAccent),
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 8.dp)
                                .focusRequester(searchFocusRequester),
                            decorationBox = { innerTextField ->
                                Box(contentAlignment = Alignment.CenterStart) {
                                    if (searchQuery.isEmpty()) {
                                        Text(
                                            text = "Find in ${title.lowercase()}",
                                            color = Color(0xFFA7A7A7),
                                            fontSize = 16.sp,
                                            fontFamily = CircularSp
                                        )
                                    }
                                    innerTextField()
                                }
                            }
                        )

                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_close),
                                    contentDescription = "Clear",
                                    tint = TextSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = AppDimens.TopBarMinHeight)
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val barGlassBg = if (appColors.isLight) appColors.surface else Color.White.copy(alpha = 0.11f)
                        val barGlassBorder = if (appColors.isLight) appColors.divider else Color.White.copy(alpha = 0.08f)

                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(barGlassBg)
                                .border(1.dp, barGlassBorder, CircleShape)
                                .clickable(onClick = onBack),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_back),
                                contentDescription = "Back",
                                tint = appColors.onBackground,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        if (collapseFraction > 0.4f) {
                            Text(
                                text = title,
                                color = appColors.onBackground,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(start = 4.dp)
                            )
                        } else if (rawSongs.isNotEmpty()) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = AppDimens.CompactSearchPillMinHeight)
                                    .clip(CircleShape)
                                    .background(if (appColors.isLight) appColors.surfaceLowest else Color.White.copy(alpha = 0.10f))
                                    .border(1.dp, barGlassBorder, CircleShape)
                                    .clickable {
                                        savedScrollIndex = lazyListState.firstVisibleItemIndex
                                        savedScrollOffset = lazyListState.firstVisibleItemScrollOffset
                                        isSearchInListActive = true
                                    }
                                    .padding(horizontal = 14.dp, vertical = 7.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        painter = painterResource(id = R.drawable.ic_search),
                                        contentDescription = "Search",
                                        tint = appColors.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Search in $title",
                                        color = appColors.onSurfaceVariant,
                                        fontSize = 13.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(44.dp))
                        }
                    }
                }
            }
        }

        // Main Scrollable Body
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(top = 56.dp)
        ) {
            LazyColumn(
                state = lazyListState,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                contentPadding = PaddingValues(bottom = 160.dp)
            ) {
                // Item 0: Hero Artwork & Title & Action Bar (Hidden when searching in list)
                if (!isSearchInListActive) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            // Artwork Box: 4-Song Collage Cover, Heart Icon, or Gold Folder
                            Box(
                                modifier = Modifier
                                    .graphicsLayer {
                                        translationY = animatedTranslateYPx
                                        alpha = animatedOpacity
                                        shadowElevation = 24.dp.toPx()
                                        shape = RoundedCornerShape(animatedCornerRadius)
                                        clip = true
                                    }
                                    .size(animatedArtworkSize)
                                    .clip(RoundedCornerShape(animatedCornerRadius))
                                    .border(
                                        1.dp,
                                        if (appColors.isLight) appColors.divider else Color.White.copy(alpha = 0.16f),
                                        RoundedCornerShape(animatedCornerRadius)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (categoryType == CategoryType.FAVORITES) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(
                                                Brush.linearGradient(
                                                    colors = listOf(SpotifyLikedPurpleTop, SpotifyLikedPurpleBottom)
                                                )
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            painter = painterResource(id = R.drawable.encore_icon_heart_active_24),
                                            contentDescription = "Liked Songs",
                                            tint = Color.White,
                                            modifier = Modifier.size(72.dp)
                                        )
                                    }
                                } else if (categoryType == CategoryType.LOCAL_FILES) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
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
                                            modifier = Modifier.size(72.dp)
                                        )
                                    }
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(
                                                Brush.linearGradient(
                                                    colors = listOf(Color(0xFF1DB954), Color(0xFF0E6B33))
                                                )
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            painter = painterResource(id = R.drawable.encore_icon_downloaded_24),
                                            contentDescription = title,
                                            tint = Color.White,
                                            modifier = Modifier.size(72.dp)
                                        )
                                    }
                                }
                            }

                        Spacer(modifier = Modifier.height(16.dp))

                        Text(
                            text = title,
                            color = appColors.onBackground,
                            fontSize = 25.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = (-0.5).sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .graphicsLayer {
                                    translationY = animatedTranslateYPx * 0.5f
                                    alpha = lerp(1.0f, 0.0f, collapseFraction * 1.2f).coerceIn(0f, 1f)
                                }
                                .padding(horizontal = 8.dp)
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        val totalSeconds = rawSongs.sumOf { it.duration }
                        val hours = totalSeconds / 3600
                        val minutes = (totalSeconds % 3600) / 60
                        val seconds = totalSeconds % 60
                        val durationStr = if (hours > 0) String.format("%d:%02d:%02d", hours, minutes, seconds) else String.format("%d:%02d", minutes, seconds)
                        val categoryLabel = when (categoryType) {
                            CategoryType.FAVORITES -> "Collection"
                            CategoryType.DOWNLOADS -> "Offline"
                            CategoryType.LOCAL_FILES -> "Device"
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (appColors.isLight) appColors.surface else Color(0xFF1E1E21))
                                    .padding(horizontal = 12.dp, vertical = 5.dp)
                            ) {
                                Text(
                                    text = categoryLabel,
                                    color = appColors.onSurfaceVariant,
                                    fontSize = 12.sp,
                                    fontFamily = CircularSp
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (appColors.isLight) appColors.surface else Color(0xFF1E1E21))
                                    .padding(horizontal = 12.dp, vertical = 5.dp)
                            ) {
                                Text(
                                    text = "${rawSongs.size} songs · $durationStr",
                                    color = appColors.onSurfaceVariant,
                                    fontSize = 12.sp,
                                    fontFamily = CircularSp
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(18.dp))

                        // Action Bar: Liquid-Glass Circles + Signature Pearl-White Play/Pause FAB
                        val actionGlassBg = if (appColors.isLight) appColors.surface else Color.White.copy(alpha = 0.10f)
                        val actionGlassBorder = if (appColors.isLight) appColors.divider else Color.White.copy(alpha = 0.09f)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (categoryType == CategoryType.FAVORITES) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .background(actionGlassBg)
                                            .border(1.dp, actionGlassBorder, CircleShape)
                                            .clickable(enabled = rawSongs.isNotEmpty()) {
                                                showDownloadConfirm = true
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            painter = painterResource(id = R.drawable.encore_icon_download_24),
                                            contentDescription = "Download All",
                                            tint = appColors.onBackground,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }

                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(actionGlassBg)
                                        .border(1.dp, actionGlassBorder, CircleShape)
                                        .clickable {
                                            Toast.makeText(context, "Share link copied", Toast.LENGTH_SHORT).show()
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Share,
                                        contentDescription = "Share",
                                        tint = appColors.onBackground,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }

                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(actionGlassBg)
                                        .border(1.dp, actionGlassBorder, CircleShape)
                                        .clickable { showCategoryOptionsBottomSheet = true },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        painter = painterResource(id = R.drawable.encore_icon_more_android_24),
                                        contentDescription = "Options",
                                        tint = appColors.onBackground,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.weight(1f))

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(CircleShape)
                                        .background(actionGlassBg)
                                        .border(1.dp, actionGlassBorder, CircleShape)
                                        .clickable {
                                            if (rawSongs.isNotEmpty()) {
                                                val shuffled = rawSongs.shuffled()
                                                viewModel.playSongFromList(
                                                    shuffled.first(),
                                                    shuffled,
                                                    sourceHeader = sourceHeader,
                                                    sourceTitle = sourceTitle
                                                )
                                            }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        painter = painterResource(id = R.drawable.encore_icon_shuffle_24),
                                        contentDescription = "Shuffle",
                                        tint = appColors.onBackground,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }

                                val isCurrentTrackInCategory = rawSongs.any { it.id == currentTrack?.id }
                                Box(
                                    modifier = Modifier
                                        .size(52.dp)
                                        .clip(CircleShape)
                                        .background(appColors.primaryAccent)
                                        .clickable {
                                            if (isCurrentTrackInCategory) {
                                                viewModel.togglePlay()
                                            } else if (filteredSongs.isNotEmpty()) {
                                                viewModel.playSongFromList(
                                                    filteredSongs.first(),
                                                    filteredSongs,
                                                    sourceHeader = sourceHeader,
                                                    sourceTitle = sourceTitle
                                                )
                                            }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    PlayPauseLoadingIcon(
                                        isPlaying = isCategoryPlaying,
                                        isLoading = isCurrentTrackInCategory && isTrackLoading,
                                        tint = Color.White,
                                        iconSize = 22.dp,
                                        spinnerSize = 40.dp
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                    }
                }
            }

                // Song List Items
                if (categoryType == CategoryType.LOCAL_FILES && !isPermissionGranted) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 40.dp, horizontal = 16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "Please allow audio permission to access your local music files",
                                    color = appColors.onBackground,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(16.dp))
                                Button(
                                    onClick = {
                                        val activity = context as? android.app.Activity
                                        val canPrompt = activity != null && androidx.core.app.ActivityCompat.shouldShowRequestPermissionRationale(activity, permissionToRequest)
                                        if (canPrompt) {
                                            permissionLauncher.launch(permissionToRequest)
                                        } else {
                                            openAppSettings()
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = SpotifyGreen)
                                ) {
                                    Text("Allow Audio Permission", color = Color.Black, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                } else if (rawSongs.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 40.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "No songs in $title yet.",
                                color = appColors.onSurfaceVariant,
                                fontSize = 14.sp
                            )
                        }
                    }
                } else if (searchFilteredSongs.isEmpty() && searchQuery.isNotEmpty()) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 40.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_search),
                                contentDescription = null,
                                tint = appColors.onSurfaceVariant,
                                modifier = Modifier.size(48.dp)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "No matching songs found in $title",
                                color = appColors.onBackground,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                } else {
                    items(searchFilteredSongs, key = { "cat_song_${it.id}" }) { song ->
                        val isCurrentTrack = currentTrack?.id == song.id
                        val dlProgress = downloadStatusMap[song.id]

                        Column {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .combinedClickable(
                                        onClick = {
                                            viewModel.playSongFromList(
                                                song,
                                                searchFilteredSongs,
                                                sourceHeader = sourceHeader,
                                                sourceTitle = sourceTitle
                                            )
                                        },
                                        onLongClick = {
                                            selectedSongForBottomSheet = song
                                        }
                                    )
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(52.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color(0xFF262626))
                                        .combinedClickable(
                                            onClick = {
                                                if (isCurrentTrack) {
                                                    viewModel.togglePlay()
                                                } else {
                                                    viewModel.playSongFromList(
                                                        song,
                                                        searchFilteredSongs,
                                                        sourceHeader = sourceHeader,
                                                        sourceTitle = sourceTitle
                                                    )
                                                }
                                            },
                                            onLongClick = {
                                                selectedSongForBottomSheet = song
                                            }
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
                                                .background(
                                                    if (isPlaying) appColors.primaryAccent.copy(alpha = 0.55f)
                                                    else Color.Black.copy(alpha = 0.45f)
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                painter = painterResource(
                                                    id = if (isPlaying) R.drawable.ic_pause else R.drawable.ic_play
                                                ),
                                                contentDescription = if (isPlaying) "Pause" else "Play",
                                                tint = Color.White,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.width(14.dp))

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = song.title,
                                        color = if (isCurrentTrack) appColors.primaryAccent else appColors.onBackground,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    if (dlProgress != null && (dlProgress.status == DownloadStatus.DOWNLOADING || dlProgress.status == DownloadStatus.PENDING)) {
                                        Text(
                                            text = "Downloading... ${dlProgress.percent}%",
                                            color = appColors.primaryAccent,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    } else {
                                        Text(
                                            text = song.artist,
                                            color = appColors.onSurfaceVariant,
                                            fontSize = 13.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                if (isCurrentTrack && (dlProgress == null || (dlProgress.status != DownloadStatus.DOWNLOADING && dlProgress.status != DownloadStatus.PENDING))) {
                                    RowVisualizer(isPlaying = isPlaying, color = appColors.primaryAccent)
                                }

                                IconButton(onClick = { selectedSongForBottomSheet = song }) {
                                    Icon(
                                        painter = painterResource(id = R.drawable.encore_icon_more_android_24),
                                        contentDescription = "Song Options",
                                        tint = appColors.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            HorizontalDivider(color = appColors.divider, thickness = 0.5.dp)
                        }
                    }
                }
            }
        }

        // Category 3-Dot Options Bottom Sheet
        if (showCategoryOptionsBottomSheet) {
            ModalBottomSheet(
                onDismissRequest = { showCategoryOptionsBottomSheet = false },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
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
                com.snitrix.snitify.ui.component.TransparentSystemBarsForDialog()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .responsiveSheetContent()
                        .padding(top = 8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(GlassSurface),
                            contentAlignment = Alignment.Center
                        ) {
                            if (rawSongs.size >= 4) {
                                PlaylistCollageCover(
                                    songs = rawSongs,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Icon(
                                    painter = painterResource(
                                        id = if (categoryType == CategoryType.FAVORITES) R.drawable.ic_heart_filled else R.drawable.ic_download
                                    ),
                                    contentDescription = title,
                                    tint = if (categoryType == CategoryType.FAVORITES) Color(0xFFFF5252) else appColors.primaryAccent,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(14.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = title,
                                color = appColors.onBackground,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = if (categoryType == CategoryType.FAVORITES) "${rawSongs.size} songs" else "$subtitle • ${rawSongs.size} songs",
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
                                showCategoryOptionsBottomSheet = false
                                Toast.makeText(context, "Feature coming soon", Toast.LENGTH_SHORT).show()
                            }
                            .padding(vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.encore_icon_share_android_24),
                            contentDescription = null,
                            tint = appColors.onBackground,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(18.dp))
                        Text("Share", color = appColors.onBackground, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                    }

                    // Option 2: Sort songs
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                showCategoryOptionsBottomSheet = false
                                showSortDialog = true
                            }
                            .padding(vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.encore_icon_sort_by_16),
                            contentDescription = null,
                            tint = appColors.onBackground,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(18.dp))
                        Text("Sort songs", color = appColors.onBackground, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                    }

                    if (categoryType == CategoryType.FAVORITES) {
                        // Option 2: Add to Favorites
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    showCategoryOptionsBottomSheet = false
                                    showGlobalOnlineSearch = true
                                }
                                .padding(vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.encore_icon_plus_24),
                                contentDescription = null,
                                tint = appColors.onBackground,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(18.dp))
                            Text("Add to Favorites", color = appColors.onBackground, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                        }



                        // Option 4: Clear All Favorites
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    showCategoryOptionsBottomSheet = false
                                    showClearConfirmDialog = true
                                }
                                .padding(vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.encore_icon_clear_24),
                                contentDescription = null,
                                tint = appColors.onBackground,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(18.dp))
                            Text("Clear all Favorites", color = appColors.onBackground, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                        }
                    } else if (categoryType == CategoryType.DOWNLOADS) {
                        // Option 3: Delete All Downloads
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    showCategoryOptionsBottomSheet = false
                                    showClearConfirmDialog = true
                                }
                                .padding(vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_delete),
                                contentDescription = null,
                                tint = appColors.onBackground,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(18.dp))
                            Text("Delete all downloads", color = appColors.onBackground, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
        }

        // Spotify 3-Dot Options Bottom Sheet Menu using PlayerOptionsMenuBottomSheet & SaveToPlaylistBottomSheet
        if (selectedSongForBottomSheet != null) {
            val songToHandle = selectedSongForBottomSheet!!
            PlayerOptionsMenuBottomSheet(
                song = songToHandle,
                viewModel = viewModel,
                onAddToPlaylist = {
                    songForAddToPlaylist = songToHandle
                    selectedSongForBottomSheet = null
                },
                onDismiss = { selectedSongForBottomSheet = null }
            )
        }

        if (songForAddToPlaylist != null) {
            SaveToPlaylistBottomSheet(
                song = songForAddToPlaylist!!,
                viewModel = viewModel,
                onDismiss = { songForAddToPlaylist = null }
            )
        }

        if (showDownloadConfirm) {
            AlertDialog(
                onDismissRequest = { showDownloadConfirm = false },
                containerColor = if (appColors.isLight) appColors.surfaceLowest else Color(0xFF1E1E1E),
                title = {
                    Text(
                        text = "Download all?",
                        color = appColors.onBackground,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = CircularSp
                    )
                },
                text = {
                    Text(
                        text = "Download ${rawSongs.size} songs for offline listening? Songs will download 1 by 1 in queue.",
                        color = appColors.onSurfaceVariant,
                        fontSize = 14.sp,
                        fontFamily = CircularSp
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            val count = viewModel.downloadAllTracks(rawSongs)
                            Toast.makeText(
                                context,
                                if (count > 0) "Queued $count songs for download" else "All songs already downloaded or queued",
                                Toast.LENGTH_SHORT
                            ).show()
                            showDownloadConfirm = false
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = appColors.primaryAccent,
                            contentColor = Color.White
                        )
                    ) {
                        Text("Download", fontFamily = CircularSp, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showDownloadConfirm = false }) {
                        Text("Cancel", color = appColors.onSurfaceVariant, fontFamily = CircularSp)
                    }
                }
            )
        }

        // Dialog 1: Item Removal Confirmation Dialog
        if (songToRemove != null) {
            val songToDelete = songToRemove!!
            AlertDialog(
                onDismissRequest = { songToRemove = null },
                containerColor = if (appColors.isLight) appColors.surfaceLowest else Color(0xFF1E1E1E),
                title = {
                    Text(
                        text = if (categoryType == CategoryType.FAVORITES) "Remove Favorite" else "Delete Download",
                        color = appColors.onBackground,
                        fontWeight = FontWeight.Bold
                    )
                },
                text = {
                    Text(
                        text = if (categoryType == CategoryType.FAVORITES)
                            "Are you sure you want to remove '${songToDelete.title}' from Favorites?"
                        else "Are you sure you want to delete '${songToDelete.title}'?",
                        color = appColors.onSurfaceVariant
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            if (categoryType == CategoryType.FAVORITES) {
                                viewModel.toggleLike(songToDelete)
                                Toast.makeText(context, "Removed from Favorites", Toast.LENGTH_SHORT).show()
                            } else {
                                viewModel.deleteDownloadedTrack(songToDelete.id)
                                Toast.makeText(context, "Song deleted", Toast.LENGTH_SHORT).show()
                            }
                            songToRemove = null
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = appColors.primaryAccent)
                    ) {
                        Text(if (categoryType == CategoryType.FAVORITES) "Remove" else "Delete", color = if (appColors.isLight) Color.White else SpotifyBlack, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    Button(
                        onClick = { songToRemove = null },
                        colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent)
                    ) {
                        Text("Cancel", color = appColors.onSurfaceVariant)
                    }
                }
            )
        }

        // Dialog 2: Clear All Category Confirmation Dialog
        if (showClearConfirmDialog) {
            AlertDialog(
                onDismissRequest = { showClearConfirmDialog = false },
                containerColor = if (appColors.isLight) appColors.surfaceLowest else Color(0xFF1E1E1E),
                title = { Text(if (categoryType == CategoryType.FAVORITES) "Clear Favorites" else "Delete All Downloads", color = appColors.onBackground, fontWeight = FontWeight.Bold) },
                text = { Text(if (categoryType == CategoryType.FAVORITES) "Are you sure you want to clear all Favorites? This action cannot be undone." else "Are you sure you want to delete all downloaded tracks?", color = appColors.onSurfaceVariant) },
                confirmButton = {
                    Button(
                        onClick = {
                            showClearConfirmDialog = false
                            if (categoryType == CategoryType.FAVORITES) {
                                rawSongs.forEach { viewModel.toggleLike(it) }
                                Toast.makeText(context, "Cleared Favorites", Toast.LENGTH_SHORT).show()
                            } else {
                                rawSongs.forEach { viewModel.deleteDownloadedTrack(it.id) }
                                Toast.makeText(context, "Deleted all downloads", Toast.LENGTH_SHORT).show()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = appColors.primaryAccent)
                    ) {
                        Text(if (categoryType == CategoryType.FAVORITES) "Clear All" else "Delete All", color = if (appColors.isLight) Color.White else SpotifyBlack, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    Button(
                        onClick = { showClearConfirmDialog = false },
                        colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent)
                    ) {
                        Text("Cancel", color = appColors.onSurfaceVariant)
                    }
                }
            )
        }

        // Dialog 3: Add Source Picker Dialog for Favorites
        if (showAddSourcePicker) {
            AlertDialog(
                onDismissRequest = { showAddSourcePicker = false },
                containerColor = if (appColors.isLight) appColors.surfaceLowest else Color(0xFF1E1E1E),
                title = { Text("Add Songs to Favorites", color = appColors.onBackground, fontWeight = FontWeight.Bold) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Select where to add songs from:", color = appColors.onSurfaceVariant, fontSize = 13.sp)

                        Spacer(modifier = Modifier.height(6.dp))

                        // Source 1: Device Media
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(GlassSurface)
                                .border(1.dp, GlassBorder, RoundedCornerShape(12.dp))
                                .clickable {
                                    showAddSourcePicker = false
                                    showDevicePicker = true
                                }
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_library),
                                contentDescription = null,
                                tint = Color(0xFFFFB74D),
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text("Device Media", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                Text("Add local audio files stored on device", color = TextSecondary, fontSize = 12.sp)
                            }
                        }

                        // Source 2: Online Search
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(GlassSurface)
                                .border(1.dp, GlassBorder, RoundedCornerShape(12.dp))
                                .clickable {
                                    showAddSourcePicker = false
                                    onOpenSearch?.invoke(0L)
                                }
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_search),
                                contentDescription = null,
                                tint = appColors.primaryAccent,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text("Online Search", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                Text("Search YouTube Music catalog online", color = TextSecondary, fontSize = 12.sp)
                            }
                        }
                    }
                },
                confirmButton = {},
                dismissButton = {
                    Button(
                        onClick = { showAddSourcePicker = false },
                        colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent)
                    ) {
                        Text("Cancel", color = TextSecondary)
                    }
                }
            )
        }

        // Dialog 4: Device Songs Picker for Favorites
        if (showDevicePicker) {
            AlertDialog(
                onDismissRequest = { showDevicePicker = false },
                containerColor = if (appColors.isLight) appColors.surfaceLowest else Color(0xFF1E1E1E),
                title = { Text("Add Device Songs", color = appColors.onBackground, fontWeight = FontWeight.Bold) },
                text = {
                    Box(modifier = Modifier.fillMaxWidth().height(320.dp)) {
                        if (deviceSongs.isEmpty()) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text("No local device audio files found.", color = appColors.onSurfaceVariant, fontSize = 14.sp)
                            }
                        } else {
                            LazyColumn(modifier = Modifier.fillMaxSize()) {
                                items(deviceSongs, key = { track -> "dev_fav_${track.id}" }) { track ->
                                    val isAlreadyAdded = rawSongs.any { it.id == track.id }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable(enabled = !isAlreadyAdded) {
                                                viewModel.toggleLike(track)
                                                Toast.makeText(context, "Added '${track.title}' to Favorites", Toast.LENGTH_SHORT).show()
                                            }
                                            .padding(vertical = 10.dp, horizontal = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = track.title,
                                                color = if (isAlreadyAdded) appColors.onSurfaceVariant.copy(alpha = 0.5f) else appColors.onBackground,
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = track.artist,
                                                color = appColors.onSurfaceVariant.copy(alpha = if (isAlreadyAdded) 0.4f else 0.8f),
                                                fontSize = 12.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }

                                        if (isAlreadyAdded) {
                                            Text("✓ Added", color = appColors.primaryAccent.copy(alpha = 0.6f), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        } else {
                                            Icon(
                                                painter = painterResource(id = R.drawable.ic_plus),
                                                contentDescription = "Add",
                                                tint = appColors.primaryAccent,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                    HorizontalDivider(color = DividerColor, thickness = 0.5.dp)
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = { showDevicePicker = false },
                        colors = ButtonDefaults.buttonColors(containerColor = appColors.primaryAccent)
                    ) {
                        Text("Done", color = Color.White)
                    }
                }
            )
        }

        // Global Online Search Screen for adding songs to favorites/category with Universal Animation
        AnimatedVisibility(
            visible = showGlobalOnlineSearch,
            enter = fadeIn(animationSpec = tween(180)) + slideInVertically(animationSpec = tween(180)) { height -> height / 20 },
            exit = fadeOut(animationSpec = tween(140)) + slideOutVertically(animationSpec = tween(140)) { height -> height / 20 }
        ) {
            com.snitrix.snitify.ui.screens.SearchScreen(
                viewModel = viewModel,
                mode = com.snitrix.snitify.ui.screens.SearchScreenMode.GLOBAL,
                playlistId = null,
                onDismiss = {
                    showGlobalOnlineSearch = false
                }
            )
        }

        // Sort by ModalBottomSheet
        if (showSortDialog) {
            com.snitrix.snitify.ui.component.SortByBottomSheet(
                selectedKey = sortOption,
                onOptionSelected = {
                    sortOption = it
                    prefs.edit().putString("sort_category_${categoryType.name}", it).apply()
                },
                onDismiss = { showSortDialog = false }
            )
        }
    }
}
