package com.snitrix.snitify.ui.screens.settings

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import com.snitrix.snitify.data.model.Song
import com.snitrix.snitify.ui.component.ImportDestinationDialog
import com.snitrix.snitify.ui.screens.settings.components.SpotifySectionHeader
import com.snitrix.snitify.ui.screens.settings.components.SpotifySettingActionRow
import com.snitrix.snitify.ui.screens.settings.components.SpotifyTopBar
import com.snitrix.snitify.ui.viewmodel.MusicViewModel
import com.snitrix.snitify.utils.BackupRestoreManager
import com.snitrix.snitify.utils.ImportParser

@Composable
fun BackupAndRestoreScreen(
    onBackClick: () -> Unit,
    viewModel: MusicViewModel? = null,
    bottomPadding: Dp = 160.dp,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    var pendingSuggestedName by remember { mutableStateOf<String?>(null) }
    var pendingParsedSongs by remember { mutableStateOf<List<Song>?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            val success = BackupRestoreManager.exportBackupToUri(context, uri)
            if (success) {
                Toast.makeText(context, "Library backup exported successfully!", Toast.LENGTH_LONG).show()
            } else {
                Toast.makeText(context, "Failed to export app backup", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            val isNativeBackup = BackupRestoreManager.importBackupFromUri(context, uri)
            if (isNativeBackup) {
                viewModel?.refreshAllData()
                Toast.makeText(context, "Backup restored successfully!", Toast.LENGTH_LONG).show()
            } else {
                val fileName = getFileNameFromUri(context, uri)
                val (suggestedName, songs) = ImportParser.parseUri(context, uri, fileName)
                if (songs.isNotEmpty()) {
                    pendingSuggestedName = suggestedName
                    pendingParsedSongs = songs
                } else {
                    Toast.makeText(context, "No valid songs found in file", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(com.snitrix.snitify.ui.theme.LocalAppThemeColors.current.background)
            .statusBarsPadding()
    ) {
        SpotifyTopBar(
            title = "Backup and restore",
            onBackClick = onBackClick
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = bottomPadding)
        ) {
            // Section: Backup
            item {
                SpotifySectionHeader(title = "Backup")
            }
            item {
                SpotifySettingActionRow(
                    title = "Export app data",
                    subtitle = "Save your playlists, liked songs, and preferences to a JSON backup file.",
                    onClick = {
                        val timestamp = java.text.SimpleDateFormat("yyyyMMdd_HHmmss", java.util.Locale.US).format(java.util.Date())
                        exportLauncher.launch("snitify_backup_$timestamp.json")
                    }
                )
            }

            // Section: Restore
            item {
                SpotifySectionHeader(title = "Restore")
            }
            item {
                SpotifySettingActionRow(
                    title = "Import external backup",
                    subtitle = "Restore your library from a previously exported backup file.",
                    onClick = {
                        importLauncher.launch("*/*")
                    }
                )
            }
        }
    }

    val songs = pendingParsedSongs
    if (songs != null) {
        ImportDestinationDialog(
            suggestedName = pendingSuggestedName ?: "Imported Playlist",
            songCount = songs.size,
            onDismiss = {
                pendingParsedSongs = null
                pendingSuggestedName = null
            },
            onConfirmImport = { targetType, playlistName ->
                if (targetType == com.snitrix.snitify.ui.component.ImportTargetType.LIKED_SONGS) {
                    viewModel?.startImportToFavorites(songs) { added, skipped ->
                        val msg = if (skipped > 0) {
                            "Imported $added new song(s) into Favorites ($skipped duplicate(s) skipped)"
                        } else {
                            "Imported $added song(s) into Favorites!"
                        }
                        Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                    }
                } else {
                    viewModel?.startImportToPlaylist(playlistName, songs) { res ->
                        val actionText = if (res.isMerged) "Merged" else "Imported"
                        val msg = if (res.skippedCount > 0) {
                            "$actionText ${res.addedCount} new song(s) into '${res.playlistName}' (${res.skippedCount} duplicate(s) skipped)"
                        } else {
                            "$actionText ${res.addedCount} song(s) into '${res.playlistName}'"
                        }
                        Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                    }
                }
                pendingParsedSongs = null
                pendingSuggestedName = null
            }
        )
    }
}

private fun getFileNameFromUri(context: Context, uri: Uri): String {
    var name = "backup.json"
    try {
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (nameIndex != -1 && cursor.moveToFirst()) {
                name = cursor.getString(nameIndex) ?: name
            }
        }
    } catch (_: Exception) {}
    return name
}
