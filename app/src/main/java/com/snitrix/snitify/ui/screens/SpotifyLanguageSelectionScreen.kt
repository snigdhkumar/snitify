package com.snitrix.snitify.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import com.snitrix.snitify.ui.theme.AppDimens
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.snitrix.snitify.R
import com.snitrix.snitify.ui.screens.onboarding.GLOBAL_LANGUAGES
import com.snitrix.snitify.ui.screens.onboarding.components.LanguageCard

private val SpotifyGreen = Color(0xFF1DB954)
private val DarkBackground = Color(0xFF121212)
private val SpotifyEasing = CubicBezierEasing(0.3f, 0.0f, 0.0f, 1.0f)

/**
 * Dedicated full-screen language selection screen for the Home section.
 * Replaces the previous bottom sheet with an edge-to-edge dedicated UI.
 */
@Composable
fun SpotifyLanguageSelectionScreen(
    initialSelectedLanguages: Set<String>,
    onSave: (selectedLanguages: Set<String>) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onDismiss() }

    var selectedLanguages by remember { mutableStateOf(initialSelectedLanguages.toMutableSet()) }
    var searchQuery by remember { mutableStateOf("") }

    val filteredLanguages = remember(searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) {
            GLOBAL_LANGUAGES
        } else {
            GLOBAL_LANGUAGES.filter {
                it.title.lowercase().contains(q) ||
                it.nativeTitle.lowercase().contains(q) ||
                it.id.lowercase().contains(q)
            }
        }
    }

    val appColors = com.snitrix.snitify.ui.theme.LocalAppThemeColors.current

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(appColors.background)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // ── Top Navigation & Title Bar ─────────────────────────
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .clickable { onDismiss() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_back),
                            contentDescription = "Back",
                            tint = appColors.onBackground,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Text(
                        text = "Choose languages",
                        color = appColors.onBackground,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )

                    Text(
                        text = "${selectedLanguages.size} selected",
                        color = appColors.onSurfaceVariant,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                // ── Sticky Capsule Search Bar ────────────────────────
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 46.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (appColors.isLight) appColors.surfaceLowest else Color.White)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.encore_icon_search_24),
                        contentDescription = "Search",
                        tint = Color(0xFF121212),
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        textStyle = TextStyle(color = Color.Black, fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                        cursorBrush = SolidColor(SpotifyGreen),
                        decorationBox = { innerTextField ->
                            if (searchQuery.isEmpty()) {
                                Text(
                                    text = "Search languages...",
                                    color = Color(0xFF535353),
                                    fontSize = 14.sp
                                )
                            }
                            innerTextField()
                        }
                    )
                    if (searchQuery.isNotEmpty()) {
                        Icon(
                            painter = painterResource(id = R.drawable.encore_icon_clear_24),
                            contentDescription = "Clear",
                            tint = Color(0xFF121212),
                            modifier = Modifier
                                .size(18.dp)
                                .clickable { searchQuery = "" }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // ── 2-Column Dynamic Language Grid ─────────────────────
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = AppDimens.LanguageGridMinCellWidth),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                contentPadding = PaddingValues(top = 4.dp, bottom = 120.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filteredLanguages, key = { it.id }) { item ->
                    val isSelected = selectedLanguages.contains(item.id)
                    LanguageCard(
                        title = item.title,
                        nativeTitle = item.nativeTitle,
                        gradientColors = item.gradientColors,
                        isSelected = isSelected,
                        onSelect = {
                            val updated = selectedLanguages.toMutableSet()
                            if (isSelected) {
                                updated.remove(item.id)
                            } else {
                                updated.add(item.id)
                            }
                            selectedLanguages = updated
                        }
                    )
                }

                // If user searched for a language not in predefined list, offer to add dynamically
                if (searchQuery.isNotBlank() && filteredLanguages.none { it.id.equals(searchQuery.trim(), ignoreCase = true) }) {
                    val customName = searchQuery.trim()
                    item {
                        val isCustomSelected = selectedLanguages.contains(customName)
                        LanguageCard(
                            title = customName,
                            nativeTitle = "+ Add \"$customName\"",
                            gradientColors = listOf(Color(0xFF2E7D32), Color(0xFF1DB954)),
                            isSelected = isCustomSelected,
                            onSelect = {
                                val updated = selectedLanguages.toMutableSet()
                                if (isCustomSelected) {
                                    updated.remove(customName)
                                } else {
                                    updated.add(customName)
                                }
                                selectedLanguages = updated
                            }
                        )
                    }
                }
            }
        }

        // ── Spotify Floating Bottom "Done" Action Bar ────────────────
        AnimatedVisibility(
            visible = selectedLanguages.isNotEmpty(),
            enter = slideInVertically(
                initialOffsetY = { it },
                animationSpec = tween(300, easing = SpotifyEasing)
            ) + fadeIn(animationSpec = tween(200)),
            exit = slideOutVertically(
                targetOffsetY = { it },
                animationSpec = tween(250, easing = SpotifyEasing)
            ) + fadeOut(animationSpec = tween(150)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                appColors.background.copy(alpha = 0.88f),
                                appColors.background
                            )
                        )
                    )
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 20.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "${selectedLanguages.size} SELECTED",
                        color = appColors.onBackground,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.4.sp,
                        modifier = Modifier.padding(bottom = 10.dp)
                    )

                    Button(
                        onClick = {
                            onSave(selectedLanguages)
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (appColors.isLight) appColors.primaryAccent else Color.White,
                            contentColor = if (appColors.isLight) Color.White else Color.Black
                        ),
                        shape = RoundedCornerShape(32.dp),
                        modifier = Modifier
                            .widthIn(min = 140.dp)
                            .heightIn(min = AppDimens.ButtonMinHeight)
                    ) {
                        Text(
                            text = "Done",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (appColors.isLight) Color.White else Color.Black
                        )
                    }
                }
            }
        }
    }
}
