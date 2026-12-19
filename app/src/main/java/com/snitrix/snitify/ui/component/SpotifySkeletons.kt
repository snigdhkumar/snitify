package com.snitrix.snitify.ui.component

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.snitrix.snitify.ui.theme.AppDimens

/**
 * Universal Spotify-grade tracklist shimmer skeleton.
 * Used across tracklists, artist/language results, playlists, and category screens.
 */
@Composable
fun SpotifyTrackListSkeleton(
    itemCount: Int = 8,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 140.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        userScrollEnabled = false
    ) {
        items(itemCount) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Square cover thumbnail placeholder
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .shimmerBackground(RoundedCornerShape(8.dp))
                )

                Spacer(modifier = Modifier.width(14.dp))

                // Title & Subtitle line placeholders
                Column(modifier = Modifier.weight(1f)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.62f)
                            .height(14.dp)
                            .shimmerBackground(RoundedCornerShape(4.dp))
                    )
                    Spacer(modifier = Modifier.height(7.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.38f)
                            .height(11.dp)
                            .shimmerBackground(RoundedCornerShape(4.dp))
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                // 3-dot options placeholder
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .shimmerBackground(CircleShape)
                )
            }
        }
    }
}

/**
 * Universal Spotify-grade 3-column circular artist avatar shimmer skeleton.
 * Used in artist selection / onboarding screens.
 */
@Composable
fun SpotifyArtistGridSkeleton(
    itemCount: Int = 9,
    modifier: Modifier = Modifier
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = AppDimens.ArtistGridMinCellWidth),
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 8.dp, bottom = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        userScrollEnabled = false
    ) {
        items(itemCount) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(86.dp)
                        .shimmerBackground(CircleShape)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .width(62.dp)
                        .height(12.dp)
                        .shimmerBackground(RoundedCornerShape(4.dp))
                )
            }
        }
    }
}
