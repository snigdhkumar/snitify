package com.snitrix.snitify.ui.screens.settings

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.snitrix.snitify.ui.screens.settings.components.SpotifySectionHeader
import com.snitrix.snitify.ui.screens.settings.components.SpotifySettingToggleRow
import com.snitrix.snitify.ui.screens.settings.components.SpotifyTopBar

@Composable
fun ContentAndDisplayScreen(
    onBackClick: () -> Unit,
    bottomPadding: Dp = 160.dp,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("snitify_settings", Context.MODE_PRIVATE) }

    var isSyncedLyricsEnabled by remember {
        mutableStateOf(prefs.getBoolean("lyrics_synced", true))
    }
    var isExplicitContentEnabled by remember {
        mutableStateOf(prefs.getBoolean("allow_explicit", true))
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF121212))
            .statusBarsPadding()
    ) {
        SpotifyTopBar(
            title = "Content and display",
            onBackClick = onBackClick
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = bottomPadding)
        ) {
            // Section: Lyrics
            item {
                SpotifySectionHeader(title = "Lyrics")
            }
            item {
                SpotifySettingToggleRow(
                    title = "Live synchronized lyrics",
                    subtitle = "Highlight lines in real time with music playback.",
                    checked = isSyncedLyricsEnabled,
                    onCheckedChange = {
                        isSyncedLyricsEnabled = it
                        prefs.edit().putBoolean("lyrics_synced", it).apply()
                    }
                )
            }

            // Section: Display
            item {
                SpotifySectionHeader(title = "Display")
            }
            item {
                SpotifySettingToggleRow(
                    title = "Show explicit content",
                    subtitle = "Allow playback of explicit-rated tracks.",
                    checked = isExplicitContentEnabled,
                    onCheckedChange = {
                        isExplicitContentEnabled = it
                        prefs.edit().putBoolean("allow_explicit", it).apply()
                    }
                )
            }
        }
    }
}
