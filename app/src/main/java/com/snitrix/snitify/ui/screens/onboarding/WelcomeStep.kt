package com.snitrix.snitify.ui.screens.onboarding

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.snitrix.snitify.R

private val SpotifyGreen = Color(0xFF1DB954)
private val DarkBackground = Color(0xFF121212)
private val FeatureIconBg = Color(0xFF1E1E1E)
private val SubtitleGray = Color(0xFFB3B3B3)
private val DescGray = Color(0xFF9E9E9E)

@Composable
fun WelcomeStep(
    onGetStartedClick: () -> Unit,
    onSkipClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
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
                .padding(horizontal = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.weight(1.8f))

            // ── Hero: Snitify Logo PNG ─────────────────────────────────
            Image(
                painter = painterResource(id = R.drawable.logosnitify),
                contentDescription = "Snitify Logo",
                modifier = Modifier
                    .size(80.dp)
                    .clip(RoundedCornerShape(20.dp))
            )

            Spacer(modifier = Modifier.height(22.dp))

            Text(
                text = "Snitify",
                color = appColors.onBackground,
                fontSize = 36.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.5).sp
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = "Music for everyone.",
                color = appColors.onSurfaceVariant,
                fontSize = 16.sp,
                fontWeight = FontWeight.Normal
            )

            Spacer(modifier = Modifier.weight(2f))

            // ── Feature Rows ──────────────────────────────────────────
            WelcomeFeatureRow(
                iconRes = R.drawable.spotify_icon_headphones,
                title = "Millions of songs",
                description = "Discover new music and your favourite artists."
            )

            Spacer(modifier = Modifier.height(24.dp))

            WelcomeFeatureRow(
                iconRes = R.drawable.ic_ad_free,
                title = "Ad-Free",
                description = "Enjoy uninterrupted listening."
            )

            Spacer(modifier = Modifier.height(24.dp))

            WelcomeFeatureRow(
                iconRes = R.drawable.spotify_icon_download_circle,
                title = "Listen anywhere",
                description = "Download and play offline."
            )

            Spacer(modifier = Modifier.weight(2f))

            // ── Get Started Button ────────────────────────────────────
            Button(
                onClick = onGetStartedClick,
                colors = ButtonDefaults.buttonColors(
                    containerColor = SpotifyGreen,
                    contentColor = Color.Black
                ),
                shape = RoundedCornerShape(32.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
            ) {
                Text(
                    text = "Get Started",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.Black
                )
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@Composable
private fun WelcomeFeatureRow(
    iconRes: Int,
    title: String,
    description: String
) {
    val appColors = com.snitrix.snitify.ui.theme.LocalAppThemeColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Circular icon container
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(CircleShape)
                .background(if (appColors.isLight) appColors.surface else FeatureIconBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(id = iconRes),
                contentDescription = title,
                tint = appColors.primaryAccent,
                modifier = Modifier.size(22.dp)
            )
        }

        Spacer(modifier = Modifier.width(20.dp))

        Column {
            Text(
                text = title,
                color = appColors.onBackground,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = description,
                color = appColors.onSurfaceVariant,
                fontSize = 14.sp,
                fontWeight = FontWeight.Normal,
                lineHeight = 20.sp
            )
        }
    }
}
