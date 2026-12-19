package com.snitrix.snitify.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import com.snitrix.snitify.ui.theme.AppDimens
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.snitrix.snitify.ui.screens.onboarding.LanguageOption
import com.snitrix.snitify.ui.screens.onboarding.components.LanguageCard

private val SpotifyGreen = Color(0xFF1DB954)
private val DarkBackground = Color(0xFF121212)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpotifyLanguagePickerBottomSheet(
    initialSelectedLanguages: Set<String>,
    onSave: (selectedLanguages: Set<String>) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedLanguages by remember { mutableStateOf(initialSelectedLanguages.toMutableSet()) }
    var searchQuery by remember { mutableStateOf("") }
    val focusManager = LocalFocusManager.current

    val filteredLanguages = remember(searchQuery) {
        if (searchQuery.isBlank()) {
            GLOBAL_LANGUAGES
        } else {
            val q = searchQuery.lowercase().trim()
            GLOBAL_LANGUAGES.filter {
                it.title.lowercase().contains(q) ||
                it.nativeTitle.lowercase().contains(q) ||
                it.id.lowercase().contains(q)
            }
        }
    }

    val appColors = com.snitrix.snitify.ui.theme.LocalAppThemeColors.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = if (appColors.isLight) appColors.surfaceLowest else DarkBackground,
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(vertical = 12.dp)
                    .width(40.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color(0xFF555555))
            )
        },
        modifier = Modifier.fillMaxHeight(0.92f)
    ) {
        TransparentDialogSystemBars()

        Column(
            modifier = Modifier.fillMaxSize()
        ) {
            // Header & Search
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Choose languages",
                        color = appColors.onBackground,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Text(
                        text = "${selectedLanguages.size} selected",
                        color = appColors.onSurfaceVariant,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Sticky Search Bar
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 46.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.White)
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
                            modifier = Modifier.size(20.dp)
                        )

                        Spacer(modifier = Modifier.width(10.dp))

                        Box(modifier = Modifier.weight(1f)) {
                            if (searchQuery.isEmpty()) {
                                Text(
                                    text = "Search languages",
                                    color = Color(0xFF757575),
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }

                            BasicTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                singleLine = true,
                                textStyle = TextStyle(
                                    color = Color.Black,
                                    fontSize = 14.sp,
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
                                    .size(18.dp)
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
            }

            // 2-Column Language Grid
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = AppDimens.LanguageGridMinCellWidth),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                contentPadding = PaddingValues(top = 4.dp, bottom = 12.dp),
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

                // Dynamic custom language entry if not in predefined list
                if (searchQuery.isNotBlank() && filteredLanguages.none { it.id.equals(searchQuery.trim(), ignoreCase = true) }) {
                    val customName = searchQuery.trim()
                    item {
                        val isSelected = selectedLanguages.contains(customName)
                        LanguageCard(
                            title = customName,
                            nativeTitle = "+ Add \"$customName\"",
                            gradientColors = listOf(Color(0xFF2E7D32), Color(0xFF1DB954)),
                            isSelected = isSelected,
                            onSelect = {
                                val updated = selectedLanguages.toMutableSet()
                                if (isSelected) {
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

            // Bottom "Done" Action Bar (Edge-to-edge with navigation bar padding)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF161616))
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                Button(
                    onClick = {
                        onSave(selectedLanguages)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SpotifyGreen,
                        contentColor = Color.Black
                    ),
                    shape = RoundedCornerShape(32.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                ) {
                    Text(
                        text = "Done",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.Black
                    )
                }
            }
        }
    }
}
