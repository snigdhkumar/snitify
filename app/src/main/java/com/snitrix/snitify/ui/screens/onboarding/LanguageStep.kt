package com.snitrix.snitify.ui.screens.onboarding

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import com.snitrix.snitify.ui.screens.onboarding.components.LanguageCard
import com.snitrix.snitify.ui.screens.onboarding.components.StepHeader

data class LanguageOption(
    val id: String,
    val title: String,
    val nativeTitle: String,
    val gradientColors: List<Color>
)

val GLOBAL_LANGUAGES = listOf(
    // Major Indian Languages
    LanguageOption("English", "English", "English", listOf(Color(0xFF1565C0), Color(0xFF00897B))),
    LanguageOption("Hindi", "Hindi", "हिन्दी", listOf(Color(0xFFE65100), Color(0xFFC2185B))),
    LanguageOption("Punjabi", "Punjabi", "ਪੰਜਾਬੀ", listOf(Color(0xFFF57F17), Color(0xFFD84315))),
    LanguageOption("Tamil", "Tamil", "தமிழ்", listOf(Color(0xFF6A1B9A), Color(0xFFAD1457))),
    LanguageOption("Telugu", "Telugu", "తెలుగు", listOf(Color(0xFF2E7D32), Color(0xFF00838F))),
    LanguageOption("Bhojpuri", "Bhojpuri", "भोजपुरी", listOf(Color(0xFFC62828), Color(0xFFE65100))),
    LanguageOption("Bengali", "Bengali", "বাংলা", listOf(Color(0xFF00695C), Color(0xFF00897B))),
    LanguageOption("Marathi", "Marathi", "मराठी", listOf(Color(0xFFEF6C00), Color(0xFFB71C1C))),
    LanguageOption("Malayalam", "Malayalam", "മലയാളം", listOf(Color(0xFF0277BD), Color(0xFF00695C))),
    LanguageOption("Kannada", "Kannada", "ಕನ್ನಡ", listOf(Color(0xFF4527A0), Color(0xFF283593))),
    LanguageOption("Gujarati", "Gujarati", "ગુજરાતી", listOf(Color(0xFFD84315), Color(0xFFF57F17))),
    LanguageOption("Odia", "Odia", "ଓଡ଼ିଆ", listOf(Color(0xFFAD1457), Color(0xFF880E4F))),
    LanguageOption("Assamese", "Assamese", "অসমীয়া", listOf(Color(0xFF00838F), Color(0xFF004D40))),
    LanguageOption("Urdu", "Urdu", "اردو", listOf(Color(0xFF37474F), Color(0xFF263238))),
    LanguageOption("Haryanvi", "Haryanvi", "हरियाणवी", listOf(Color(0xFFBF360C), Color(0xFF870000))),
    LanguageOption("Rajasthani", "Rajasthani", "राजस्थानी", listOf(Color(0xFFD81B60), Color(0xFFC2185B))),

    // Major International Languages
    LanguageOption("Spanish", "Spanish", "Español", listOf(Color(0xFFD81B60), Color(0xFF8E24AA))),
    LanguageOption("K-Pop", "K-Pop / Korean", "한국어", listOf(Color(0xFF8E24AA), Color(0xFF3949AB))),
    LanguageOption("Japanese", "Japanese", "日本語", listOf(Color(0xFFC2185B), Color(0xFF7B1FA2))),
    LanguageOption("French", "French", "Français", listOf(Color(0xFF1976D2), Color(0xFF0D47A1))),
    LanguageOption("German", "German", "Deutsch", listOf(Color(0xFFE65100), Color(0xFFF57C00))),
    LanguageOption("Arabic", "Arabic", "العربية", listOf(Color(0xFF00796B), Color(0xFF004D40))),
    LanguageOption("Portuguese", "Portuguese", "Português", listOf(Color(0xFF388E3C), Color(0xFF1B5E20))),
    LanguageOption("Turkish", "Turkish", "Türkçe", listOf(Color(0xFFD32F2F), Color(0xFFC2185B))),
    LanguageOption("Italian", "Italian", "Italiano", listOf(Color(0xFF388E3C), Color(0xFFD32F2F))),
    LanguageOption("Russian", "Russian", "Русский", listOf(Color(0xFF1565C0), Color(0xFFC62828))),
    LanguageOption("Indonesian", "Indonesian", "Bahasa", listOf(Color(0xFFE53935), Color(0xFF8E0000))),
    LanguageOption("Vietnamese", "Vietnamese", "Tiếng Việt", listOf(Color(0xFFF57F17), Color(0xFFC62828)))
)

private val SpotifyGreen = Color(0xFF1DB954)
private val DarkBackground = Color(0xFF121212)
private val SpotifyEasing = CubicBezierEasing(0.3f, 0.0f, 0.0f, 1.0f)

@Composable
fun LanguageStep(
    selectedLanguages: Set<String>,
    onToggleLanguage: (String) -> Unit,
    onBackClick: () -> Unit,
    onContinueClick: () -> Unit,
    onSkipClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    val focusManager = LocalFocusManager.current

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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 20.dp)
            ) {
                // Unified Top Header: Title + Skip Button aligned together directly below status bar
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp, bottom = 4.dp)
                ) {
                    Text(
                        text = "What music do\nyou like?",
                        color = appColors.onBackground,
                        fontSize = 30.sp,
                        fontWeight = FontWeight.Bold,
                        lineHeight = 36.sp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(end = 60.dp)
                    )

                    if (onSkipClick != null) {
                        Text(
                            text = "Skip",
                            color = appColors.onSurfaceVariant,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .clip(CircleShape)
                                .clickable { onSkipClick() }
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = "Choose 1 or more languages you listen to.",
                    color = appColors.onSurfaceVariant,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Normal
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Spotify-Style Capsule Language Search Bar
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = AppDimens.SearchPillMinHeight)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (appColors.isLight) appColors.surfaceLowest else Color.White)
                        .border(
                            1.dp,
                            if (appColors.isLight) appColors.divider else Color.Transparent,
                            RoundedCornerShape(12.dp)
                        )
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.encore_icon_search_24),
                            contentDescription = "Search",
                            tint = Color(0xFF121212),
                            modifier = Modifier.size(22.dp)
                        )

                        Spacer(modifier = Modifier.width(10.dp))

                        Box(modifier = Modifier.weight(1f)) {
                            if (searchQuery.isEmpty()) {
                                Text(
                                    text = "Search languages",
                                    color = Color(0xFF535353),
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }

                            BasicTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                singleLine = true,
                                textStyle = TextStyle(
                                    color = Color.Black,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                cursorBrush = SolidColor(SpotifyGreen),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        if (searchQuery.isNotEmpty()) {
                            Icon(
                                painter = painterResource(id = R.drawable.encore_icon_clear_24),
                                contentDescription = "Clear",
                                tint = Color(0xFF121212),
                                modifier = Modifier
                                    .size(20.dp)
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) {
                                        searchQuery = ""
                                    }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // 2-Column Dynamic Language Grid (Preserved LanguageCard design)
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = AppDimens.LanguageGridMinCellWidth),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 120.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filteredLanguages, key = { it.id }) { item ->
                        LanguageCard(
                            title = item.title,
                            nativeTitle = item.nativeTitle,
                            gradientColors = item.gradientColors,
                            isSelected = selectedLanguages.contains(item.id),
                            onSelect = { onToggleLanguage(item.id) }
                        )
                    }

                    // If user searched for a language that's not in the predefined list, offer to add it dynamically!
                    if (searchQuery.isNotBlank() && filteredLanguages.none { it.id.equals(searchQuery.trim(), ignoreCase = true) }) {
                        val customName = searchQuery.trim()
                        item {
                            LanguageCard(
                                title = customName,
                                nativeTitle = "+ Add \"$customName\"",
                                gradientColors = listOf(Color(0xFF2E7D32), Color(0xFF1DB954)),
                                isSelected = selectedLanguages.contains(customName),
                                onSelect = { onToggleLanguage(customName) }
                            )
                        }
                    }
                }
            }
        }

        // Spotify Floating Bottom Action Bar
        // Hidden until at least 1 language is selected, sliding up with Spotify Encore easing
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
                        onClick = onContinueClick,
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
