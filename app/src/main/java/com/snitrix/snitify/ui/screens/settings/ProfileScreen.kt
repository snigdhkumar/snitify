package com.snitrix.snitify.ui.screens.settings

import android.content.Context
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import com.snitrix.snitify.ui.theme.AppDimens
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import coil.compose.rememberAsyncImagePainter
import com.snitrix.snitify.R
import com.snitrix.snitify.data.db.MonthlyListeningStats
import com.snitrix.snitify.ui.component.SpotifyAsyncImage
import com.snitrix.snitify.ui.screens.settings.components.SpotifySectionHeader
import com.snitrix.snitify.ui.screens.settings.components.SpotifySettingActionRow
import com.snitrix.snitify.ui.theme.CircularSp
import com.snitrix.snitify.ui.viewmodel.MusicViewModel
import com.snitrix.snitify.data.sync.CloudAuthState
import com.snitrix.snitify.data.sync.CloudSyncProvider
import com.snitrix.snitify.data.sync.SyncStatus
import com.snitrix.snitify.utils.ProfileManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun ProfileScreen(
    onBackClick: () -> Unit,
    viewModel: MusicViewModel? = null,
    onNavigateToArtist: (String) -> Unit = {},
    bottomPadding: Dp = 160.dp,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val displayName by ProfileManager.displayName.collectAsState()
    val bio by ProfileManager.bio.collectAsState()
    val avatarPath by ProfileManager.avatarPath.collectAsState()

    val playlists = viewModel?.playlists?.collectAsState()?.value ?: emptyList()
    val favorites = viewModel?.favoriteTracks?.collectAsState()?.value ?: emptyList()
    val downloadedSongs = viewModel?.downloadedTracks?.collectAsState()?.value ?: emptyList()
    val stats = viewModel?.monthlyListeningStats?.collectAsState()?.value
        ?: MonthlyListeningStats(0L, 0, null, 0, emptyList())

    LaunchedEffect(Unit) {
        viewModel?.refreshListeningStats()
    }

    var showEditDialog by remember { mutableStateOf(false) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            val success = ProfileManager.saveAvatar(context, uri)
            if (success) {
                Toast.makeText(context, "Profile picture updated", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(context, "Failed to update profile picture", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val appColors = com.snitrix.snitify.ui.theme.LocalAppThemeColors.current
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(appColors.background)
            .statusBarsPadding()
    ) {
        // Top App Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 60.dp)
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .clickable { onBackClick() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.encore_icon_arrow_left_24),
                    contentDescription = "Back",
                    tint = appColors.onBackground,
                    modifier = Modifier.size(22.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Text(
                text = "Profile",
                color = appColors.onBackground,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
        }

        val profileListState = rememberLazyListState()
        val authState by CloudSyncProvider.client.authState.collectAsState()
        val signedInState = authState as? CloudAuthState.SignedIn
        val customAvatarFile = remember(avatarPath) {
            avatarPath?.let { File(it) }?.takeIf { it.exists() }
        }

        LazyColumn(
            state = profileListState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 12.dp, bottom = bottomPadding),
            horizontalAlignment = Alignment.Start
        ) {
            // ── Horizontal Profile Header (inspired by reference HTML, app theme colors, no cards) ──
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        // Large Circular Avatar: Custom local file -> Google account URL -> Initial fallback
                        Box(
                            modifier = Modifier
                                .size(104.dp)
                                .clickable { photoPickerLauncher.launch("image/*") },
                            contentAlignment = Alignment.BottomEnd
                        ) {
                            when {
                                customAvatarFile != null -> {
                                    Image(
                                        painter = rememberAsyncImagePainter(model = customAvatarFile),
                                        contentDescription = "Profile Picture",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(104.dp)
                                            .clip(CircleShape)
                                            .border(1.5.dp, appColors.divider, CircleShape)
                                    )
                                }
                                !signedInState?.avatarUrl.isNullOrBlank() -> {
                                    SpotifyAsyncImage(
                                        model = signedInState?.avatarUrl,
                                        contentDescription = "Google Profile Picture",
                                        contentScale = ContentScale.Crop,
                                        shape = CircleShape,
                                        fallbackIconRes = R.drawable.encore_icon_user_24,
                                        modifier = Modifier
                                            .size(104.dp)
                                            .clip(CircleShape)
                                            .border(1.5.dp, appColors.divider, CircleShape)
                                    )
                                }
                                else -> {
                                    Box(
                                        modifier = Modifier
                                            .size(104.dp)
                                            .clip(CircleShape)
                                            .background(appColors.primaryAccent.copy(alpha = 0.22f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        val initial = displayName.trim().firstOrNull()?.uppercaseChar()
                                        if (initial != null && initial.isLetterOrDigit()) {
                                            Text(
                                                text = initial.toString(),
                                                color = appColors.onBackground,
                                                fontSize = 44.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                fontFamily = CircularSp
                                            )
                                        } else {
                                            Icon(
                                                painter = painterResource(id = R.drawable.encore_icon_user_24),
                                                contentDescription = "Profile",
                                                tint = appColors.onBackground,
                                                modifier = Modifier.size(48.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(appColors.primaryAccent)
                                    .border(2.dp, appColors.background, CircleShape)
                                    .clickable { showEditDialog = true },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = painterResource(id = R.drawable.encore_icon_edit_24),
                                    contentDescription = "Edit profile",
                                    tint = if (appColors.isLight) Color.White else Color.Black,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }

                        // Name, email, bio & inline stats
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = displayName,
                                color = appColors.onBackground,
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = CircularSp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )

                            if (signedInState != null && signedInState.email.isNotBlank()) {
                                Text(
                                    text = signedInState.email,
                                    color = appColors.onSurfaceVariant,
                                    fontSize = 12.5.sp,
                                    fontFamily = CircularSp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            } else if (bio.isNotBlank()) {
                                Text(
                                    text = bio,
                                    color = appColors.onSurfaceVariant,
                                    fontSize = 13.sp,
                                    fontFamily = CircularSp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Text(
                                text = "${playlists.size} playlists  ·  ${favorites.size} liked  ·  ${downloadedSongs.size} saved",
                                color = appColors.onSurfaceVariant,
                                fontSize = 12.5.sp,
                                fontFamily = CircularSp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 2.dp)
                            )
                        }
                    }

                    if (signedInState != null && bio.isNotBlank()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = bio,
                            color = appColors.onSurfaceVariant,
                            fontSize = 13.5.sp,
                            fontFamily = CircularSp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // This Month section first (flat inline stats, no lines/cards)
                Spacer(modifier = Modifier.height(26.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    horizontalAlignment = Alignment.Start
                ) {
                    Text(
                        text = "This Month",
                        color = appColors.onBackground,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = CircularSp
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val totalMins = (stats.totalListenedMs / 60_000L).toInt()
                        val timeText = if (totalMins >= 60) {
                            String.format(java.util.Locale.US, "%.1f hr", stats.totalListenedMs / 3_600_000.0)
                        } else {
                            "$totalMins min"
                        }
                        FlatStatItem(value = timeText, label = "Listened", modifier = Modifier.weight(1f))
                        FlatStatItem(value = stats.topArtist ?: "—", label = "Top Artist", modifier = Modifier.weight(1f))
                        FlatStatItem(value = "${stats.streakDays} d", label = "Streak", modifier = Modifier.weight(1f))
                    }
                }

                // Top Artists This Month
                if (stats.topArtists.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(24.dp))
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.Start
                    ) {
                        Text(
                            text = "Top artists this month",
                            color = appColors.onBackground,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = CircularSp,
                            modifier = Modifier.padding(horizontal = 20.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            items(stats.topArtists, key = { it.artist }) { artistStat ->
                                Column(
                                    modifier = Modifier
                                        .width(76.dp)
                                        .clickable { onNavigateToArtist(artistStat.artist) },
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    SpotifyAsyncImage(
                                        model = artistStat.thumbnail.ifBlank { null },
                                        contentDescription = artistStat.artist,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(68.dp)
                                            .clip(CircleShape)
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = artistStat.artist,
                                        color = appColors.onBackground,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        fontFamily = CircularSp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }
                }

                // Account section afterwards (styled cleanly like Media Quality — zero divider lines!)
                CloudSyncAccountSection(
                    viewModel = viewModel,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }

    if (showEditDialog) {
        EditProfileDialog(
            currentName = displayName,
            currentBio = bio,
            hasPhoto = avatarPath != null,
            onDismiss = { showEditDialog = false },
            onChangePhoto = {
                photoPickerLauncher.launch("image/*")
            },
            onRemovePhoto = {
                ProfileManager.removeAvatar(context)
                Toast.makeText(context, "Profile picture removed", Toast.LENGTH_SHORT).show()
            },
            onSave = { newName, newBio ->
                ProfileManager.setDisplayName(newName)
                ProfileManager.setBio(newBio)
                showEditDialog = false
                Toast.makeText(context, "Profile updated", Toast.LENGTH_SHORT).show()
            }
        )
    }
}

@Composable
private fun ProfileStatItem(
    count: Int,
    label: String
) {
    val statColors = com.snitrix.snitify.ui.theme.LocalAppThemeColors.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = count.toString(),
            color = statColors.onBackground,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = label,
            color = statColors.onSurfaceVariant,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.5.sp
        )
    }
}

@Composable
private fun EditProfileDialog(
    currentName: String,
    currentBio: String,
    hasPhoto: Boolean,
    onDismiss: () -> Unit,
    onChangePhoto: () -> Unit,
    onRemovePhoto: () -> Unit,
    onSave: (String, String) -> Unit
) {
    var nameText by remember { mutableStateOf(currentName) }
    var bioText by remember { mutableStateOf(currentBio) }
    val dialogColors = com.snitrix.snitify.ui.theme.LocalAppThemeColors.current

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = if (dialogColors.isLight) dialogColors.surfaceLowest else Color(0xFF181818),
        title = {
            Text(
                text = "Edit Profile",
                color = dialogColors.onBackground,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                OutlinedTextField(
                    value = nameText,
                    onValueChange = { nameText = it },
                    label = { Text("Display Name", color = dialogColors.onSurfaceVariant) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = dialogColors.onBackground,
                        unfocusedTextColor = dialogColors.onBackground,
                        focusedBorderColor = dialogColors.primaryAccent,
                        unfocusedBorderColor = dialogColors.divider,
                        cursorColor = dialogColors.primaryAccent
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = bioText,
                    onValueChange = { bioText = it },
                    label = { Text("Bio / Tagline", color = dialogColors.onSurfaceVariant) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = dialogColors.onBackground,
                        unfocusedTextColor = dialogColors.onBackground,
                        focusedBorderColor = dialogColors.primaryAccent,
                        unfocusedBorderColor = dialogColors.divider,
                        cursorColor = dialogColors.primaryAccent
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TextButton(
                        onClick = onChangePhoto,
                        colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFF1DB954))
                    ) {
                        Text("Choose Photo")
                    }

                    if (hasPhoto) {
                        TextButton(
                            onClick = onRemovePhoto,
                            colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFFFF5252))
                        ) {
                            Text("Remove Photo")
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(nameText, bioText)
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF1DB954),
                    contentColor = Color.Black
                ),
                shape = CircleShape
            ) {
                Text("Save", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                colors = ButtonDefaults.textButtonColors(contentColor = dialogColors.onBackground)
            ) {
                Text("Cancel")
            }
        }
    )
}

private fun formatLastSynced(lastSyncedAtMs: Long, nowMs: Long = System.currentTimeMillis()): String {
    val diffMs = (nowMs - lastSyncedAtMs).coerceAtLeast(0L)
    if (diffMs < 60_000L) return "Synced just now"

    val lastCal = java.util.Calendar.getInstance().apply { timeInMillis = lastSyncedAtMs }
    val nowCal = java.util.Calendar.getInstance().apply { timeInMillis = nowMs }
    val sameYear = lastCal.get(java.util.Calendar.YEAR) == nowCal.get(java.util.Calendar.YEAR)
    val sameDay = sameYear &&
        lastCal.get(java.util.Calendar.DAY_OF_YEAR) == nowCal.get(java.util.Calendar.DAY_OF_YEAR)

    if (sameDay) {
        val mins = diffMs / 60_000L
        if (mins < 60L) return "Synced $mins ${if (mins == 1L) "minute" else "minutes"} ago"
        val hours = mins / 60L
        return "Synced $hours ${if (hours == 1L) "hour" else "hours"} ago"
    }

    val pattern = if (sameYear) "dd:MMM:HH:mm" else "dd:MMM:yyyy:HH:mm"
    val fmt = java.text.SimpleDateFormat(pattern, java.util.Locale.ENGLISH)
    return "Synced ${fmt.format(lastCal.time)}"
}

@Composable
private fun FlatStatItem(
    value: String,
    label: String,
    modifier: Modifier = Modifier
) {
    val appColors = com.snitrix.snitify.ui.theme.LocalAppThemeColors.current
    Column(
        modifier = modifier.padding(horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            color = appColors.onBackground,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = CircularSp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            color = appColors.onSurfaceVariant,
            fontSize = 11.5.sp,
            fontFamily = CircularSp
        )
    }
}

@Composable
private fun CloudSyncAccountSection(
    viewModel: MusicViewModel?,
    modifier: Modifier = Modifier
) {
    val client = CloudSyncProvider.client
    if (!client.isConfigured) return

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val appColors = com.snitrix.snitify.ui.theme.LocalAppThemeColors.current
    val authState by client.authState.collectAsState()
    val syncState by client.syncState.collectAsState()
    var showSignOutDialog by remember { mutableStateOf(false) }
    var showDeleteAccountDialog by remember { mutableStateOf(false) }
    var isDeletingAccount by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
    ) {
        SpotifySectionHeader(title = "Account")

        when (val state = authState) {
            is CloudAuthState.Disabled -> Unit
            is CloudAuthState.SigningIn -> {
                Text(
                    text = "Signing in with Google...",
                    color = appColors.onSurfaceVariant,
                    fontSize = 13.5.sp,
                    fontFamily = CircularSp,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                )
            }
            is CloudAuthState.SignedOut -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            scope.launch {
                                client.signInWithGoogle(context)
                                    .onSuccess {
                                        viewModel?.refreshAllData()
                                        Toast.makeText(context, "Signed in & synced", Toast.LENGTH_SHORT).show()
                                    }
                                    .onFailure { err ->
                                        if (err !is androidx.credentials.exceptions.GetCredentialCancellationException) {
                                            Toast.makeText(context, "Sign-in failed: ${err.message}", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                            }
                        }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    com.snitrix.snitify.ui.screens.onboarding.GoogleLogoMark(
                        modifier = Modifier.size(20.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Sign in with Google",
                            color = appColors.onBackground,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            fontFamily = CircularSp
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = "Back up and restore your liked songs, playlists, and followed podcasts.",
                            color = appColors.onSurfaceVariant,
                            fontSize = 13.sp,
                            lineHeight = 17.sp,
                            fontFamily = CircularSp
                        )
                    }
                }
            }
            is CloudAuthState.SignedIn -> {
                val statusText = when (val s = syncState) {
                    is SyncStatus.Syncing -> "Syncing..."
                    is SyncStatus.Synced -> formatLastSynced(s.lastSyncedAtMs)
                    is SyncStatus.Error -> "Sync paused: ${s.message.take(60)}"
                    SyncStatus.Idle -> "Ready to sync"
                }

                SpotifySettingActionRow(
                    title = "Email",
                    subtitle = state.email.ifBlank { "Google account" },
                    onClick = {}
                )

                SpotifySettingActionRow(
                    title = "Cloud sync",
                    subtitle = statusText,
                    trailingText = if (syncState is SyncStatus.Syncing) "Syncing..." else "Sync now",
                    onClick = {
                        if (syncState !is SyncStatus.Syncing) {
                            scope.launch {
                                client.syncNow(forceFullPull = false)
                                    .onSuccess {
                                        viewModel?.refreshAllData()
                                        Toast.makeText(context, "Library synced", Toast.LENGTH_SHORT).show()
                                    }
                                    .onFailure { err ->
                                        Toast.makeText(context, "Sync failed: ${err.message}", Toast.LENGTH_SHORT).show()
                                    }
                            }
                        }
                    }
                )

                SpotifySettingActionRow(
                    title = "Sign out",
                    subtitle = "Clears local app data and returns to the welcome screen.",
                    onClick = { showSignOutDialog = true }
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = !isDeletingAccount) { showDeleteAccountDialog = true }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isDeletingAccount) "Deleting account..." else "Delete account",
                            color = Color(0xFFFF5252),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            fontFamily = CircularSp
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = "Permanently remove your account and all synced data.",
                            color = appColors.onSurfaceVariant,
                            fontSize = 13.sp,
                            lineHeight = 17.sp,
                            fontFamily = CircularSp
                        )
                    }
                }
            }
        }
    }

    if (showSignOutDialog) {
        AlertDialog(
            onDismissRequest = { showSignOutDialog = false },
            containerColor = if (appColors.isLight) appColors.surfaceLowest else Color(0xFF1E1E1E),
            title = {
                Text(
                    text = "Sign out?",
                    color = appColors.onBackground,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "Do you really want to sign out? This will clear local app data and send you back to the welcome screen.",
                    color = appColors.onSurfaceVariant,
                    fontSize = 14.sp
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showSignOutDialog = false
                        scope.launch {
                            client.signOut(clearLocalLibrary = true)
                            viewModel?.refreshAllData()
                            Toast.makeText(context, "Signed out", Toast.LENGTH_SHORT).show()
                        }
                    }
                ) {
                    Text("Sign out", color = Color(0xFFFF5252), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showSignOutDialog = false }
                ) {
                    Text("Cancel", color = appColors.onBackground, fontWeight = FontWeight.SemiBold)
                }
            }
        )
    }

    if (showDeleteAccountDialog) {
        AlertDialog(
            onDismissRequest = { if (!isDeletingAccount) showDeleteAccountDialog = false },
            containerColor = if (appColors.isLight) appColors.surfaceLowest else Color(0xFF1E1E1E),
            title = {
                Text(
                    text = "Delete account?",
                    color = appColors.onBackground,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "This permanently deletes your Snitify account and all synced data. This cannot be undone.",
                    color = appColors.onSurfaceVariant,
                    fontSize = 14.sp
                )
            },
            confirmButton = {
                TextButton(
                    enabled = !isDeletingAccount,
                    onClick = {
                        isDeletingAccount = true
                        scope.launch {
                            client.deleteAccount()
                                .onSuccess {
                                    isDeletingAccount = false
                                    showDeleteAccountDialog = false
                                    viewModel?.refreshAllData()
                                    Toast.makeText(context, "Account deleted", Toast.LENGTH_SHORT).show()
                                }
                                .onFailure { err ->
                                    isDeletingAccount = false
                                    Toast.makeText(
                                        context,
                                        "Delete failed: ${err.message}",
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                        }
                    }
                ) {
                    Text(
                        text = if (isDeletingAccount) "Deleting..." else "Delete permanently",
                        color = Color(0xFFFF5252),
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isDeletingAccount,
                    onClick = { showDeleteAccountDialog = false }
                ) {
                    Text("Cancel", color = appColors.onBackground)
                }
            }
        )
    }
}

