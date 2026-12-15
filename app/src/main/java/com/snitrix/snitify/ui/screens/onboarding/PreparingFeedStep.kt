package com.snitrix.snitify.ui.screens.onboarding

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.snitrix.snitify.ui.viewmodel.OnboardingViewModel
import kotlinx.coroutines.delay

private val SpotifyGreen = Color(0xFF1DB954)
private val DarkBackground = Color(0xFF121212)
private val SubtitleText = Color(0xFFA7A7A7)

@Composable
fun PreparingFeedStep(
    viewModel: OnboardingViewModel,
    onFinishOnboarding: () -> Unit,
    modifier: Modifier = Modifier
) {
    val selectedArtists by viewModel.selectedArtists.collectAsState()
    val selectedArtistMap by viewModel.selectedArtistMap.collectAsState()

    // Automatically transition to the home screen after setting up the feed
    LaunchedEffect(Unit) {
        delay(2200)
        onFinishOnboarding()
    }

    val appColors = com.snitrix.snitify.ui.theme.LocalAppThemeColors.current
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(appColors.background)
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        // FacePile: overlapping circular avatars of chosen artists
        if (selectedArtists.isNotEmpty()) {
            val displayArtists = selectedArtists.take(4)
            val extraCount = selectedArtists.size - displayArtists.size
            val totalItems = displayArtists.size + if (extraCount > 0) 1 else 0
            val avatarSize = 72.dp
            val stepSize = 50.dp
            val totalWidth = avatarSize + (stepSize * (totalItems - 1).coerceAtLeast(0))

            Box(
                modifier = Modifier
                    .width(totalWidth)
                    .height(avatarSize),
                contentAlignment = Alignment.CenterStart
            ) {
                displayArtists.forEachIndexed { index, artistName ->
                    val thumbUrl = selectedArtistMap[artistName]
                    Box(
                        modifier = Modifier
                            .offset(x = stepSize * index)
                            .size(avatarSize)
                            .clip(CircleShape)
                            .border(3.dp, appColors.background, CircleShape)
                            .background(appColors.surface),
                        contentAlignment = Alignment.Center
                    ) {
                        if (!thumbUrl.isNullOrEmpty()) {
                            AsyncImage(
                                model = thumbUrl,
                                contentDescription = artistName,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Text(
                                text = artistName.firstOrNull()?.uppercase() ?: "?",
                                color = appColors.onBackground,
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                if (extraCount > 0) {
                    Box(
                        modifier = Modifier
                            .offset(x = stepSize * displayArtists.size)
                            .size(avatarSize)
                            .clip(CircleShape)
                            .border(3.dp, appColors.background, CircleShape)
                            .background(appColors.surfaceHigh),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "+$extraCount",
                            color = appColors.onBackground,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(36.dp))
        }

        // Spotify "Great picks!" title
        Text(
            text = "Great picks!",
            color = appColors.onBackground,
            fontSize = 30.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Subtitle
        Text(
            text = "We're setting up your music feed based on what you love.",
            color = SubtitleText,
            fontSize = 15.sp,
            fontWeight = FontWeight.Normal,
            textAlign = TextAlign.Center,
            lineHeight = 22.sp,
            modifier = Modifier.padding(horizontal = 16.dp)
        )

        Spacer(modifier = Modifier.height(48.dp))

        // Spotify-style 3-dot pulsing loader
        PulsingThreeDots()
    }
}

@Composable
private fun PulsingThreeDots() {
    val infiniteTransition = rememberInfiniteTransition(label = "pulse")

    val dot1Scale by infiniteTransition.animateFloat(
        initialValue = 0.5f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dot1"
    )

    val dot2Scale by infiniteTransition.animateFloat(
        initialValue = 0.5f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(600, delayMillis = 200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dot2"
    )

    val dot3Scale by infiniteTransition.animateFloat(
        initialValue = 0.5f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(600, delayMillis = 400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dot3"
    )

    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(12.dp)
                .scale(dot1Scale)
                .clip(CircleShape)
                .background(SpotifyGreen)
        )
        Box(
            modifier = Modifier
                .size(12.dp)
                .scale(dot2Scale)
                .clip(CircleShape)
                .background(SpotifyGreen)
        )
        Box(
            modifier = Modifier
                .size(12.dp)
                .scale(dot3Scale)
                .clip(CircleShape)
                .background(SpotifyGreen)
        )
    }
}
