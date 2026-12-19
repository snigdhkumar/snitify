package com.snitrix.snitify.ui.screens.settings

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.snitrix.snitify.playback.CacheManager
import com.snitrix.snitify.ui.screens.settings.components.SpotifySectionHeader
import com.snitrix.snitify.ui.screens.settings.components.SpotifySettingActionRow
import com.snitrix.snitify.ui.screens.settings.components.SpotifySettingToggleRow
import com.snitrix.snitify.ui.screens.settings.components.SpotifyTopBar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun DataSavingAndOfflineScreen(
    onBackClick: () -> Unit,
    bottomPadding: Dp = 160.dp,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences("snitify_settings", Context.MODE_PRIVATE) }

    var isDataSaverEnabled by remember {
        mutableStateOf(prefs.getBoolean("data_saver_mode", false))
    }
    var isDownloadWifiOnlyEnabled by remember {
        mutableStateOf(prefs.getBoolean("download_wifi_only", false))
    }

    var cacheSizeText by remember { mutableStateOf("Calculating...") }
    var showClearCacheDialog by remember { mutableStateOf(false) }

    fun calculateCacheSize() {
        coroutineScope.launch(Dispatchers.IO) {
            try {
                val cacheDir = File(context.cacheDir, "exoplayer_cache")
                var totalBytes = 0L
                if (cacheDir.exists()) {
                    cacheDir.walkTopDown().forEach { file ->
                        if (file.isFile) totalBytes += file.length()
                    }
                }
                val mb = totalBytes / (1024.0 * 1024.0)
                withContext(Dispatchers.Main) {
                    cacheSizeText = if (mb < 0.1) "0.0 MB" else String.format("%.1f MB", mb)
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    cacheSizeText = "0.0 MB"
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        calculateCacheSize()
    }

    val appColors = com.snitrix.snitify.ui.theme.LocalAppThemeColors.current
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(appColors.background)
            .statusBarsPadding()
    ) {
        SpotifyTopBar(
            title = "Data-saving and offline",
            onBackClick = onBackClick
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = bottomPadding)
        ) {
            // Section: Data Saver
            item {
                SpotifySectionHeader(title = "Data Saver")
            }
            item {
                SpotifySettingToggleRow(
                    title = "Data Saver mode",
                    subtitle = "Sets audio quality to low (48-64 kbps) and saves mobile data.",
                    checked = isDataSaverEnabled,
                    onCheckedChange = {
                        isDataSaverEnabled = it
                        prefs.edit().putBoolean("data_saver_mode", it).apply()
                    }
                )
            }
            item {
                SpotifySettingToggleRow(
                    title = "Download using Wi-Fi only",
                    subtitle = "Prevent downloading songs over mobile data.",
                    checked = isDownloadWifiOnlyEnabled,
                    onCheckedChange = {
                        isDownloadWifiOnlyEnabled = it
                        prefs.edit().putBoolean("download_wifi_only", it).apply()
                    }
                )
            }

            // Section: Storage & Cache
            item {
                SpotifySectionHeader(title = "Storage & Cache")
            }
            item {
                SpotifySettingActionRow(
                    title = "Clear audio cache",
                    subtitle = "Free up storage without deleting your downloaded songs.",
                    trailingText = cacheSizeText,
                    onClick = { showClearCacheDialog = true }
                )
            }
        }
    }

    if (showClearCacheDialog) {
        val dialogColors = com.snitrix.snitify.ui.theme.LocalAppThemeColors.current
        AlertDialog(
            onDismissRequest = { showClearCacheDialog = false },
            containerColor = if (dialogColors.isLight) dialogColors.surfaceLowest else Color(0xFF242424),
            title = {
                Text("Clear audio cache?", color = dialogColors.onBackground, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            },
            text = {
                Text(
                    text = "This will clear temporarily cached audio streams ($cacheSizeText). Your downloaded songs will not be removed.",
                    color = dialogColors.onSurfaceVariant,
                    fontSize = 14.sp
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearCacheDialog = false
                        coroutineScope.launch(Dispatchers.IO) {
                            try {
                                val cache = CacheManager.getCache(context)
                                cache?.keys?.toList()?.forEach { key ->
                                    try { cache.removeResource(key) } catch (_: Exception) {}
                                }
                                val cacheDir = File(context.cacheDir, "exoplayer_cache")
                                if (cacheDir.exists()) {
                                    cacheDir.deleteRecursively()
                                    cacheDir.mkdirs()
                                }
                            } catch (e: Exception) {
                                // ignore
                            }
                            calculateCacheSize()
                            withContext(Dispatchers.Main) {
                                Toast.makeText(context, "Audio cache cleared", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                ) {
                    Text("Clear", color = dialogColors.primaryAccent, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearCacheDialog = false }) {
                    Text("Cancel", color = dialogColors.onBackground)
                }
            }
        )
    }
}
