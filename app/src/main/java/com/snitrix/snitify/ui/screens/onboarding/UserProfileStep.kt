package com.snitrix.snitify.ui.screens.onboarding

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import com.snitrix.snitify.ui.theme.AppDimens
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.snitrix.snitify.R
import com.snitrix.snitify.ui.component.SpotifyAsyncImage
import com.snitrix.snitify.utils.ProfileManager

private val SpotifyGreen = Color(0xFF1DB954)
private val DarkBackground = Color(0xFF121212)

/**
 * Screen 2 of Onboarding: User Profile Creation.
 * Inspired directly by Spotify's account setup screen ("What's your name?").
 * Includes avatar selection from gallery, display name entry, and back navigation.
 * Note: Skip button is explicitly excluded from this screen.
 */
@Composable
fun UserProfileStep(
    onBackClick: () -> Unit,
    onNextClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current

    val initialName = remember {
        val current = ProfileManager.displayName.value
        if (current == "User") "" else current
    }
    var displayName by remember { mutableStateOf(initialName) }
    val savedAvatarPath by ProfileManager.avatarPath.collectAsState()
    var selectedImageUri by remember { mutableStateOf<Uri?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            selectedImageUri = uri
            ProfileManager.saveAvatar(context, uri)
        }
    }

    val isNextEnabled = displayName.trim().isNotEmpty()

    val appColors = com.snitrix.snitify.ui.theme.LocalAppThemeColors.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(appColors.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
        ) {
            // ── Top Navigation Bar (Back Button only - No Skip button) ──
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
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
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(modifier = Modifier.height(12.dp))

                // ── Headline & Subtitle ────────────────────────────────
                Text(
                    text = "What’s your name?",
                    color = appColors.onBackground,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = "This appears on your Snitify profile.",
                    color = appColors.onSurfaceVariant,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Normal,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(36.dp))

                // ── Circular Avatar Picker ─────────────────────────────
                Box(
                    modifier = Modifier
                        .size(124.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            photoPickerLauncher.launch("image/*")
                        },
                    contentAlignment = Alignment.Center
                ) {
                    val avatarModel = selectedImageUri ?: savedAvatarPath
                    Box(
                        modifier = Modifier
                            .size(120.dp)
                            .clip(CircleShape)
                            .background(appColors.surface),
                        contentAlignment = Alignment.Center
                    ) {
                        if (avatarModel != null) {
                            SpotifyAsyncImage(
                                model = avatarModel,
                                contentDescription = "Profile Picture",
                                contentScale = ContentScale.Crop,
                                shape = CircleShape,
                                fallbackIconRes = R.drawable.encore_icon_user_24,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Icon(
                                painter = painterResource(id = R.drawable.encore_icon_user_24),
                                contentDescription = "Default Avatar",
                                tint = Color(0xFF8E8E8E),
                                modifier = Modifier.size(56.dp)
                            )
                        }
                    }

                    // Edit Badge overlapping at bottom-right
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .align(Alignment.BottomEnd)
                            .offset(x = 2.dp, y = 2.dp)
                            .clip(CircleShape)
                            .background(if (appColors.isLight) appColors.primaryAccent else Color.White),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.encore_icon_edit_24),
                            contentDescription = "Edit Profile Picture",
                            tint = if (appColors.isLight) Color.White else Color.Black,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = if (selectedImageUri != null || savedAvatarPath != null) "Change photo" else "Choose photo",
                    color = appColors.onSurfaceVariant,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.clickable { photoPickerLauncher.launch("image/*") }
                )

                Spacer(modifier = Modifier.height(36.dp))

                // ── Spotify-Style Name Input Field ─────────────────────
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = AppDimens.PrimaryCtaMinHeight)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (appColors.isLight) appColors.surfaceLowest else Color(0xFF242424))
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            if (displayName.isEmpty()) {
                                Text(
                                    text = "Enter your name",
                                    color = appColors.onSurfaceVariant.copy(alpha = 0.7f),
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }

                            BasicTextField(
                                value = displayName,
                                onValueChange = { displayName = it },
                                singleLine = true,
                                textStyle = TextStyle(
                                    color = appColors.onBackground,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                cursorBrush = SolidColor(appColors.primaryAccent),
                                keyboardOptions = KeyboardOptions(
                                    capitalization = KeyboardCapitalization.Words,
                                    imeAction = ImeAction.Done
                                ),
                                keyboardActions = KeyboardActions(onDone = {
                                    focusManager.clearFocus()
                                    if (isNextEnabled) {
                                        ProfileManager.setDisplayName(displayName.trim())
                                        onNextClick()
                                    }
                                }),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        if (displayName.isNotEmpty()) {
                            Icon(
                                painter = painterResource(id = R.drawable.encore_icon_clear_24),
                                contentDescription = "Clear",
                                tint = Color(0xFF8E8E8E),
                                modifier = Modifier
                                    .size(20.dp)
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) {
                                        displayName = ""
                                    }
                            )
                        }
                    }
                }
            }

            // ── Bottom Action Button (Next) ───────────────────────────
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 20.dp)
            ) {
                Button(
                    onClick = {
                        if (isNextEnabled) {
                            ProfileManager.setDisplayName(displayName.trim())
                            onNextClick()
                        }
                    },
                    enabled = isNextEnabled,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (appColors.isLight) appColors.primaryAccent else Color.White,
                        disabledContainerColor = appColors.surface,
                        contentColor = if (appColors.isLight) Color.White else Color.Black,
                        disabledContentColor = appColors.onSurfaceVariant.copy(alpha = 0.5f)
                    ),
                    shape = RoundedCornerShape(32.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = AppDimens.PrimaryCtaMinHeight)
                ) {
                    Text(
                        text = "Next",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
