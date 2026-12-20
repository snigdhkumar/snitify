package com.snitrix.snitify.ui.screens.settings

import android.content.Context
import android.content.Intent
import android.media.audiofx.AudioEffect
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.snitrix.snitify.playback.PlaybackManager
import com.snitrix.snitify.ui.screens.settings.components.SpotifySectionHeader
import com.snitrix.snitify.ui.screens.settings.components.SpotifySettingActionRow
import com.snitrix.snitify.ui.screens.settings.components.SpotifySettingToggleRow
import com.snitrix.snitify.ui.screens.settings.components.SpotifyTopBar

@Composable
fun MediaQualityScreen(
    onBackClick: () -> Unit,
    onOpenStreamingQuality: () -> Unit = {},
    bottomPadding: Dp = 160.dp,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("snitify_settings", Context.MODE_PRIVATE) }

    // Listening controls
    var isAutoplayEnabled by remember {
        mutableStateOf(prefs.getBoolean("playback_autoplay", false))
    }
    var isSyncedLyricsEnabled by remember {
        mutableStateOf(prefs.getBoolean("lyrics_synced", true))
    }
    var isNormalizationEnabled by remember {
        mutableStateOf(prefs.getBoolean("audio_normalization", false))
    }

    // Streaming quality
    val audioQualityOption = remember {
        prefs.getString("audio_quality_option", "auto") ?: "auto"
    }

    val openEqualizer: () -> Unit = {
        try {
            val sessionId = PlaybackManager.getAudioSessionId()
            val intent = Intent(AudioEffect.ACTION_DISPLAY_AUDIO_EFFECT_CONTROL_PANEL).apply {
                if (sessionId != androidx.media3.common.C.AUDIO_SESSION_ID_UNSET && sessionId != 0) {
                    putExtra(AudioEffect.EXTRA_AUDIO_SESSION, sessionId)
                }
                putExtra(AudioEffect.EXTRA_PACKAGE_NAME, context.packageName)
                putExtra(AudioEffect.EXTRA_CONTENT_TYPE, AudioEffect.CONTENT_TYPE_MUSIC)
            }
            if (intent.resolveActivity(context.packageManager) != null) {
                context.startActivity(intent)
            } else {
                Toast.makeText(context, "No system equalizer application found on device", Toast.LENGTH_SHORT).show()
            }
        } catch (e: Exception) {
            Toast.makeText(context, "Could not launch equalizer: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    val appColors = com.snitrix.snitify.ui.theme.LocalAppThemeColors.current
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(appColors.background)
            .statusBarsPadding()
    ) {
        SpotifyTopBar(
            title = "Media quality",
            onBackClick = onBackClick
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = bottomPadding)
        ) {
            // Section: Listening controls
            item {
                SpotifySectionHeader(title = "Listening controls")
            }
            item {
                SpotifySettingToggleRow(
                    title = "Autoplay",
                    subtitle = "Similar content will play when what you’re listening to ends.",
                    checked = isAutoplayEnabled,
                    onCheckedChange = {
                        isAutoplayEnabled = it
                        prefs.edit().putBoolean("playback_autoplay", it).apply()
                    }
                )
            }
            item {
                SpotifySettingToggleRow(
                    title = "Synchronized lyrics",
                    subtitle = "Highlight lyrics in real time during playback.",
                    checked = isSyncedLyricsEnabled,
                    onCheckedChange = {
                        isSyncedLyricsEnabled = it
                        prefs.edit().putBoolean("lyrics_synced", it).apply()
                    }
                )
            }
            item {
                SpotifySettingToggleRow(
                    title = "Normalize volume",
                    subtitle = "Set the same volume level for all tracks.",
                    checked = isNormalizationEnabled,
                    onCheckedChange = {
                        isNormalizationEnabled = it
                        prefs.edit().putBoolean("audio_normalization", it).apply()
                        PlaybackManager.applyAudioNormalization(it)
                    }
                )
            }
            item {
                SpotifySettingActionRow(
                    title = "Equalizer",
                    subtitle = "Adjust different frequencies to enhance your audio experience.",
                    onClick = openEqualizer
                )
            }

            // Section: Streaming quality
            item {
                SpotifySectionHeader(title = "Streaming quality")
            }
            item {
                val qualityLabel = when (audioQualityOption.lowercase()) {
                    "low" -> "Low"
                    "high", "very_high", "normal" -> "High"
                    else -> "Automatic"
                }
                SpotifySettingActionRow(
                    title = "Streaming quality",
                    subtitle = "Choose from the audio qualities exposed by YouTube Music.",
                    trailingText = qualityLabel,
                    onClick = onOpenStreamingQuality
                )
            }
        }
    }
}
