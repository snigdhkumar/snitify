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
    bottomPadding: Dp = 160.dp,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("snitify_settings", Context.MODE_PRIVATE) }

    // Listening controls
    var isAutoplayEnabled by remember {
        mutableStateOf(prefs.getBoolean("playback_autoplay", false))
    }
    var isNormalizationEnabled by remember {
        mutableStateOf(prefs.getBoolean("audio_normalization", false))
    }

    // Streaming quality
    var audioQualityOption by remember {
        mutableStateOf(prefs.getString("audio_quality_option", "auto") ?: "auto")
    }
    var showQualityDialog by remember { mutableStateOf(false) }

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
                val qualityLabel = when (audioQualityOption) {
                    "low" -> "Low (Data Saver • 48-64 kbps)"
                    "normal" -> "Normal (128 kbps)"
                    "high" -> "High (160 kbps)"
                    "very_high" -> "Very high (256-320 kbps)"
                    else -> "Automatic (Recommended)"
                }
                SpotifySettingActionRow(
                    title = "Streaming quality",
                    subtitle = "Adjust audio bitrate based on connection speed and data limits.",
                    trailingText = qualityLabel,
                    onClick = { showQualityDialog = true }
                )
            }
        }
    }

    // Audio Quality Selection Dialog
    if (showQualityDialog) {
        val options = listOf(
            "auto" to "Automatic (Recommended)",
            "low" to "Low (48-64 kbps • Data Saver)",
            "normal" to "Normal (128 kbps)",
            "high" to "High (160 kbps)",
            "very_high" to "Very high (256-320 kbps)"
        )

        val dialogColors = com.snitrix.snitify.ui.theme.LocalAppThemeColors.current
        AlertDialog(
            onDismissRequest = { showQualityDialog = false },
            containerColor = if (dialogColors.isLight) dialogColors.surfaceLowest else Color(0xFF242424),
            title = {
                Text("Streaming quality", color = dialogColors.onBackground, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            },
            text = {
                Column {
                    options.forEach { (key, label) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    audioQualityOption = key
                                    prefs.edit().putString("audio_quality_option", key).apply()
                                    showQualityDialog = false
                                }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = audioQualityOption == key,
                                onClick = {
                                    audioQualityOption = key
                                    prefs.edit().putString("audio_quality_option", key).apply()
                                    showQualityDialog = false
                                },
                                colors = RadioButtonDefaults.colors(
                                    selectedColor = dialogColors.primaryAccent,
                                    unselectedColor = dialogColors.onSurfaceVariant
                                )
                            )
                            Text(
                                text = label,
                                color = dialogColors.onBackground,
                                fontSize = 14.sp,
                                modifier = Modifier.padding(start = 8.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showQualityDialog = false }) {
                    Text("Done", color = dialogColors.primaryAccent, fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}
