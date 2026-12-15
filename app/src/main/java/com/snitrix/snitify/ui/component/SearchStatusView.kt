package com.snitrix.snitify.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.snitrix.snitify.R

enum class SearchErrorState {
    NONE,
    NO_INTERNET,
    SLOW_INTERNET,
    EMPTY_RESULTS
}

private val SpotifyGreen = Color(0xFF1DB954)

@Composable
fun SearchStatusView(
    state: SearchErrorState,
    searchQuery: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    isSearching: Boolean = false
) {
    if (state == SearchErrorState.NONE) return

    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            when (state) {
                SearchErrorState.NO_INTERNET -> {
                    Icon(
                        painter = painterResource(id = R.drawable.encore_icon_offline_sync_24),
                        contentDescription = "No Internet",
                        tint = com.snitrix.snitify.ui.theme.LocalAppThemeColors.current.onSurfaceVariant,
                        modifier = Modifier.size(48.dp)
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = "No internet connection",
                        color = com.snitrix.snitify.ui.theme.LocalAppThemeColors.current.onBackground,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = "Please check your network settings and try again.",
                        color = com.snitrix.snitify.ui.theme.LocalAppThemeColors.current.onSurfaceVariant,
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center,
                        lineHeight = 20.sp
                    )

                    Spacer(modifier = Modifier.height(20.dp))

                    // Spotify Pill Retry Button
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(SpotifyGreen)
                            .clickable { onRetry() }
                            .padding(horizontal = 28.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Retry",
                            color = Color.Black,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                SearchErrorState.SLOW_INTERNET -> {
                    if (isSearching) {
                        CircularProgressIndicator(
                            color = SpotifyGreen,
                            strokeWidth = 3.dp,
                            modifier = Modifier.size(36.dp)
                        )
                    } else {
                        Icon(
                            painter = painterResource(id = R.drawable.encore_icon_information_alt_24),
                            contentDescription = "Slow Connection",
                            tint = Color(0xFFFFB74D),
                            modifier = Modifier.size(48.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = "Taking longer than usual...",
                        color = com.snitrix.snitify.ui.theme.LocalAppThemeColors.current.onBackground,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = "Your connection seems slow. We're still trying to fetch artists.",
                        color = com.snitrix.snitify.ui.theme.LocalAppThemeColors.current.onSurfaceVariant,
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center,
                        lineHeight = 20.sp
                    )

                    Spacer(modifier = Modifier.height(20.dp))

                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .border(1.dp, com.snitrix.snitify.ui.theme.LocalAppThemeColors.current.divider, CircleShape)
                            .background(com.snitrix.snitify.ui.theme.LocalAppThemeColors.current.surface)
                            .clickable { onRetry() }
                            .padding(horizontal = 24.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Retry Search",
                            color = com.snitrix.snitify.ui.theme.LocalAppThemeColors.current.onBackground,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                SearchErrorState.EMPTY_RESULTS -> {
                    Text(
                        text = if (searchQuery.isNotBlank()) "No artists found for \"$searchQuery\"" else "No artists available",
                        color = com.snitrix.snitify.ui.theme.LocalAppThemeColors.current.onBackground,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = "Try searching with a different name or spelling.",
                        color = Color(0xFFB3B3B3),
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center,
                        lineHeight = 20.sp
                    )
                }

                SearchErrorState.NONE -> {}
            }
        }
    }
}
