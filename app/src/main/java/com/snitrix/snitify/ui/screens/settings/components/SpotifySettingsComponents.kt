package com.snitrix.snitify.ui.screens.settings.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.snitrix.snitify.ui.theme.AppDimens
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.snitrix.snitify.R
import com.snitrix.snitify.ui.theme.CircularSp
import com.snitrix.snitify.ui.theme.LocalAppThemeColors

/**
 * Spotify-styled top bar with back arrow, centered title, and search icon.
 */
@Composable
fun SpotifyTopBar(
    title: String,
    onBackClick: () -> Unit,
    onSearchClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val appColors = LocalAppThemeColors.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = AppDimens.TopBarMinHeight)
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .align(Alignment.CenterStart)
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

        Text(
            text = title,
            color = appColors.onBackground,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = CircularSp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 52.dp)
        )

        if (onSearchClick != null) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .align(Alignment.CenterEnd)
                    .clip(CircleShape)
                    .clickable { onSearchClick() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.encore_icon_search_24),
                    contentDescription = "Search",
                    tint = appColors.onBackground,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

/**
 * Spotify-styled section header (e.g. "Track transitions", "Listening controls").
 */
@Composable
fun SpotifySectionHeader(
    title: String,
    modifier: Modifier = Modifier
) {
    val appColors = LocalAppThemeColors.current
    Text(
        text = title,
        color = appColors.onBackground,
        fontSize = 18.sp,
        fontWeight = FontWeight.Bold,
        fontFamily = CircularSp,
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 26.dp, bottom = 10.dp)
    )
}

/**
 * Spotify Encore styled Switch:
 * - Checked: Green background (#1DB954) with dark circular thumb.
 * - Unchecked: Dark gray background (#2B2B2B) with gray circular thumb (#A7A7A7).
 */
@Composable
fun SpotifySwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 21.dp else 3.dp,
        animationSpec = tween(durationMillis = 180),
        label = "thumb_offset"
    )

    val appColors = LocalAppThemeColors.current
    val trackColor = if (checked) appColors.primaryAccent else if (appColors.isLight) appColors.surfaceHigh else Color(0xFF262626)
    val thumbColor = if (checked) (if (appColors.isLight) Color.White else Color(0xFF121212)) else appColors.onSurfaceVariant
    val borderColor = if (checked) appColors.primaryAccent else if (appColors.isLight) appColors.onSurfaceVariant.copy(alpha = 0.4f) else Color(0xFF535353)

    Box(
        modifier = modifier
            .size(width = 46.dp, height = 26.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(trackColor)
            .border(1.2.dp, borderColor, RoundedCornerShape(13.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                onCheckedChange(!checked)
            },
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(18.dp)
                .clip(CircleShape)
                .background(thumbColor)
        )
    }
}

/**
 * Row with title, subtitle, and Spotify toggle switch.
 */
@Composable
fun SpotifySettingToggleRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f)
        ) {
            val appColors = LocalAppThemeColors.current
            Text(
                text = title,
                color = appColors.onBackground,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                fontFamily = CircularSp
            )
            if (!subtitle.isNullOrEmpty()) {
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = subtitle,
                    color = appColors.onSurfaceVariant,
                    fontSize = 13.sp,
                    lineHeight = 17.sp,
                    fontWeight = FontWeight.Normal,
                    fontFamily = CircularSp
                )
            }
        }

        Spacer(modifier = Modifier.width(16.dp))

        SpotifySwitch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}

/**
 * Row with title, subtitle, and optional trailing text/status (e.g. for Equalizer, Quality, Cache).
 */
@Composable
fun SpotifySettingActionRow(
    title: String,
    subtitle: String? = null,
    trailingText: String? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f)
        ) {
            val appColors = LocalAppThemeColors.current
            Text(
                text = title,
                color = appColors.onBackground,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                fontFamily = CircularSp
            )
            if (!subtitle.isNullOrEmpty()) {
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = subtitle,
                    color = appColors.onSurfaceVariant,
                    fontSize = 13.sp,
                    lineHeight = 17.sp,
                    fontWeight = FontWeight.Normal,
                    fontFamily = CircularSp
                )
            }
        }

        if (!trailingText.isNullOrEmpty()) {
            val trailColors = LocalAppThemeColors.current
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = trailingText,
                color = trailColors.onSurfaceVariant,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                fontFamily = CircularSp
            )
        }
    }
}
