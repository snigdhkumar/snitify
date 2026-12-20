package com.snitrix.snitify.ui.component

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.rememberAsyncImagePainter
import com.snitrix.snitify.R
import com.snitrix.snitify.data.sync.CloudAuthState
import com.snitrix.snitify.data.sync.CloudSyncProvider
import com.snitrix.snitify.utils.ProfileManager
import java.io.File

@Composable
fun ProfileAvatarButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 34.dp
) {
    val displayName by ProfileManager.displayName.collectAsState()
    val avatarPath by ProfileManager.avatarPath.collectAsState()
    val authState by CloudSyncProvider.client.authState.collectAsState()
    val googleAvatarUrl = (authState as? CloudAuthState.SignedIn)?.avatarUrl?.takeIf { it.isNotBlank() }
    val localFile = avatarPath?.let { File(it) }?.takeIf { it.exists() }

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        when {
            localFile != null -> {
                Image(
                    painter = rememberAsyncImagePainter(model = localFile),
                    contentDescription = "Profile",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(size)
                        .clip(CircleShape)
                        .border(1.dp, Color(0xFF282828), CircleShape)
                )
            }
            googleAvatarUrl != null -> {
                SpotifyAsyncImage(
                    model = googleAvatarUrl,
                    contentDescription = "Profile",
                    contentScale = ContentScale.Crop,
                    shape = CircleShape,
                    fallbackIconRes = R.drawable.encore_icon_user_24,
                    modifier = Modifier
                        .size(size)
                        .clip(CircleShape)
                        .border(1.dp, Color(0xFF282828), CircleShape)
                )
            }
            else -> {
                Box(
                    modifier = Modifier
                        .size(size)
                        .clip(CircleShape)
                        .background(Color(0xFF503750)),
                    contentAlignment = Alignment.Center
                ) {
                    val initial = displayName.trim().firstOrNull()?.uppercaseChar()
                    if (initial != null && initial.isLetterOrDigit()) {
                        Text(
                            text = initial.toString(),
                            color = Color.White,
                            fontSize = (size.value * 0.44f).sp,
                            fontWeight = FontWeight.Bold
                        )
                    } else {
                        Icon(
                            painter = painterResource(id = R.drawable.encore_icon_user_24),
                            contentDescription = "Profile",
                            tint = Color.White,
                            modifier = Modifier.size(size * 0.6f)
                        )
                    }
                }
            }
        }
    }
}
