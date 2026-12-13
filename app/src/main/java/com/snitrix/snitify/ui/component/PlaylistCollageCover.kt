package com.snitrix.snitify.ui.component

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import com.snitrix.snitify.data.model.Song

@Composable
fun PlaylistCollageCover(
    logoPath: String? = null,
    songs: List<Song> = emptyList(),
    modifier: Modifier = Modifier
) {
    // Shimmer animation — always declared unconditionally (used when no covers available)
    val infiniteTransition = rememberInfiniteTransition(label = "collageSkeleton")
    val shimmerAlpha by infiniteTransition.animateFloat(
        initialValue = 0.3f,
        targetValue = 0.7f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 750, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "collageShimmerAlpha"
    )

    val customLogo = logoPath.takeIf { !it.isNullOrEmpty() }

    // Extract covers from songs for playlist thumbnail grid
    val coverList = remember(songs) {
        songs
            .mapNotNull { song ->
                val cover = song.finalCover
                when (cover) {
                    is Int -> if (cover != com.snitrix.snitify.R.drawable.encore_icon_track_24) cover else null
                    is String -> if (cover.isNotBlank() && cover != "null" && cover != "defaultthumbnail") cover else null
                    else -> cover
                }
            }
            .take(4)
    }

    Box(
        modifier = modifier.background(Color(0xFF222222)),
        contentAlignment = Alignment.Center
    ) {
        when {
            customLogo != null -> {
                SpotifyAsyncImage(
                    model = customLogo,
                    contentDescription = "Playlist Cover",
                    contentScale = ContentScale.Crop,
                    shape = androidx.compose.ui.graphics.RectangleShape,
                    modifier = Modifier.fillMaxSize()
                )
            }
            songs.size >= 4 && coverList.isNotEmpty() -> {
                val c0 = coverList.getOrNull(0) ?: coverList.first()
                val c1 = coverList.getOrNull(1) ?: c0
                val c2 = coverList.getOrNull(2) ?: c0
                val c3 = coverList.getOrNull(3) ?: c0
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(modifier = Modifier.weight(1f)) {
                        SpotifyAsyncImage(
                            model = c0,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            shape = androidx.compose.ui.graphics.RectangleShape,
                            modifier = Modifier.weight(1f).fillMaxHeight()
                        )
                        SpotifyAsyncImage(
                            model = c1,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            shape = androidx.compose.ui.graphics.RectangleShape,
                            modifier = Modifier.weight(1f).fillMaxHeight()
                        )
                    }
                    Row(modifier = Modifier.weight(1f)) {
                        SpotifyAsyncImage(
                            model = c2,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            shape = androidx.compose.ui.graphics.RectangleShape,
                            modifier = Modifier.weight(1f).fillMaxHeight()
                        )
                        SpotifyAsyncImage(
                            model = c3,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            shape = androidx.compose.ui.graphics.RectangleShape,
                            modifier = Modifier.weight(1f).fillMaxHeight()
                        )
                    }
                }
            }
            coverList.isNotEmpty() -> {
                SpotifyAsyncImage(
                    model = coverList.first(),
                    contentDescription = "Playlist Cover",
                    contentScale = ContentScale.Crop,
                    shape = androidx.compose.ui.graphics.RectangleShape,
                    modifier = Modifier.fillMaxSize()
                )
            }
            songs.isNotEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .shimmerBackground(androidx.compose.ui.graphics.RectangleShape)
                )
            }
            else -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            androidx.compose.ui.graphics.Brush.linearGradient(
                                listOf(
                                    com.snitrix.snitify.ui.theme.SpotifyPlaylistDefaultTop,
                                    com.snitrix.snitify.ui.theme.SpotifyPlaylistDefaultBottom
                                )
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    androidx.compose.material3.Icon(
                        painter = androidx.compose.ui.res.painterResource(id = com.snitrix.snitify.R.drawable.ic_library),
                        contentDescription = "Default Playlist Cover",
                        tint = Color.White,
                        modifier = Modifier.fillMaxSize(0.45f)
                    )
                }
            }
        }
    }
}
