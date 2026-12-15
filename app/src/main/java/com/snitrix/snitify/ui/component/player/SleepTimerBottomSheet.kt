package com.snitrix.snitify.ui.component.player

import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.snitrix.snitify.R
import com.snitrix.snitify.ui.component.TransparentDialogSystemBars
import com.snitrix.snitify.ui.viewmodel.MusicViewModel
import kotlin.math.roundToInt

private val SheetDark = Color(0xFF181818)
private val SpotifyGreen = Color(0xFF1ED760)
private val TextSubdued = Color(0xFFB3B3B3)
private val TextSubtle = Color(0xFFB3B3B3)
private val SurfaceCard = Color(0xFF1E1E1E)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SleepTimerBottomSheet(
    viewModel: MusicViewModel,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sleepTimerMinutes by viewModel.sleepTimerMinutesRemaining.collectAsState()
    val isEndOfTrack by viewModel.sleepTimerEndOfTrack.collectAsState()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var isCustomMode by remember { mutableStateOf(false) }
    var customSliderValue by remember {
        mutableFloatStateOf(sleepTimerMinutes?.toFloat()?.coerceIn(1f, 120f) ?: 45f)
    }

    val appColors = com.snitrix.snitify.ui.theme.LocalAppThemeColors.current
    val sheetBg = if (appColors.isLight) appColors.surfaceLowest else SheetDark
    val textPrimary = appColors.onBackground

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = sheetBg,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(vertical = 10.dp)
                    .size(width = 36.dp, height = 4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color(0xFF555555))
            )
        }
    ) {
        TransparentDialogSystemBars()
        AnimatedContent(
            targetState = isCustomMode,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "SleepTimerModeTransition"
        ) { inCustom ->
            if (inCustom) {
                // ─── CUSTOM SLIDER VIEW (Matching Screenshot) ─────────────────────────
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp)
                        .padding(bottom = 32.dp)
                ) {
                    Text(
                        text = "Sleep Timer",
                        color = textPrimary,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )

                    val selectedMins = customSliderValue.roundToInt().coerceIn(1, 120)
                    val timeFormatted = if (selectedMins == 60) {
                        "1 hour"
                    } else if (selectedMins == 120) {
                        "2 hours"
                    } else if (selectedMins > 60) {
                        "1 hr ${selectedMins - 60} mins"
                    } else if (selectedMins == 1) {
                        "1 minute"
                    } else {
                        "$selectedMins minutes"
                    }

                    Text(
                        text = buildAnnotatedString {
                            append("Stop playing in ")
                            withStyle(style = SpanStyle(color = SpotifyGreen, fontWeight = FontWeight.Bold)) {
                                append(timeFormatted)
                            }
                        },
                        color = textPrimary,
                        fontSize = 16.sp,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Slider(
                        value = customSliderValue,
                        onValueChange = { customSliderValue = it },
                        valueRange = 1f..120f,
                        colors = SliderDefaults.colors(
                            thumbColor = SpotifyGreen,
                            activeTrackColor = SpotifyGreen,
                            inactiveTrackColor = Color(0xFF3E3E3E)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    // Tick Labels below slider
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(text = "1 min", color = TextSubdued, fontSize = 12.sp)
                        Text(text = "30 min", color = TextSubdued, fontSize = 12.sp)
                        Text(text = "60 min", color = TextSubdued, fontSize = 12.sp)
                        Text(text = "90 min", color = TextSubdued, fontSize = 12.sp)
                        Text(text = "120 min", color = TextSubdued, fontSize = 12.sp)
                    }

                    Spacer(modifier = Modifier.height(28.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = { isCustomMode = false },
                            colors = ButtonDefaults.textButtonColors(contentColor = TextSubdued)
                        ) {
                            Text(
                                text = "Cancel",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        TextButton(
                            onClick = {
                                viewModel.setSleepTimer(selectedMins)
                                Toast.makeText(
                                    context,
                                    "Sleep timer set for $timeFormatted",
                                    Toast.LENGTH_SHORT
                                ).show()
                                onDismiss()
                            },
                            colors = ButtonDefaults.textButtonColors(contentColor = SpotifyGreen)
                        ) {
                            Text(
                                text = "Finished",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            } else {
                // ─── STANDARD OPTIONS MENU ───────────────────────────────────────────
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 28.dp)
                ) {
                    Text(
                        text = "Sleep timer",
                        color = textPrimary,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(bottom = 16.dp)
                    )

                    // Option: 10 minutes
                    val is10Selected = sleepTimerMinutes == 10 && !isEndOfTrack
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                viewModel.setSleepTimer(10)
                                Toast.makeText(context, "Sleep timer set for 10 minutes", Toast.LENGTH_SHORT).show()
                                onDismiss()
                            }
                            .padding(vertical = 14.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "10 minutes",
                            color = if (is10Selected) appColors.primaryAccent else textPrimary,
                            fontSize = 16.sp,
                            fontWeight = if (is10Selected) FontWeight.Bold else FontWeight.Medium,
                            modifier = Modifier.weight(1f)
                        )
                        if (is10Selected) {
                            Icon(
                                painter = painterResource(id = R.drawable.encore_icon_check_24),
                                contentDescription = "Selected",
                                tint = SpotifyGreen,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    // Option: 30 minutes
                    val is30Selected = sleepTimerMinutes == 30 && !isEndOfTrack
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                viewModel.setSleepTimer(30)
                                Toast.makeText(context, "Sleep timer set for 30 minutes", Toast.LENGTH_SHORT).show()
                                onDismiss()
                            }
                            .padding(vertical = 14.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "30 minutes",
                            color = if (is30Selected) appColors.primaryAccent else textPrimary,
                            fontSize = 16.sp,
                            fontWeight = if (is30Selected) FontWeight.Bold else FontWeight.Medium,
                            modifier = Modifier.weight(1f)
                        )
                        if (is30Selected) {
                            Icon(
                                painter = painterResource(id = R.drawable.encore_icon_check_24),
                                contentDescription = "Selected",
                                tint = SpotifyGreen,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    // Option: End of track
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                viewModel.setSleepTimerEndOfTrack()
                                Toast.makeText(
                                    context,
                                    "Playback will stop at the end of this track",
                                    Toast.LENGTH_SHORT
                                ).show()
                                onDismiss()
                            }
                            .padding(vertical = 14.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "End of track",
                            color = if (isEndOfTrack) appColors.primaryAccent else textPrimary,
                            fontSize = 16.sp,
                            fontWeight = if (isEndOfTrack) FontWeight.Bold else FontWeight.Medium,
                            modifier = Modifier.weight(1f)
                        )
                        if (isEndOfTrack) {
                            Icon(
                                painter = painterResource(id = R.drawable.encore_icon_check_24),
                                contentDescription = "Selected",
                                tint = SpotifyGreen,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    // Option: Custom
                    val isCustomSelected = sleepTimerMinutes != null &&
                            sleepTimerMinutes != 10 &&
                            sleepTimerMinutes != 30 &&
                            !isEndOfTrack
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                isCustomMode = true
                            }
                            .padding(vertical = 14.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Custom",
                                color = if (isCustomSelected) appColors.primaryAccent else textPrimary,
                                fontSize = 16.sp,
                                fontWeight = if (isCustomSelected) FontWeight.Bold else FontWeight.Medium
                            )
                            if (isCustomSelected && sleepTimerMinutes != null) {
                                Text(
                                    text = "$sleepTimerMinutes minutes remaining",
                                    color = SpotifyGreen,
                                    fontSize = 12.sp
                                )
                            }
                        }
                        if (isCustomSelected) {
                            Icon(
                                painter = painterResource(id = R.drawable.encore_icon_check_24),
                                contentDescription = "Selected",
                                tint = SpotifyGreen,
                                modifier = Modifier.size(20.dp)
                            )
                        } else {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_chevron_right),
                                contentDescription = "Open custom",
                                tint = TextSubdued,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    // Option: Turn off timer (if active)
                    if (sleepTimerMinutes != null || isEndOfTrack) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    viewModel.cancelSleepTimer()
                                    Toast.makeText(context, "Sleep timer turned off", Toast.LENGTH_SHORT).show()
                                    onDismiss()
                                }
                                .padding(vertical = 14.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Turn off timer",
                                color = Color(0xFFFF5252),
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }
    }
}
