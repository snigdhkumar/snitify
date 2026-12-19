package com.snitrix.snitify.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import com.snitrix.snitify.ui.theme.AppDimens
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import com.snitrix.snitify.ui.screens.onboarding.components.ArtistCard
import com.snitrix.snitify.ui.viewmodel.OnboardingArtist
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber

private val SpotifyGreen = Color(0xFF1DB954)
private val DarkBackground = Color(0xFF121212)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpotifyArtistPickerBottomSheet(
    initialSelectedArtists: Set<String>,
    artistImagesMap: Map<String, String>,
    userLanguages: List<String> = emptyList(),
    onSave: (selectedArtists: Set<String>, newImageMap: Map<String, String>) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val cacheManager = remember(context) { ArtistPoolCacheManager(context) }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedArtists by remember { mutableStateOf(initialSelectedArtists.toMutableSet()) }
    val newImages = remember { artistImagesMap.toMutableMap() }

    var searchQuery by remember { mutableStateOf("") }
    var searchResults by remember { mutableStateOf<List<OnboardingArtist>>(emptyList()) }
    var isSearching by remember { mutableStateOf(false) }

    // Synchronously seed initial list from disk cache (0 ms instant UI)
    val cachedInitial = remember { cacheManager.loadCache() }
    var suggestedArtists by remember { mutableStateOf(cachedInitial) }
    var isLoadingSuggestions by remember { mutableStateOf(cachedInitial.isEmpty()) }

    var selectedFilterChip by remember { mutableStateOf("All") }
    val filterChips = remember(userLanguages) {
        val langs = userLanguages.ifEmpty { listOf("Hindi", "English") }
        listOf("All") + langs
    }

    val coroutineScope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current

    // Fast background parallel discovery if cache has few items
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            val list = mutableListOf<OnboardingArtist>()
            val seen = mutableSetOf<String>()

            // 1. Add already-selected artists first
            for (artistName in initialSelectedArtists) {
                if (seen.add(artistName.lowercase().trim())) {
                    list.add(
                        OnboardingArtist(
                            name = artistName,
                            imageUrl = artistImagesMap[artistName] ?: "",
                            channelId = "init_${artistName.hashCode()}",
                            category = "Selected"
                        )
                    )
                }
            }

            // 2. Include existing disk cache items
            for (cached in cachedInitial) {
                if (seen.add(cached.name.lowercase().trim())) {
                    list.add(cached)
                }
            }

            // 3. If cache is sparse (< 25 artists), fetch in parallel using "<Language> Singers"
            if (list.size < 25) {
                val langs = userLanguages.ifEmpty { listOf("Hindi", "English") }
                val discovered = coroutineScope {
                    langs.map { lang ->
                        async {
                            val langArtists = mutableListOf<OnboardingArtist>()
                            try {
                                val res = YouTube.search("$lang Singers", YouTube.SearchFilter.FILTER_ARTIST).getOrNull()
                                val items = res?.items?.filterIsInstance<ArtistItem>() ?: emptyList()
                                for (item in items) {
                                    langArtists.add(
                                        OnboardingArtist(
                                            name = item.title,
                                            imageUrl = item.thumbnail ?: "",
                                            channelId = item.id,
                                            category = lang
                                        )
                                    )
                                }
                            } catch (e: Exception) {
                                Timber.e(e, "Error fetching singers for language: $lang")
                            }
                            langArtists
                        }
                    }.awaitAll().flatten()
                }

                for (artist in discovered) {
                    if (seen.add(artist.name.lowercase().trim())) {
                        list.add(artist)
                    }
                }

                // Fallback top seeds if still needed
                if (list.size < 15) {
                    val seeds = listOf("Arijit Singh", "Taylor Swift", "The Weeknd", "Diljit Dosanjh", "Shreya Ghoshal", "Coldplay", "KK", "Pritam")
                        .filter { !seen.contains(it.lowercase().trim()) }
                    val seedResults = coroutineScope {
                        seeds.map { seedName ->
                            async {
                                try {
                                    val res = YouTube.search(seedName, YouTube.SearchFilter.FILTER_ARTIST).getOrNull()
                                    val items = res?.items?.filterIsInstance<ArtistItem>() ?: emptyList()
                                    items.map { item ->
                                        OnboardingArtist(
                                            name = item.title,
                                            imageUrl = item.thumbnail ?: "",
                                            channelId = item.id,
                                            category = "Featured"
                                        )
                                    }
                                } catch (_: Exception) {
                                    emptyList()
                                }
                            }
                        }.awaitAll().flatten()
                    }

                    for (artist in seedResults) {
                        if (seen.add(artist.name.lowercase().trim())) {
                            list.add(artist)
                        }
                    }
                }

                // Persist all discovered artists to disk cache
                cacheManager.saveArtists(list)
            }

            withContext(Dispatchers.Main) {
                suggestedArtists = list
                isLoadingSuggestions = false
            }
        }
    }

    // Debounced search with local cache fallback
    var searchJob by remember { mutableStateOf<Job?>(null) }
    fun onQueryChange(query: String) {
        searchQuery = query
        searchJob?.cancel()
        if (query.isBlank()) {
            searchResults = emptyList()
            isSearching = false
            return
        }

        // Instant local search in cache
        val localMatches = suggestedArtists.filter {
            it.name.contains(query.trim(), ignoreCase = true)
        }
        if (localMatches.isNotEmpty()) {
            searchResults = localMatches
        }

        searchJob = coroutineScope.launch {
            delay(350)
            isSearching = true
            val results = withContext(Dispatchers.IO) {
                try {
                    val res = YouTube.search(query.trim(), YouTube.SearchFilter.FILTER_ARTIST).getOrNull()
                    val remote = res?.items?.filterIsInstance<ArtistItem>()?.map { item ->
                        OnboardingArtist(
                            name = item.title,
                            imageUrl = item.thumbnail ?: "",
                            channelId = item.id,
                            category = "Search"
                        )
                    }?.distinctBy { it.name.lowercase().trim() } ?: emptyList()

                    if (remote.isNotEmpty()) {
                        // Persist searched artists to disk cache so they appear in future queries
                        cacheManager.saveArtists(remote)
                    }
                    (localMatches + remote).distinctBy { it.name.lowercase().trim() }
                } catch (_: Exception) {
                    localMatches
                }
            }
            searchResults = results
            isSearching = false
        }
    }

    // Filtered display list
    val displayArtists = remember(searchQuery, searchResults, suggestedArtists, selectedFilterChip) {
        if (searchQuery.isNotBlank()) {
            searchResults
        } else if (selectedFilterChip == "All") {
            suggestedArtists
        } else {
            suggestedArtists.filter {
                it.category.equals(selectedFilterChip, ignoreCase = true) ||
                it.category == "Selected" ||
                selectedArtists.contains(it.name)
            }
        }
    }

    val appColors = com.snitrix.snitify.ui.theme.LocalAppThemeColors.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = if (appColors.isLight) appColors.surfaceLowest else DarkBackground,
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(vertical = 12.dp)
                    .width(40.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color(0xFF555555))
            )
        },
        modifier = Modifier.fillMaxHeight(0.92f)
    ) {
        TransparentDialogSystemBars()

        Column(
            modifier = Modifier.fillMaxSize()
        ) {
            // ── Top Header & Controls Area ─────────────────────────
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Add or remove artists",
                        color = appColors.onBackground,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Text(
                        text = "${selectedArtists.size} selected",
                        color = appColors.onSurfaceVariant,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Sticky Search Bar
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 46.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.White)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.encore_icon_search_24),
                            contentDescription = "Search",
                            tint = Color(0xFF121212),
                            modifier = Modifier.size(20.dp)
                        )

                        Spacer(modifier = Modifier.width(10.dp))

                        Box(modifier = Modifier.weight(1f)) {
                            if (searchQuery.isEmpty()) {
                                Text(
                                    text = "Search for artists",
                                    color = Color(0xFF757575),
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }

                            BasicTextField(
                                value = searchQuery,
                                onValueChange = { onQueryChange(it) },
                                singleLine = true,
                                textStyle = TextStyle(
                                    color = Color.Black,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                cursorBrush = SolidColor(SpotifyGreen),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        if (searchQuery.isNotEmpty()) {
                            Icon(
                                painter = painterResource(id = R.drawable.encore_icon_clear_24),
                                contentDescription = "Clear",
                                tint = Color(0xFF121212),
                                modifier = Modifier
                                    .size(18.dp)
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) {
                                        onQueryChange("")
                                    }
                            )
                        }
                    }
                }

                // Filter Chips Row (Only when not actively searching)
                if (searchQuery.isBlank() && filterChips.size > 1) {
                    Spacer(modifier = Modifier.height(12.dp))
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

                Spacer(modifier = Modifier.height(14.dp))
            }

            // ── 3-Column Artist Grid ───────────────────────────────
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
            ) {
                if (isSearching || (isLoadingSuggestions && displayArtists.isEmpty())) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            color = SpotifyGreen,
                            strokeWidth = 3.dp,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                } else if (displayArtists.isEmpty() && searchQuery.isNotBlank()) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No artists found for \"$searchQuery\"",
                            color = Color(0xFFB3B3B3),
                            fontSize = 14.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = AppDimens.ArtistGridMinCellWidth),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(top = 4.dp, bottom = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        itemsIndexed(
                            items = displayArtists,
                            key = { index, artist ->
                                val channel = artist.channelId.ifBlank { "c" }
                                "${channel}_${artist.name}_$index"
                            }
                        ) { _, artist ->
                            val isSelected = selectedArtists.contains(artist.name)
                            ArtistCard(
                                name = artist.name,
                                imageUrl = artist.imageUrl.ifBlank { artistImagesMap[artist.name] ?: "" },
                                isSelected = isSelected,
                                onSelect = {
                                    val updated = selectedArtists.toMutableSet()
                                    if (isSelected) {
                                        updated.remove(artist.name)
                                        newImages.remove(artist.name)
                                    } else {
                                        updated.add(artist.name)
                                        if (artist.imageUrl.isNotBlank()) {
                                            newImages[artist.name] = artist.imageUrl
                                        }
                                    }
                                    selectedArtists = updated
                                }
                            )
                        }
                    }
                }
            }

            // ── Bottom "Done" Action Bar (Edge-to-edge with navigation bar padding) ──
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF161616))
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                Button(
                    onClick = {
                        onSave(selectedArtists, newImages)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SpotifyGreen,
                        contentColor = Color.Black
                    ),
                    shape = RoundedCornerShape(32.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                ) {
                    Text(
                        text = "Done",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.Black
                    )
                }
            }
        }
    }
}
