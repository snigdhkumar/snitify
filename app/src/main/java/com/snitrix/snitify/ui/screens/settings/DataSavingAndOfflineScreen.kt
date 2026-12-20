package com.snitrix.snitify.ui.screens.settings

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import com.snitrix.snitify.playback.CacheManager
import com.snitrix.snitify.ui.screens.settings.components.SpotifySectionHeader
import com.snitrix.snitify.ui.screens.settings.components.SpotifySettingToggleRow
import com.snitrix.snitify.ui.screens.settings.components.SpotifyTopBar
import com.snitrix.snitify.ui.theme.CircularSp
import com.snitrix.snitify.ui.viewmodel.MusicViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun DataSavingAndOfflineScreen(
    onBackClick: () -> Unit,
    viewModel: MusicViewModel? = null,
    bottomPadding: Dp = 160.dp,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences("snitify_settings", Context.MODE_PRIVATE) }
    val downloadedTracks = viewModel?.downloadedTracks?.collectAsState()?.value ?: emptyList()

    var isDataSaverEnabled by remember {
        mutableStateOf(prefs.getBoolean("data_saver_mode", false))
    }
    var isDownloadWifiOnlyEnabled by remember {
        mutableStateOf(prefs.getBoolean("download_wifi_only", false))
    }

    var downloadsBytes by remember { mutableLongStateOf(0L) }
    var cacheBytes by remember { mutableLongStateOf(0L) }
    var showClearCacheDialog by remember { mutableStateOf(false) }

    fun calculateStorageSizes() {
        coroutineScope.launch(Dispatchers.IO) {
            val dlBytes = computeDirBytes(File(context.filesDir, "downloads")) +
                computeDirBytes(File(context.filesDir, "covers"))
            val cBytes = computeDirBytes(context.cacheDir)
            withContext(Dispatchers.Main) {
                downloadsBytes = dlBytes
                cacheBytes = cBytes
            }
        }
    }

    LaunchedEffect(Unit) {
        calculateStorageSizes()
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
                val totalBytes = (downloadsBytes + cacheBytes).coerceAtLeast(1L)
                val dlFraction = (downloadsBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(if (appColors.isLight) appColors.surfaceLowest else appColors.surfaceLow)
                        .border(1.dp, appColors.divider, RoundedCornerShape(18.dp))
                        .padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "App Storage Used",
                            color = appColors.onBackground,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = CircularSp
                        )
                        Text(
                            text = "${formatBytes(downloadsBytes + cacheBytes)} · ${downloadedTracks.size} tracks",
                            color = appColors.onSurfaceVariant,
                            fontSize = 12.sp,
                            fontFamily = CircularSp
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (appColors.isLight) appColors.surfaceHighest else Color(0xFF2B2B2E))
                    ) {
                        if (downloadsBytes > 0L) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .weight(dlFraction.coerceAtLeast(0.02f))
                                    .background(appColors.primaryAccent)
                            )
                        }
                        if (cacheBytes > 0L) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .weight((1f - dlFraction).coerceAtLeast(0.02f))
                                    .background(appColors.onSurfaceVariant.copy(alpha = 0.45f))
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Downloads: ${formatBytes(downloadsBytes)}",
                            color = appColors.primaryAccent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            fontFamily = CircularSp
                        )
                        Text(
                            text = "Cache: ${formatBytes(cacheBytes)}",
                            color = appColors.onSurfaceVariant,
                            fontSize = 12.sp,
                            fontFamily = CircularSp
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (appColors.isLight) appColors.surface else Color(0xFF262629))
                            .clickable(enabled = cacheBytes > 0L) { showClearCacheDialog = true }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (cacheBytes > 0L) "Clear Cache (${formatBytes(cacheBytes)})" else "Cache Cleared",
                            color = if (cacheBytes > 0L) appColors.onBackground else appColors.onSurfaceVariant,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = CircularSp
                        )
                    }
                }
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
                    text = "This will clear temporarily cached audio streams and app cache (${formatBytes(cacheBytes)}). Your downloaded songs will not be removed.",
                    color = dialogColors.onSurfaceVariant,
                    fontSize = 14.sp
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearCacheDialog = false
                        coroutineScope.launch(Dispatchers.IO) {
                            runCatching {
                                val cache = CacheManager.getCache(context)
                                cache?.keys?.toList()?.forEach { key ->
                                    runCatching { cache.removeResource(key) }
                                }
                            }
                            deleteDirContents(context.cacheDir)
                            calculateStorageSizes()
                            withContext(Dispatchers.Main) {
                                Toast.makeText(context, "Cache cleared", Toast.LENGTH_SHORT).show()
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

private fun computeDirBytes(dir: File): Long {
    if (!dir.exists()) return 0L
    if (dir.isFile) return dir.length()
    var sum = 0L
    dir.listFiles()?.forEach { child ->
        sum += if (child.isDirectory) computeDirBytes(child) else child.length()
    }
    return sum
}

private fun deleteDirContents(dir: File) {
    if (!dir.exists() || !dir.isDirectory) return
    dir.listFiles()?.forEach { child ->
        if (child.isDirectory) deleteDirContents(child)
        runCatching { child.delete() }
    }
}

private fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 MB"
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1024.0) {
        String.format(java.util.Locale.US, "%.2f GB", mb / 1024.0)
    } else {
        String.format(java.util.Locale.US, "%.1f MB", mb)
    }
}
