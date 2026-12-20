package com.snitrix.snitify.ui.screens.settings

import android.content.Context
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import kotlinx.coroutines.delay
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.rememberAsyncImagePainter
import com.snitrix.snitify.BuildConfig
import com.snitrix.snitify.R
import com.snitrix.snitify.ui.theme.CircularSp
import com.snitrix.snitify.ui.viewmodel.MusicViewModel
import com.snitrix.snitify.utils.ProfileManager
import java.io.File

private data class SettingsCategoryItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val iconRes: Int,
    val onClick: () -> Unit
)

@Composable
fun SettingsMainStep(
    onNavigateToProfile: () -> Unit,
    onNavigateToAbout: () -> Unit,
    onNavigateToUpdate: () -> Unit = {},
    onNavigateToMediaQuality: () -> Unit = {},
    onNavigateToContent: () -> Unit = {},
    onNavigateToDataSaving: () -> Unit = {},
    onNavigateToBackup: () -> Unit = {},
    onBackClick: () -> Unit,
    viewModel: MusicViewModel? = null,
    bottomPadding: Dp = 160.dp,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    val displayName by ProfileManager.displayName.collectAsState()
    val bio by ProfileManager.bio.collectAsState()
    val avatarPath by ProfileManager.avatarPath.collectAsState()

    // Unified SharedPreferences
    val settingsPrefs = remember(context) {
        context.getSharedPreferences("snitify_settings", Context.MODE_PRIVATE)
    }
    var isDataSaverEnabled by remember {
        mutableStateOf(settingsPrefs.getBoolean("data_saver_mode", false))
    }
    var isPrivateSessionEnabled by remember {
        mutableStateOf(settingsPrefs.getBoolean("private_session_mode", false))
    }

    var isSearchActive by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current

    LaunchedEffect(isSearchActive) {
        if (isSearchActive) {
            delay(100)
            focusRequester.requestFocus()
            keyboardController?.show()
        } else {
            keyboardController?.hide()
        }
    }

    BackHandler(enabled = isSearchActive) {
        keyboardController?.hide()
        isSearchActive = false
        searchQuery = ""
    }

    val allCategories = listOf(
        SettingsCategoryItem(
            id = "account",
            title = "Account",
            subtitle = "Username • Profile • Library",
            iconRes = R.drawable.encore_icon_user_24,
            onClick = onNavigateToProfile
        ),
        SettingsCategoryItem(
            id = "content",
            title = "Content and display",
            subtitle = "Lyrics • Explicit content",
            iconRes = R.drawable.encore_icon_track_24,
            onClick = onNavigateToContent
        ),
        SettingsCategoryItem(
            id = "media_quality",
            title = "Media quality",
            subtitle = "Autoplay • Volume Normalization • Equalizer",
            iconRes = R.drawable.encore_icon_volume_24,
            onClick = onNavigateToMediaQuality
        ),
        SettingsCategoryItem(
            id = "data_saving",
            title = "Data-saving and offline",
            subtitle = "Data Saver mode • Storage & Cache",
            iconRes = R.drawable.encore_icon_download_24,
            onClick = onNavigateToDataSaving
        ),
        SettingsCategoryItem(
            id = "backup",
            title = "Backup and restore",
            subtitle = "Export app data • Import external backup",
            iconRes = R.drawable.encore_icon_offline_sync_24,
            onClick = onNavigateToBackup
        ),
        SettingsCategoryItem(
            id = "updates",
            title = "Updates",
            subtitle = "Check for updates • Version ${BuildConfig.VERSION_NAME}",
            iconRes = R.drawable.encore_icon_refresh_24,
            onClick = onNavigateToUpdate
        ),
        SettingsCategoryItem(
            id = "about",
            title = "About and support",
            subtitle = "Version ${BuildConfig.VERSION_NAME} • Licenses • Terms • Support",
            iconRes = R.drawable.encore_icon_information_alt_24,
            onClick = onNavigateToAbout
        )
    )

    val displayedCategories = if (searchQuery.isBlank()) {
        allCategories
    } else {
        allCategories.filter {
            it.title.contains(searchQuery, ignoreCase = true) ||
                    it.subtitle.contains(searchQuery, ignoreCase = true)
        }
    }

    val appColors = com.snitrix.snitify.ui.theme.LocalAppThemeColors.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(appColors.background)
            .statusBarsPadding()
    ) {
        // Top App Bar (Normal mode or Inline Search mode)
        if (!isSearchActive) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = AppDimens.TopBarMinHeight)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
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
                        painter = painterResource(id = R.drawable.ic_back),
                        contentDescription = "Back",
                        tint = appColors.onBackground,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Text(
                    text = "Settings",
                    color = appColors.onBackground,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = CircularSp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )

                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .clickable { isSearchActive = true },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.encore_icon_search_24),
                        contentDescription = "Search Settings",
                        tint = appColors.onBackground,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = AppDimens.TopBarMinHeight)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .clickable {
                            keyboardController?.hide()
                            isSearchActive = false
                            searchQuery = ""
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_back),
                        contentDescription = "Back",
                        tint = appColors.onBackground,
                        modifier = Modifier.size(22.dp)
                    )
                }

                BasicTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    singleLine = true,
                    textStyle = TextStyle(
                        color = appColors.onBackground,
                        fontSize = 16.sp,
                        fontFamily = CircularSp,
                        fontWeight = FontWeight.Normal
                    ),
                    cursorBrush = SolidColor(appColors.primaryAccent),
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 8.dp)
                        .focusRequester(focusRequester),
                    decorationBox = { innerTextField ->
                        Box(contentAlignment = Alignment.CenterStart) {
                            if (searchQuery.isEmpty()) {
                                Text(
                                    text = "Search settings",
                                    color = appColors.onSurfaceVariant,
                                    fontSize = 16.sp,
                                    fontFamily = CircularSp
                                )
                            }
                            innerTextField()
                        }
                    }
                )

                if (searchQuery.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .clickable { searchQuery = "" },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_close),
                            contentDescription = "Clear",
                            tint = Color(0xFFA7A7A7),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.width(40.dp))
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = bottomPadding)
        ) {
            if (!isSearchActive) {
                // ── Centered Profile Header (Tap anywhere to open Profile) ──
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onNavigateToProfile() }
                            .padding(top = 12.dp, bottom = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        val authState by com.snitrix.snitify.data.sync.CloudSyncProvider.client.authState.collectAsState()
                        val googleAvatarUrl = (authState as? com.snitrix.snitify.data.sync.CloudAuthState.SignedIn)?.avatarUrl?.takeIf { it.isNotBlank() }
                        val localAvatarFile = avatarPath?.let { File(it) }?.takeIf { it.exists() }
                        when {
                            localAvatarFile != null -> {
                                Image(
                                    painter = rememberAsyncImagePainter(model = localAvatarFile),
                                    contentDescription = "Profile",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(84.dp)
                                        .clip(CircleShape)
                                        .border(1.5.dp, appColors.divider, CircleShape)
                                )
                            }
                            googleAvatarUrl != null -> {
                                com.snitrix.snitify.ui.component.SpotifyAsyncImage(
                                    model = googleAvatarUrl,
                                    contentDescription = "Profile",
                                    contentScale = ContentScale.Crop,
                                    shape = CircleShape,
                                    fallbackIconRes = R.drawable.encore_icon_user_24,
                                    modifier = Modifier
                                        .size(84.dp)
                                        .clip(CircleShape)
                                        .border(1.5.dp, appColors.divider, CircleShape)
                                )
                            }
                            else -> {
                                Box(
                                    modifier = Modifier
                                        .size(84.dp)
                                        .clip(CircleShape)
                                        .background(appColors.surface),
                                    contentAlignment = Alignment.Center
                                ) {
                                    val initial = displayName.trim().firstOrNull()?.uppercaseChar()
                                    if (initial != null && initial.isLetterOrDigit()) {
                                        Text(
                                            text = initial.toString(),
                                            color = appColors.onBackground,
                                            fontSize = 34.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFamily = CircularSp
                                        )
                                    } else {
                                        Icon(
                                            painter = painterResource(id = R.drawable.encore_icon_user_24),
                                            contentDescription = "Profile",
                                            tint = appColors.onSurfaceVariant,
                                            modifier = Modifier.size(40.dp)
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = displayName,
                            color = appColors.onBackground,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = CircularSp,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        Spacer(modifier = Modifier.height(3.dp))

                        Text(
                            text = bio,
                            color = appColors.onSurfaceVariant,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Normal,
                            fontFamily = CircularSp,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                // ── Two Quick Action Cards (Data Saver mode & Private session) ──
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Max)
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Card 1: Data Saver mode
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .heightIn(min = AppDimens.QuickActionCardMinHeight)
                                .clip(RoundedCornerShape(16.dp))
                                .background(if (appColors.isLight) appColors.surfaceLowest else appColors.surfaceLow)
                                .border(1.dp, appColors.divider, RoundedCornerShape(16.dp))
                                .clickable {
                                    isDataSaverEnabled = !isDataSaverEnabled
                                    settingsPrefs.edit().putBoolean("data_saver_mode", isDataSaverEnabled).apply()
                                    val state = if (isDataSaverEnabled) "On" else "Off"
                                    Toast.makeText(context, "Data Saver mode: $state", Toast.LENGTH_SHORT).show()
                                }
                                .padding(12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    painter = painterResource(id = R.drawable.encore_icon_chart_bar_24),
                                    contentDescription = "Data Saver",
                                    tint = if (isDataSaverEnabled) appColors.primaryAccent else appColors.onBackground,
                                    modifier = Modifier.size(24.dp)
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Data Saver mode",
                                    color = appColors.onBackground,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = CircularSp,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = if (isDataSaverEnabled) "On" else "Always off",
                                    color = appColors.onSurfaceVariant,
                                    fontSize = 11.sp,
                                    fontFamily = CircularSp
                                )
                            }
                        }

                        // Card 2: Private session
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .heightIn(min = AppDimens.QuickActionCardMinHeight)
                                .clip(RoundedCornerShape(16.dp))
                                .background(if (appColors.isLight) appColors.surfaceLowest else appColors.surfaceLow)
                                .border(1.dp, appColors.divider, RoundedCornerShape(16.dp))
                                .clickable {
                                    isPrivateSessionEnabled = !isPrivateSessionEnabled
                                    settingsPrefs.edit().putBoolean("private_session_mode", isPrivateSessionEnabled).apply()
                                    val msg = if (isPrivateSessionEnabled) "Private session: On (listening & search history paused)" else "Private session: Off"
                                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                }
                                .padding(12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    painter = painterResource(id = R.drawable.encore_icon_hidden_24),
                                    contentDescription = "Private session",
                                    tint = if (isPrivateSessionEnabled) appColors.primaryAccent else appColors.onBackground,
                                    modifier = Modifier.size(24.dp)
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Private session",
                                    color = appColors.onBackground,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = CircularSp,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = if (isPrivateSessionEnabled) "On" else "Off",
                                    color = appColors.onSurfaceVariant,
                                    fontSize = 11.sp,
                                    fontFamily = CircularSp
                                )
                            }
                        }
                    }
                }

                // ── Categorized Navigation Rows ──
                items(allCategories, key = { it.id }) { item ->
                    SettingsNavRow(
                        title = item.title,
                        subtitle = item.subtitle,
                        iconRes = item.iconRes,
                        onClick = item.onClick
                    )
                }
            } else {
                // In search mode
                if (displayedCategories.isEmpty()) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 80.dp, start = 32.dp, end = 32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "Couldn't find \"$searchQuery\"",
                                color = appColors.onBackground,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = CircularSp,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Try searching for something else, like playback, audio, or account.",
                                color = appColors.onSurfaceVariant,
                                fontSize = 13.sp,
                                fontFamily = CircularSp,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                } else {
                    items(displayedCategories, key = { it.id }) { item ->
                        SettingsNavRow(
                            title = item.title,
                            subtitle = item.subtitle,
                            iconRes = item.iconRes,
                            onClick = item.onClick
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsNavRow(
    title: String,
    subtitle: String,
    iconRes: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val rowColors = com.snitrix.snitify.ui.theme.LocalAppThemeColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(id = iconRes),
            contentDescription = title,
            tint = rowColors.onSurfaceVariant,
            modifier = Modifier.size(24.dp)
        )
        Spacer(modifier = Modifier.width(16.dp))
        Column(
            modifier = Modifier.weight(1f)
        ) {
            Text(
                text = title,
                color = rowColors.onBackground,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = CircularSp
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = rowColors.onSurfaceVariant,
                fontSize = 13.sp,
                fontWeight = FontWeight.Normal,
                fontFamily = CircularSp
            )
        }
        Icon(
            painter = painterResource(id = R.drawable.encore_icon_chevron_right_24),
            contentDescription = null,
            tint = rowColors.onSurfaceVariant.copy(alpha = 0.7f),
            modifier = Modifier.size(16.dp)
        )
    }
}
