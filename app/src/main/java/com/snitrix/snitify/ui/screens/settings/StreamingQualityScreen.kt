package com.snitrix.snitify.ui.screens.settings

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.snitrix.snitify.R
import com.snitrix.snitify.ui.screens.settings.components.SpotifySectionHeader
import com.snitrix.snitify.ui.screens.settings.components.SpotifyTopBar
import com.snitrix.snitify.ui.theme.CircularSp
import com.snitrix.snitify.ui.theme.LocalAppThemeColors

private data class YTMusicQualityOption(
    val key: String,
    val title: String,
    val subtitle: String
)

/**
 * Only the 3 real audio qualities exposed by YouTube Music via `AudioQuality` (AUTO, LOW, HIGH).
 */
private val YT_MUSIC_QUALITIES = listOf(
    YTMusicQualityOption(
        key = "auto",
        title = "Automatic",
        subtitle = "Adapts between High on Wi-Fi and Low on metered mobile data."
    ),
    YTMusicQualityOption(
        key = "low",
        title = "Low",
        subtitle = "Lower bitrate stream (~48–64 kbps) to reduce mobile data usage."
    ),
    YTMusicQualityOption(
        key = "high",
        title = "High",
        subtitle = "Best stream available from YouTube Music (~160–256 kbps Opus/AAC)."
    )
)

@Composable
fun StreamingQualityScreen(
    onBackClick: () -> Unit,
    bottomPadding: Dp = 160.dp,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("snitify_settings", Context.MODE_PRIVATE) }
    val appColors = LocalAppThemeColors.current

    var selectedQuality by remember {
        mutableStateOf(
            when (prefs.getString("audio_quality_option", "auto")?.lowercase()) {
                "low" -> "low"
                "high", "very_high", "normal" -> "high"
                else -> "auto"
            }
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(appColors.background)
            .statusBarsPadding()
    ) {
        SpotifyTopBar(
            title = "Streaming quality",
            onBackClick = onBackClick
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = bottomPadding)
        ) {
            item {
                SpotifySectionHeader(title = "Snitify Music quality")
            }

            items(YT_MUSIC_QUALITIES, key = { it.key }) { option ->
                val isSelected = selectedQuality == option.key
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            selectedQuality = option.key
                            prefs.edit().putString("audio_quality_option", option.key).apply()
                        }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = option.title,
                            color = if (isSelected) appColors.primaryAccent else appColors.onBackground,
                            fontSize = 15.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            fontFamily = CircularSp
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = option.subtitle,
                            color = appColors.onSurfaceVariant,
                            fontSize = 13.sp,
                            lineHeight = 17.sp,
                            fontFamily = CircularSp
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))
                    Box(
                        modifier = Modifier.size(22.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSelected) {
                            Icon(
                                painter = painterResource(id = R.drawable.encore_icon_check_24),
                                contentDescription = "Selected",
                                tint = appColors.primaryAccent,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }

            item {
                Text(
                    text = "Applies to the next track you play. If Data Saver mode is turned on, streaming always uses Low quality.",
                    color = appColors.onSurfaceVariant.copy(alpha = 0.78f),
                    fontSize = 12.5.sp,
                    lineHeight = 18.sp,
                    fontFamily = CircularSp,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 18.dp)
                )
            }
        }
    }
}
