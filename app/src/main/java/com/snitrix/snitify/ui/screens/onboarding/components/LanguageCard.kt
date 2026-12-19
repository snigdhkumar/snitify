package com.snitrix.snitify.ui.screens.onboarding.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import com.snitrix.snitify.ui.theme.AppDimens
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.snitrix.snitify.R

private val SpotifyGreen = Color(0xFF1DB954)

@Composable
fun LanguageCard(
    title: String,
    nativeTitle: String,
    gradientColors: List<Color>,
    isSelected: Boolean,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scale by animateFloatAsState(
        targetValue = if (isSelected) 0.96f else 1.0f,
        animationSpec = tween(150),
        label = "langCardScale"
    )

    val appColors = com.snitrix.snitify.ui.theme.LocalAppThemeColors.current
    val borderColor by animateColorAsState(
        targetValue = if (isSelected) appColors.primaryAccent else if (appColors.isLight) appColors.divider else Color(0x33FFFFFF),
        animationSpec = tween(200),
        label = "langBorderColor"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = AppDimens.LanguageCardMinHeight)
            .scale(scale)
            .clip(RoundedCornerShape(12.dp))
            .background(
                brush = Brush.linearGradient(
                    colors = if (isSelected) {
                        listOf(gradientColors.first().copy(alpha = 0.85f), gradientColors.last().copy(alpha = 0.95f))
                    } else if (appColors.isLight) {
                        listOf(gradientColors.first().copy(alpha = 0.24f), appColors.surfaceLowest)
                    } else {
                        listOf(gradientColors.first().copy(alpha = 0.45f), Color(0xFF1E1E1E))
                    }
                )
            )
            .border(if (isSelected) 2.dp else 1.dp, borderColor, RoundedCornerShape(12.dp))
            .clickable { onSelect() }
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                val cardTextColor = if (isSelected || !appColors.isLight) Color.White else appColors.onBackground
                Text(
                    text = nativeTitle,
                    color = cardTextColor,
                    fontSize = 18.sp,
                    lineHeight = 22.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(6.dp))

                if (isSelected) {
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(SpotifyGreen),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.encore_icon_check_24),
                            contentDescription = "Selected",
                            tint = Color.Black,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }

            Text(
                text = title,
                color = if (isSelected) Color.White else if (appColors.isLight) appColors.onSurfaceVariant else Color(0xFFB3B3B3),
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
