package com.snitrix.snitify.ui.screens.settings

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.snitrix.snitify.ui.screens.settings.components.SpotifySectionHeader
import com.snitrix.snitify.ui.screens.settings.components.SpotifySettingToggleRow
import com.snitrix.snitify.ui.screens.settings.components.SpotifyTopBar
import com.snitrix.snitify.ui.theme.CircularSp
import com.snitrix.snitify.ui.theme.LocalAppThemeColors
import com.snitrix.snitify.ui.theme.ThemeManager
import com.snitrix.snitify.ui.theme.ThemeMode

@Composable
fun ContentAndDisplayScreen(
    onBackClick: () -> Unit,
    bottomPadding: Dp = 160.dp,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("snitify_settings", Context.MODE_PRIVATE) }
    val appColors = LocalAppThemeColors.current
    val themeMode by ThemeManager.themeMode.collectAsState()

    var isSyncedLyricsEnabled by remember {
        mutableStateOf(prefs.getBoolean("lyrics_synced", true))
    }
    var isExplicitContentEnabled by remember {
        mutableStateOf(prefs.getBoolean("allow_explicit", true))
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(appColors.background)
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
            // Section: Appearance
            item {
                SpotifySectionHeader(title = "Appearance")
            }
            item {
                val activeLabel = if (appColors.isLight) "Light" else "Dark"
                val subtitleText = when (themeMode) {
                    ThemeMode.AUTO -> "Matching your device theme ($activeLabel)"
                    ThemeMode.LIGHT -> "Always using Light mode"
                    ThemeMode.DARK -> "Always using Dark mode"
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = "App theme",
                        color = appColors.onBackground,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        fontFamily = CircularSp
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = subtitleText,
                        color = appColors.onSurfaceVariant,
                        fontSize = 13.sp,
                        fontFamily = CircularSp
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (appColors.isLight) appColors.surface else Color(0xFF1A1A1C))
                            .border(1.dp, appColors.divider, RoundedCornerShape(14.dp))
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        ThemeMode.entries.forEach { mode ->
                            val isSelected = themeMode == mode
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        if (isSelected) appColors.primaryAccent else Color.Transparent
                                    )
                                    .clickable { ThemeManager.setThemeMode(mode) }
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = mode.displayName,
                                    color = if (isSelected) {
                                        if (appColors.isLight) Color.White else Color(0xFF0B0B0B)
                                    } else {
                                        appColors.onSurfaceVariant
                                    },
                                    fontSize = 14.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    fontFamily = CircularSp
                                )
                            }
                        }
                    }
                }
            }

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
