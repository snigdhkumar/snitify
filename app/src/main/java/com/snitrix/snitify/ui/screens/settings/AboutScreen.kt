package com.snitrix.snitify.ui.screens.settings

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.snitrix.snitify.BuildConfig
import com.snitrix.snitify.R
import com.snitrix.snitify.ui.theme.CircularSp

private data class OpenSourceLibrary(
    val name: String,
    val license: String,
    val description: String
)

@Composable
fun AboutScreen(
    onBackClick: () -> Unit,
    bottomPadding: Dp = 160.dp,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    var showLicensesDialog by remember { mutableStateOf(false) }

    val openUrl: (String) -> Unit = { url ->
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            context.startActivity(intent)
        } catch (e: Exception) {
            Toast.makeText(context, "Could not open link", Toast.LENGTH_SHORT).show()
        }
    }

    val openSourceLibs = remember {
        listOf(
            OpenSourceLibrary("Jetpack Compose", "Apache 2.0", "Android's recommended modern toolkit for building native UI"),
            OpenSourceLibrary("Media3 / ExoPlayer", "Apache 2.0", "Audio and video playback library for Android"),
            OpenSourceLibrary("Coil", "Apache 2.0", "Image loading for Android backed by Kotlin Coroutines"),
            OpenSourceLibrary("Kotlin Coroutines", "Apache 2.0", "Asynchronous or non-blocking programming support"),
            OpenSourceLibrary("Accompanist", "Apache 2.0", "Complementary libraries for Jetpack Compose"),
            OpenSourceLibrary("Material 3", "Apache 2.0", "Next-generation Material Design components"),
            OpenSourceLibrary("Palette API", "Apache 2.0", "Color extraction from images"),
            OpenSourceLibrary("Jsoup", "MIT", "Java HTML Parser for web extraction")
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(com.snitrix.snitify.ui.theme.LocalAppThemeColors.current.background)
            .statusBarsPadding()
    ) {
        // Spotify Top Bar with Back Arrow and Centered Title
        com.snitrix.snitify.ui.screens.settings.components.SpotifyTopBar(
            title = "About",
            onBackClick = onBackClick
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 8.dp, bottom = bottomPadding)
        ) {
            // Version Row (Tappable to copy)
            item {
                val versionLabel = "${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})"
                SpotifyAboutRow(
                    title = "Version",
                    subtitle = versionLabel,
                    onClick = {
                        clipboardManager.setText(AnnotatedString(versionLabel))
                        Toast.makeText(context, "Copied to clipboard.", Toast.LENGTH_SHORT).show()
                    }
                )
            }

            // Third-party software
            item {
                SpotifyAboutRow(
                    title = "Third-party software",
                    subtitle = "Sweet software that helped us",
                    onClick = { showLicensesDialog = true }
                )
            }

            // Terms and conditions
            item {
                SpotifyAboutRow(
                    title = "Terms and conditions",
                    subtitle = "All the stuff you need to know",
                    onClick = { openUrl("https://snitify.snitrix.in/terms") }
                )
            }

            // Privacy policy
            item {
                SpotifyAboutRow(
                    title = "Privacy policy",
                    subtitle = "Important for both of us",
                    onClick = { openUrl("https://snitify.snitrix.in/privacy") }
                )
            }

            // Support
            item {
                SpotifyAboutRow(
                    title = "Support",
                    subtitle = "Get help from us and the community",
                    onClick = { openUrl("https://developer.snitrix.in") }
                )
            }

            // Developer
            item {
                SpotifyAboutRow(
                    title = "Developer",
                    subtitle = "Snigdh Kumar • Snitify",
                    onClick = { openUrl("https://developer.snitrix.in") }
                )
            }

            // Source code
            item {
                SpotifyAboutRow(
                    title = "Source code",
                    subtitle = "github.com/snigdhkumar/snitify",
                    onClick = { openUrl("https://github.com/snigdhkumar/snitify") }
                )
            }

            // Branding Footer
            item {
                Spacer(modifier = Modifier.height(36.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.logosnitify),
                        contentDescription = "Snitify Logo",
                        modifier = Modifier
                            .height(32.dp)
                            .clip(RoundedCornerShape(8.dp)),
                        contentScale = ContentScale.Fit
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Snitify for Android",
                        color = com.snitrix.snitify.ui.theme.LocalAppThemeColors.current.onSurfaceVariant,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Version ${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE}) • Snitify",
                        color = com.snitrix.snitify.ui.theme.LocalAppThemeColors.current.onSurfaceVariant.copy(alpha = 0.7f),
                        fontSize = 11.sp
                    )
                }
            }
        }
    }

    // Third-party software dialog
    if (showLicensesDialog) {
        val dialogColors = com.snitrix.snitify.ui.theme.LocalAppThemeColors.current
        AlertDialog(
            onDismissRequest = { showLicensesDialog = false },
            containerColor = if (dialogColors.isLight) dialogColors.surfaceLowest else Color(0xFF242424),
            title = {
                Text(
                    text = "Third-party software",
                    color = dialogColors.onBackground,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
            },
            text = {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(320.dp)
                ) {
                    items(openSourceLibs) { lib ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = lib.name,
                                    color = dialogColors.onBackground,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = lib.license,
                                    color = dialogColors.primaryAccent,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = lib.description,
                                color = dialogColors.onSurfaceVariant,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showLicensesDialog = false }) {
                    Text("Close", color = dialogColors.primaryAccent, fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}

@Composable
private fun SpotifyAboutRow(
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    val rowColors = com.snitrix.snitify.ui.theme.LocalAppThemeColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 14.dp)
    ) {
        Text(
            text = title,
            color = rowColors.onBackground,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            fontFamily = CircularSp
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = subtitle,
            color = rowColors.onSurfaceVariant,
            fontSize = 13.sp,
            fontWeight = FontWeight.Normal,
            fontFamily = CircularSp
        )
    }
}
