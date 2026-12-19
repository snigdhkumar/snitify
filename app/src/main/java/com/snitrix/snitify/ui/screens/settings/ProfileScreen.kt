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
import com.snitrix.snitify.ui.screens.settings.components.SpotifySwitch
import com.snitrix.snitify.ui.theme.CircularSp
import com.snitrix.snitify.ui.viewmodel.MusicViewModel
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
    val prefs = remember { context.getSharedPreferences("snitify_settings", Context.MODE_PRIVATE) }
    val displayName by ProfileManager.displayName.collectAsState()
    val bio by ProfileManager.bio.collectAsState()
    val avatarPath by ProfileManager.avatarPath.collectAsState()

    val playlists = viewModel?.playlists?.collectAsState()?.value ?: emptyList()
    val favorites = viewModel?.favoriteTracks?.collectAsState()?.value ?: emptyList()
    val downloadedSongs = viewModel?.downloadedTracks?.collectAsState()?.value ?: emptyList()
    val stats = viewModel?.monthlyListeningStats?.collectAsState()?.value
        ?: MonthlyListeningStats(0L, 0, null, 0, emptyList())

    var isAutoplayEnabled by remember { mutableStateOf(prefs.getBoolean("playback_autoplay", true)) }
    var isSyncedLyricsEnabled by remember { mutableStateOf(prefs.getBoolean("lyrics_synced", true)) }
    var downloadsBytes by remember { mutableLongStateOf(0L) }
    var cacheBytes by remember { mutableLongStateOf(0L) }

    LaunchedEffect(Unit) {
        viewModel?.refreshListeningStats()
        withContext(Dispatchers.IO) {
            val dlDir = File(context.filesDir, "downloads")
            downloadsBytes = computeDirBytes(dlDir) + computeDirBytes(File(context.filesDir, "covers"))
            cacheBytes = computeDirBytes(context.cacheDir)
        }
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

            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .clickable { showEditDialog = true },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.encore_icon_edit_24),
                    contentDescription = "Edit Profile",
                    tint = appColors.onBackground,
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        val profileListState = rememberLazyListState()
        val density = LocalDensity.current
        val collapseThresholdPx = with(density) { 180.dp.toPx() }
        val collapseFraction by remember {
            derivedStateOf {
                if (profileListState.firstVisibleItemIndex > 0) 1f
                else (profileListState.firstVisibleItemScrollOffset.toFloat() / collapseThresholdPx).coerceIn(0f, 1f)
            }
        }

        LazyColumn(
            state = profileListState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 16.dp, bottom = bottomPadding),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            item {
                Spacer(modifier = Modifier.height(16.dp))

                // Profile Avatar Container with Scroll-to-Fade
                val avatarAlpha = lerp(1f, 0.2f, collapseFraction)
                val avatarScale = lerp(1f, 0.8f, collapseFraction)
                val avatarTranslateY = lerp(0f, -40f, collapseFraction)
                Box(
                    modifier = Modifier
                        .size(120.dp)
                        .graphicsLayer {
                            alpha = avatarAlpha
                            scaleX = avatarScale
                            scaleY = avatarScale
                            translationY = avatarTranslateY
                        }
                        .clickable { photoPickerLauncher.launch("image/*") },
                    contentAlignment = Alignment.BottomEnd
                ) {
                    if (avatarPath != null && File(avatarPath!!).exists()) {
                        Image(
                            painter = rememberAsyncImagePainter(model = File(avatarPath!!)),
                            contentDescription = "Profile Picture",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(120.dp)
                                .clip(CircleShape)
                                .border(2.dp, appColors.divider, CircleShape)
                        )
                    } else {
                        // Spotify Default User Initial / Icon Circle
                        Box(
                            modifier = Modifier
                                .size(120.dp)
                                .clip(CircleShape)
                                .background(appColors.surface),
                            contentAlignment = Alignment.Center
                        ) {
                            val initial = displayName.trim().firstOrNull()?.uppercaseChar()
                            if (initial != null && initial.isLetterOrDigit()) {
                                Text(
                                    text = initial.toString(),
                                    color = appColors.onBackground,
                                    fontSize = 44.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            } else {
                                Icon(
                                    painter = painterResource(id = R.drawable.encore_icon_user_24),
                                    contentDescription = "Profile",
                                    tint = appColors.onSurfaceVariant,
                                    modifier = Modifier.size(54.dp)
                                )
                            }
                        }
                    }

                    // Camera/Edit Badge
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(appColors.primaryAccent)
                            .border(2.dp, appColors.background, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.encore_icon_edit_24),
                            contentDescription = "Change photo",
                            tint = Color.Black,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Display Name
                Text(
                    text = displayName,
                    color = appColors.onBackground,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(6.dp))

                // Bio / Tagline
                Text(
                    text = bio,
                    color = appColors.onSurfaceVariant,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Normal,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(20.dp))

                // "Edit profile" Pill Button (Spotify Style)
                OutlinedButton(
                    onClick = { showEditDialog = true },
                    shape = CircleShape,
                    border = BorderStroke(1.dp, appColors.onSurfaceVariant.copy(alpha = 0.5f)),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = Color.Transparent,
                        contentColor = appColors.onBackground
                    ),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                    modifier = Modifier.heightIn(min = AppDimens.CompactButtonMinHeight)
                ) {
                    Text(
                        text = "Edit profile",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp
                    )
                }

                Spacer(modifier = Modifier.height(36.dp))

                // Offline Library Overview / Statistics
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (appColors.isLight) appColors.surfaceLowest else appColors.surfaceLow)
                        .border(1.dp, appColors.divider, RoundedCornerShape(16.dp))
                        .padding(vertical = 18.dp, horizontal = 12.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ProfileStatItem(
                        count = playlists.size,
                        label = "PLAYLISTS"
                    )

                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(32.dp)
                            .background(appColors.divider)
                    )

                    ProfileStatItem(
                        count = favorites.size,
                        label = "LIKED SONGS"
                    )

                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(32.dp)
                            .background(appColors.divider)
                    )

                    ProfileStatItem(
                        count = downloadedSongs.size,
                        label = "DOWNLOADS"
                    )
                }

                Spacer(modifier = Modifier.height(22.dp))

                // Monthly Listening Capsule (Real SQLite stats)
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.Start
                ) {
                    Text(
                        text = "This Month",
                        color = appColors.onBackground,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = CircularSp
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val totalMins = (stats.totalListenedMs / 60_000L).toInt()
                        val timeText = if (totalMins >= 60) {
                            String.format(java.util.Locale.US, "%.1f hr", stats.totalListenedMs / 3_600_000.0)
                        } else {
                            "$totalMins min"
                        }
                        CapsuleStatTile(
                            value = timeText,
                            label = "Listened",
                            modifier = Modifier.weight(1f),
                            appColors = appColors
                        )
                        CapsuleStatTile(
                            value = stats.topArtist ?: "—",
                            label = "Top Artist",
                            modifier = Modifier.weight(1f),
                            appColors = appColors
                        )
                        CapsuleStatTile(
                            value = "${stats.streakDays} d",
                            label = "Streak",
                            modifier = Modifier.weight(1f),
                            appColors = appColors
                        )
                    }
                }

                // Top Artists This Month
                if (stats.topArtists.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(22.dp))
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.Start
                    ) {
                        Text(
                            text = "Top artists this month",
                            color = appColors.onBackground,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = CircularSp
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        LazyRow(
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

                // Quick Audio Controls (Real settings)
                Spacer(modifier = Modifier.height(22.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(if (appColors.isLight) appColors.surfaceLowest else appColors.surfaceLow)
                        .border(1.dp, appColors.divider, RoundedCornerShape(18.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = "Audio & Playback",
                        color = appColors.onBackground,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = CircularSp
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Autoplay",
                                color = appColors.onBackground,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                fontFamily = CircularSp
                            )
                            Text(
                                text = "Keep playing similar tracks when your queue ends",
                                color = appColors.onSurfaceVariant,
                                fontSize = 12.sp,
                                fontFamily = CircularSp
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        SpotifySwitch(
                            checked = isAutoplayEnabled,
                            onCheckedChange = {
                                isAutoplayEnabled = it
                                prefs.edit().putBoolean("playback_autoplay", it).apply()
                            }
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Synchronized lyrics",
                                color = appColors.onBackground,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                fontFamily = CircularSp
                            )
                            Text(
                                text = "Highlight lyrics in real time during playback",
                                color = appColors.onSurfaceVariant,
                                fontSize = 12.sp,
                                fontFamily = CircularSp
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        SpotifySwitch(
                            checked = isSyncedLyricsEnabled,
                            onCheckedChange = {
                                isSyncedLyricsEnabled = it
                                prefs.edit().putBoolean("lyrics_synced", it).apply()
                            }
                        )
                    }
                }

                // Real Offline Storage Card
                Spacer(modifier = Modifier.height(16.dp))
                val totalBytes = (downloadsBytes + cacheBytes).coerceAtLeast(1L)
                val dlFraction = (downloadsBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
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
                            text = "${formatBytes(downloadsBytes + cacheBytes)} · ${downloadedSongs.size} tracks",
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
                            .clickable(enabled = cacheBytes > 0L) {
                                coroutineScope.launch {
                                    withContext(Dispatchers.IO) {
                                        deleteDirContents(context.cacheDir)
                                        cacheBytes = computeDirBytes(context.cacheDir)
                                    }
                                    Toast.makeText(context, "Cache cleared", Toast.LENGTH_SHORT).show()
                                }
                            }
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
        containerColor = if (dialogColors.isLight) dialogColors.surfaceLowest else Color(0xFF242424),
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

@Composable
private fun CapsuleStatTile(
    value: String,
    label: String,
    appColors: com.snitrix.snitify.ui.theme.AppThemeColors,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (appColors.isLight) appColors.surfaceLowest else appColors.surfaceLow)
            .border(1.dp, appColors.divider, RoundedCornerShape(14.dp))
            .padding(horizontal = 10.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            color = appColors.onBackground,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = CircularSp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            color = appColors.onSurfaceVariant,
            fontSize = 11.sp,
            fontFamily = CircularSp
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
        if (child.isDirectory) {
            deleteDirContents(child)
        }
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

