package com.snitrix.snitify.ui.screens.settings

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.rememberAsyncImagePainter
import com.snitrix.snitify.R
import com.snitrix.snitify.ui.viewmodel.MusicViewModel
import com.snitrix.snitify.utils.ProfileManager
import java.io.File

@Composable
fun ProfileScreen(
    onBackClick: () -> Unit,
    viewModel: MusicViewModel? = null,
    bottomPadding: Dp = 160.dp,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val displayName by ProfileManager.displayName.collectAsState()
    val bio by ProfileManager.bio.collectAsState()
    val avatarPath by ProfileManager.avatarPath.collectAsState()

    val playlists = viewModel?.playlists?.collectAsState()?.value ?: emptyList()
    val favorites = viewModel?.favoriteTracks?.collectAsState()?.value ?: emptyList()
    val downloadedSongs = viewModel?.downloadedTracks?.collectAsState()?.value ?: emptyList()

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
                .height(60.dp)
                .padding(horizontal = 16.dp),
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

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 16.dp, bottom = bottomPadding),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            item {
                Spacer(modifier = Modifier.height(16.dp))

                // Profile Avatar Container
                Box(
                    modifier = Modifier
                        .size(120.dp)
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
                    modifier = Modifier.height(38.dp)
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
