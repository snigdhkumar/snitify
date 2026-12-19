package com.snitrix.snitify.ui.screens.onboarding

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.snitrix.snitify.R
import com.snitrix.snitify.ui.component.SearchErrorState
import com.snitrix.snitify.ui.component.SearchStatusView
import com.snitrix.snitify.ui.component.SpotifyArtistGridSkeleton
import com.snitrix.snitify.ui.screens.onboarding.components.ArtistCard
import com.snitrix.snitify.ui.screens.onboarding.components.StepHeader
import com.snitrix.snitify.ui.viewmodel.OnboardingArtist
import com.snitrix.snitify.ui.viewmodel.OnboardingViewModel
import com.snitrix.snitify.ui.viewmodel.interleaveArtistsByLanguages

private val SpotifyGreen = Color(0xFF1DB954)
private val DarkBackground = Color(0xFF121212)
private val CardBackground = Color(0xFF242424)
private val SpotifyEasing = CubicBezierEasing(0.3f, 0.0f, 0.0f, 1.0f)

@Composable
fun ArtistStep(
    viewModel: OnboardingViewModel,
    onBackClick: () -> Unit,
    onContinueClick: () -> Unit,
    onSkipClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val selectedArtists by viewModel.selectedArtists.collectAsState()
    val selectedArtistsOrdered by viewModel.selectedArtistsOrdered.collectAsState()
    val selectedLanguages by viewModel.selectedLanguages.collectAsState()
    val searchQuery by viewModel.artistSearchQuery.collectAsState()
    val searchResults by viewModel.searchResults.collectAsState()
    val isSearching by viewModel.isSearching.collectAsState()
    val searchErrorState by viewModel.searchErrorState.collectAsState()
    val suggestedArtists by viewModel.suggestedArtists.collectAsState()
    val isLoadingSuggestions by viewModel.isLoadingSuggestions.collectAsState()
    val activeFilter by viewModel.activeLanguageFilter.collectAsState()
    val selectedLanguagesOrdered by viewModel.selectedLanguagesOrdered.collectAsState()

    LaunchedEffect(Unit) {
        viewModel.loadInitialArtistSuggestions()
    }

    val focusManager = LocalFocusManager.current

    // Build filter chips list: "For You" (default) + user languages (including English directly)
    val filterChips = remember(selectedLanguages) {
        val list = mutableListOf("For You")
        list.addAll(selectedLanguages)
        if (!list.contains("English")) list.add("English")
        if (!list.contains("Hindi")) list.add("Hindi")
        list.distinct()
    }

    // Selected artists ALWAYS appear at the very top of the grid in order of selection,
    // followed by unselected artists interleaved in the order user selected the languages
    val displayArtists: List<OnboardingArtist> = remember(
        searchQuery,
        searchResults,
        activeFilter,
        suggestedArtists,
        selectedArtistsOrdered,
        selectedLanguagesOrdered
    ) {
        val selectedNames = selectedArtistsOrdered.map { it.name.lowercase().trim() }.toSet()

        val list = if (searchQuery.isNotBlank()) {
            val remaining = searchResults.filter { it.name.lowercase().trim() !in selectedNames }
            selectedArtistsOrdered + remaining
        } else if (activeFilter == "For You" || activeFilter == "All") {
            val remaining = suggestedArtists.filter { it.name.lowercase().trim() !in selectedNames }
            val orderedLangs = selectedLanguagesOrdered.ifEmpty { selectedLanguages.toList() }
            val interleaved = interleaveArtistsByLanguages(remaining, orderedLangs)
            selectedArtistsOrdered + interleaved
        } else {
            val remaining = suggestedArtists.filter {
                it.category.equals(activeFilter, ignoreCase = true) && it.name.lowercase().trim() !in selectedNames
            }
            selectedArtistsOrdered + remaining
        }
        list.distinctBy { it.name.lowercase().trim() }
    }

    val appColors = com.snitrix.snitify.ui.theme.LocalAppThemeColors.current

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(appColors.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            // Unified Top Header: Title + Skip Button aligned together directly below status bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 16.dp, top = 2.dp, bottom = 4.dp)
            ) {
                Text(
                    text = "Choose 3 or more\nartists you like.",
                    color = appColors.onBackground,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    lineHeight = 34.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 60.dp)
                )

                Text(
                    text = "Skip",
                    color = appColors.onSurfaceVariant,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .clip(CircleShape)
                        .clickable { onSkipClick() }
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Spotify-Style White Capsule Live Search Bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .heightIn(min = AppDimens.SearchPillMinHeight)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (appColors.isLight) appColors.surfaceLowest else Color.White)
                    .border(
                        1.dp,
                        if (appColors.isLight) appColors.divider else Color.Transparent,
                        RoundedCornerShape(12.dp)
                    )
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
                        modifier = Modifier.size(22.dp)
                    )

                    Spacer(modifier = Modifier.width(10.dp))

                    Box(modifier = Modifier.weight(1f)) {
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = "Search",
                                color = Color(0xFF535353),
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }

                        BasicTextField(
                            value = searchQuery,
                            onValueChange = { viewModel.setArtistSearchQuery(it) },
                            singleLine = true,
                            textStyle = TextStyle(
                                color = Color.Black,
                                fontSize = 15.sp,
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
                            contentDescription = "Clear search",
                            tint = Color(0xFF121212),
                            modifier = Modifier
                                .size(20.dp)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) {
                                    viewModel.setArtistSearchQuery("")
                                }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Horizontal Filter Chips ("For You", "Hindi", "International", etc.)
            if (searchQuery.isBlank() && filterChips.size > 1) {
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filterChips) { filter ->
                        val isSelected = (activeFilter == filter) || (filter == "For You" && activeFilter == "All")
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .background(if (isSelected) appColors.primaryAccent else appColors.surface)
                                .border(
                                    width = 1.dp,
                                    color = if (isSelected) appColors.primaryAccent else appColors.divider,
                                    shape = RoundedCornerShape(20.dp)
                                )
                                .clickable {
                                    if (filter == "For You") {
                                        viewModel.setActiveLanguageFilter("All")
                                    } else {
                                        viewModel.setActiveLanguageFilter(filter)
                                    }
                                }
                                .padding(horizontal = 18.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = filter,
                                color = if (isSelected) Color.White else appColors.onBackground,
                                fontSize = 14.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
            }

            // 3-Column Dynamic Artist Grid
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                if (displayArtists.isEmpty()) {
                    if (isSearching) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(
                                color = SpotifyGreen,
                                strokeWidth = 3.dp,
                                modifier = Modifier.size(36.dp)
                            )
                        }
                    } else if (isLoadingSuggestions) {
                        SpotifyArtistGridSkeleton(
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    } else if (searchErrorState != SearchErrorState.NONE) {
                        SearchStatusView(
                            state = searchErrorState,
                            searchQuery = searchQuery,
                            onRetry = { viewModel.retryArtistSearch() },
                            isSearching = isSearching
                        )
                    } else if (searchQuery.isNotBlank()) {
                        SearchStatusView(
                            state = SearchErrorState.EMPTY_RESULTS,
                            searchQuery = searchQuery,
                            onRetry = { viewModel.retryArtistSearch() }
                        )
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = AppDimens.ArtistGridMinCellWidth),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 4.dp,
                            bottom = 120.dp
                        ),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        itemsIndexed(
                            items = displayArtists,
                            key = { _, artist -> artist.name.lowercase().trim() }
                        ) { _, artist ->
                            ArtistCard(
                                name = artist.name,
                                imageUrl = artist.imageUrl,
                                isSelected = selectedArtists.contains(artist.name),
                                onSelect = {
                                    viewModel.toggleArtist(artist)
                                }
                            )
                        }
                    }
                }
            }
        }

        // Spotify Floating Bottom Action Bar
        // HIDDEN until 3 or more artists are selected, animating in with Spotify Encore curve
        AnimatedVisibility(
            visible = selectedArtists.size >= 3,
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
                        onClick = onContinueClick,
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
