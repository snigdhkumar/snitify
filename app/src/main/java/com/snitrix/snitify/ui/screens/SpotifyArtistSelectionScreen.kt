package com.snitrix.snitify.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import com.snitrix.snitify.ui.theme.AppDimens
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.innertube.YouTube
import com.metrolist.innertube.models.ArtistItem
import com.snitrix.snitify.R
import com.snitrix.snitify.data.repository.ArtistPoolCacheManager
import com.snitrix.snitify.ui.component.SearchErrorState
import com.snitrix.snitify.ui.component.SearchStatusView
import com.snitrix.snitify.ui.component.SpotifyArtistGridSkeleton
import com.snitrix.snitify.ui.screens.onboarding.components.ArtistCard
import com.snitrix.snitify.ui.viewmodel.OnboardingArtist
import com.snitrix.snitify.ui.viewmodel.interleaveArtistsByLanguages
import com.snitrix.snitify.utils.NetworkHelper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

private val SpotifyGreen = Color(0xFF1DB954)
private val DarkBackground = Color(0xFF121212)
private val SpotifyEasing = CubicBezierEasing(0.3f, 0.0f, 0.0f, 1.0f)

/**
 * Dedicated full-screen artist selection and management screen for the Home section.
 * Provides identical Spotify-style visual design, instant cache loading, strict language filtering,
 * and reliable edge-to-edge system bar support.
 */
@Composable
fun SpotifyArtistSelectionScreen(
    initialSelectedArtists: Set<String>,
    artistImagesMap: Map<String, String>,
    userLanguages: List<String> = emptyList(),
    onSave: (selectedArtists: Set<String>, newImageMap: Map<String, String>) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onDismiss() }

    val context = LocalContext.current
    val cacheManager = remember(context) { ArtistPoolCacheManager(context) }

    var selectedArtists by remember { mutableStateOf(initialSelectedArtists.toMutableSet()) }
    var selectedArtistsOrdered by remember {
        mutableStateOf(
            initialSelectedArtists.map {
                OnboardingArtist(
                    name = it,
                    imageUrl = artistImagesMap[it] ?: "",
                    category = "Selected"
                )
            }
        )
    }
    val newImages = remember { artistImagesMap.toMutableMap() }

    // Instant local disk cache load (0 ms latency)
    val cachedInitial = remember { cacheManager.loadCache() }
    var suggestedArtists by remember { mutableStateOf(cachedInitial) }
    var isLoadingSuggestions by remember { mutableStateOf(cachedInitial.isEmpty()) }

    var searchQuery by remember { mutableStateOf("") }
    var searchJob by remember { mutableStateOf<Job?>(null) }
    var searchResults by remember { mutableStateOf<List<OnboardingArtist>>(emptyList()) }
    var isSearching by remember { mutableStateOf(false) }
    var searchErrorState by remember { mutableStateOf(SearchErrorState.NONE) }

    var selectedFilterChip by remember { mutableStateOf("All") }
    val filterChips = remember(userLanguages) {
        val langs = userLanguages.ifEmpty { listOf("Hindi", "English") }
        listOf("All") + langs
    }

    // Load and discover artists for user languages using unified cache manager
    LaunchedEffect(userLanguages) {
        withContext(Dispatchers.IO) {
            val list = cacheManager.getOrFetchArtistsForLanguages(userLanguages)
            withContext(Dispatchers.Main) {
                suggestedArtists = list
                isLoadingSuggestions = false
            }
        }
    }

    // Instant local search + debounced YouTube search with network awareness
    LaunchedEffect(searchQuery) {
        val q = searchQuery.trim()
        if (q.isBlank()) {
            searchResults = emptyList()
            isSearching = false
            searchErrorState = SearchErrorState.NONE
        } else {
            // Instantly show matching known artists (0ms) so UI NEVER flashes "not found"
            isSearching = true
            searchErrorState = SearchErrorState.NONE
            val localMatches = (suggestedArtists + cachedInitial)
                .filter { it.name.contains(q, ignoreCase = true) }
                .distinctBy { it.name.lowercase().trim() }
            searchResults = localMatches

            searchJob?.cancel()
            searchJob = launch(Dispatchers.IO) {
                delay(350)

                // 1. Check if network is available
                if (!NetworkHelper.isNetworkAvailable(context)) {
                    withContext(Dispatchers.Main) {
                        isSearching = false
                        if (localMatches.isEmpty()) {
                            searchErrorState = SearchErrorState.NO_INTERNET
                        }
                    }
                    return@launch
                }

                val slowTimer = launch {
                    delay(5000)
                    if (isSearching) {
                        withContext(Dispatchers.Main) {
                            searchErrorState = SearchErrorState.SLOW_INTERNET
                        }
                    }
                }

                try {
                    val res = withTimeout(12000) {
                        YouTube.search(q, YouTube.SearchFilter.FILTER_ARTIST).getOrNull()
                    }
                    slowTimer.cancel()

                    val items = res?.items?.filterIsInstance<ArtistItem>() ?: emptyList()
                    val onlineResults = items.map {
                        OnboardingArtist(
                            name = it.title,
                            imageUrl = it.thumbnail ?: "",
                            channelId = it.id,
                            category = "Artist"
                        )
                    }

                    if (onlineResults.isNotEmpty()) {
                        cacheManager.saveArtists(onlineResults)
                    }

                    val combined = (localMatches + onlineResults).distinctBy { it.name.lowercase().trim() }
                    withContext(Dispatchers.Main) {
                        searchResults = combined
                        isSearching = false
                        if (combined.isEmpty()) {
                            searchErrorState = SearchErrorState.EMPTY_RESULTS
                        } else {
                            searchErrorState = SearchErrorState.NONE
                        }
                    }
                } catch (e: CancellationException) {
                    slowTimer.cancel()
                    throw e
                } catch (e: Throwable) {
                    slowTimer.cancel()
                    withContext(Dispatchers.Main) {
                        isSearching = false
                        if (localMatches.isEmpty()) {
                            if (NetworkHelper.isNetworkException(e) || !NetworkHelper.isNetworkAvailable(context)) {
                                searchErrorState = SearchErrorState.NO_INTERNET
                            } else if (NetworkHelper.isTimeoutException(e)) {
                                searchErrorState = SearchErrorState.SLOW_INTERNET
                            } else {
                                searchErrorState = SearchErrorState.EMPTY_RESULTS
                            }
                        } else {
                            searchErrorState = SearchErrorState.NONE
                        }
                    }
                }
            }
        }
    }

    // Selected artists ALWAYS appear at the very top based on when they were selected
    val displayArtists = remember(suggestedArtists, selectedFilterChip, searchQuery, searchResults, selectedArtistsOrdered, userLanguages) {
        val selectedNames = selectedArtistsOrdered.map { it.name.lowercase().trim() }.toSet()

        if (searchQuery.isNotBlank()) {
            val remaining = searchResults.filter { it.name.lowercase().trim() !in selectedNames }
            selectedArtistsOrdered + remaining
        } else if (selectedFilterChip == "All") {
            val remaining = suggestedArtists.filter { it.name.lowercase().trim() !in selectedNames }
            val interleaved = interleaveArtistsByLanguages(remaining, userLanguages)
            selectedArtistsOrdered + interleaved
        } else {
            val remaining = suggestedArtists.filter {
                it.category.equals(selectedFilterChip, ignoreCase = true) && it.name.lowercase().trim() !in selectedNames
            }
            selectedArtistsOrdered + remaining
        }
    }

    val appColors = com.snitrix.snitify.ui.theme.LocalAppThemeColors.current

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(appColors.background)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // ── Top Navigation & Title Bar ─────────────────────────
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .clickable { onDismiss() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_back),
                            contentDescription = "Back",
                            tint = appColors.onBackground,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Text(
                        text = "Choose artists",
                        color = appColors.onBackground,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )

                    Text(
                        text = "${selectedArtists.size} selected",
                        color = appColors.onSurfaceVariant,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                // ── Sticky Capsule Search Bar ────────────────────────
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 46.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (appColors.isLight) appColors.surfaceLowest else Color.White)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.encore_icon_search_24),
                        contentDescription = "Search",
                        tint = Color(0xFF121212),
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        textStyle = TextStyle(color = Color.Black, fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                        cursorBrush = SolidColor(SpotifyGreen),
                        decorationBox = { innerTextField ->
                            if (searchQuery.isEmpty()) {
                                Text(
                                    text = "Search artists...",
                                    color = Color(0xFF535353),
                                    fontSize = 14.sp
                                )
                            }
                            innerTextField()
                        }
                    )
                    if (searchQuery.isNotEmpty()) {
                        Icon(
                            painter = painterResource(id = R.drawable.encore_icon_clear_24),
                            contentDescription = "Clear",
                            tint = Color(0xFF121212),
                            modifier = Modifier
                                .size(18.dp)
                                .clickable { searchQuery = "" }
                        )
                    }
                }

                // Filter Chips Row
                if (filterChips.size > 1) {
                    Spacer(modifier = Modifier.height(14.dp))
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(filterChips) { chip ->
                            val isSelected = selectedFilterChip == chip
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(if (isSelected) appColors.primaryAccent else appColors.surface)
                                    .clickable { selectedFilterChip = chip }
                                    .padding(horizontal = 14.dp, vertical = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = chip,
                                    color = if (isSelected) Color.White else appColors.onBackground,
                                    fontSize = 12.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // ── 3-Column Dynamic Artist Grid ───────────────────────
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                if (displayArtists.isEmpty()) {
                    if (isLoadingSuggestions || isSearching) {
                        SpotifyArtistGridSkeleton()
                    } else if (searchErrorState != SearchErrorState.NONE) {
                        SearchStatusView(
                            state = searchErrorState,
                            searchQuery = searchQuery,
                            onRetry = {
                                val q = searchQuery
                                searchQuery = ""
                                searchQuery = q
                            },
                            isSearching = isSearching
                        )
                    } else if (searchQuery.isNotBlank()) {
                        SearchStatusView(
                            state = SearchErrorState.EMPTY_RESULTS,
                            searchQuery = searchQuery,
                            onRetry = {}
                        )
                    } else {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "No artists available for this filter",
                                color = Color(0xFFB3B3B3),
                                fontSize = 14.sp,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = AppDimens.ArtistGridMinCellWidth),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(top = 4.dp, bottom = 120.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        itemsIndexed(
                            items = displayArtists,
                            key = { _, artist ->
                                val channel = artist.channelId.ifBlank { "c" }
                                "${channel}_${artist.name}"
                            }
                        ) { _, artist ->
                            val isSelected = selectedArtists.contains(artist.name)
                            ArtistCard(
                                name = artist.name,
                                imageUrl = artist.imageUrl.ifBlank { artistImagesMap[artist.name] ?: "" },
                                isSelected = isSelected,
                                onSelect = {
                                    val updatedSet = selectedArtists.toMutableSet()
                                    val updatedOrdered = selectedArtistsOrdered.toMutableList()
                                    if (isSelected) {
                                        updatedSet.remove(artist.name)
                                        newImages.remove(artist.name)
                                        updatedOrdered.removeAll { it.name.equals(artist.name, ignoreCase = true) }
                                    } else {
                                        updatedSet.add(artist.name)
                                        val img = artist.imageUrl.ifBlank { artistImagesMap[artist.name] ?: "" }
                                        if (img.isNotBlank()) {
                                            newImages[artist.name] = img
                                        }
                                        updatedOrdered.removeAll { it.name.equals(artist.name, ignoreCase = true) }
                                        updatedOrdered.add(artist.copy(imageUrl = img, category = "Selected"))
                                    }
                                    selectedArtists = updatedSet
                                    selectedArtistsOrdered = updatedOrdered
                                }
                            )
                        }
                    }
                }
            }
        }

        // ── Spotify Floating Bottom "Done" Action Bar ────────────────
        AnimatedVisibility(
            visible = selectedArtists.isNotEmpty(),
            enter = slideInVertically(
                initialOffsetY = { it },
                animationSpec = tween(300, easing = SpotifyEasing)
            ) + fadeIn(animationSpec = tween(200)),
            exit = slideOutVertically(
                targetOffsetY = { it },
                animationSpec = tween(250, easing = SpotifyEasing)
            ) + fadeOut(animationSpec = tween(150)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                appColors.background.copy(alpha = 0.88f),
                                appColors.background
                            )
                        )
                    )
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 20.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "${selectedArtists.size} SELECTED",
                        color = appColors.onBackground,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.4.sp,
                        modifier = Modifier.padding(bottom = 10.dp)
                    )

                    Button(
                        onClick = {
                            onSave(selectedArtists, newImages)
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (appColors.isLight) appColors.primaryAccent else Color.White,
                            contentColor = if (appColors.isLight) Color.White else Color.Black
                        ),
                        shape = RoundedCornerShape(32.dp),
                        modifier = Modifier
                            .widthIn(min = 140.dp)
                            .heightIn(min = AppDimens.ButtonMinHeight)
                    ) {
                        Text(
                            text = "Done",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (appColors.isLight) Color.White else Color.Black
                        )
                    }
                }
            }
        }
    }
}
