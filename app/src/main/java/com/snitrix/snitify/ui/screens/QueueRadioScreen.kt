package com.snitrix.snitify.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.snitrix.snitify.R
import com.snitrix.snitify.ui.component.SpotifyAsyncImage
import com.snitrix.snitify.ui.theme.CircularSp
import com.snitrix.snitify.ui.theme.LocalAppThemeColors
import com.snitrix.snitify.ui.viewmodel.MusicViewModel

enum class QueueRadioTab {
    MOOD_RADIO,
    QUEUE
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QueueRadioScreen(
    initialTab: QueueRadioTab = QueueRadioTab.MOOD_RADIO,
    viewModel: MusicViewModel,
    onAddTrackToQueue: () -> Unit,
    onBackClick: () -> Unit,
    bottomPadding: Dp = 140.dp,
    modifier: Modifier = Modifier
) {
    BackHandler { onBackClick() }

    val appColors = LocalAppThemeColors.current
    val pagerScope = rememberCoroutineScope()
    val pagerState = rememberPagerState(
        initialPage = if (initialTab == QueueRadioTab.MOOD_RADIO) 0 else 1,
        pageCount = { 2 }
    )
    var selectedTab by remember(initialTab) { mutableStateOf(initialTab) }
    LaunchedEffect(pagerState.currentPage) {
        selectedTab = if (pagerState.currentPage == 0) QueueRadioTab.MOOD_RADIO else QueueRadioTab.QUEUE
    }
    var customMixPrompt by remember { mutableStateOf("") }

    val currentTrack by viewModel.currentTrack.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()
    val queue by viewModel.queue.collectAsState()
    val isBuildingRadio by viewModel.isBuildingRadio.collectAsState()
    val activeRadioSeed by viewModel.activeRadioSeed.collectAsState()

    val infiniteTransition = rememberInfiniteTransition(label = "sonic_orb")
    val orbAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(12000, easing = LinearEasing)),
        label = "orb_spin"
    )
    val eqPulse by infiniteTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(560), RepeatMode.Reverse),
        label = "eq_pulse"
    )

    val topGlow = Brush.verticalGradient(
        colors = if (appColors.isLight) {
            listOf(appColors.gradientTop, appColors.background)
        } else {
            listOf(Color(0xFF4A2323), Color(0xFF131B17), appColors.background)
        }
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(appColors.background)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(290.dp)
                .background(topGlow)
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            // Top Bar with Segmented Switcher
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(
                            if (appColors.isLight) appColors.surfaceLowest.copy(alpha = 0.9f)
                            else Color.Black.copy(alpha = 0.35f)
                        )
                        .clickable { onBackClick() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.encore_icon_arrow_left_24),
                        contentDescription = "Back",
                        tint = appColors.onBackground,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Spacer(modifier = Modifier.weight(1f))

                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (appColors.isLight) appColors.surface else Color(0xFF1E1E22))
                        .border(1.dp, appColors.divider, CircleShape)
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf(
                        QueueRadioTab.MOOD_RADIO to "Mood Radio",
                        QueueRadioTab.QUEUE to "Queue (${queue.size})"
                    ).forEach { (tab, label) ->
                        val active = selectedTab == tab
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (active) appColors.primaryAccent else Color.Transparent)
                                .clickable {
                                    selectedTab = tab
                                    pagerScope.launch {
                                        pagerState.animateScrollToPage(if (tab == QueueRadioTab.MOOD_RADIO) 0 else 1)
                                    }
                                }
                                .padding(horizontal = 14.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = label,
                                color = if (active) (if (appColors.isLight) Color.White else Color(0xFF0B0B0B)) else appColors.onSurfaceVariant,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = CircularSp
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.weight(1f))
                Spacer(modifier = Modifier.size(40.dp))
            }

            HorizontalPager(
                state = pagerState,
                modifier = Modifier.weight(1f)
            ) { page ->
            if (page == 0) {
                val moods = listOf(
                    "Late Night R&B",
                    "Upbeat Pop",
                    "Deep Focus",
                    "Throwbacks",
                    "Workout",
                    "Lo-Fi Chill"
                )
                val currIdx = currentTrack?.let { ct -> queue.indexOfFirst { it.id == ct.id } } ?: -1
                val upNext = if (currIdx >= 0) queue.drop(currIdx + 1).take(10) else queue.take(10)

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Sonic Orb & Active Track Status
                    item {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier.size(138.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(134.dp)
                                        .rotate(if (isPlaying || isBuildingRadio) orbAngle else 0f)
                                        .clip(CircleShape)
                                        .background(
                                            Brush.sweepGradient(
                                                listOf(
                                                    Color(0xFF1ED760),
                                                    Color(0xFFDC2D23),
                                                    Color(0xFF1ED760)
                                                )
                                            )
                                        )
                                )
                                Box(
                                    modifier = Modifier
                                        .size(116.dp)
                                        .clip(CircleShape)
                                        .background(if (appColors.isLight) appColors.surfaceLowest else Color(0xFF151518)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isBuildingRadio) {
                                        CircularProgressIndicator(
                                            color = appColors.primaryAccent,
                                            modifier = Modifier.size(30.dp),
                                            strokeWidth = 3.dp
                                        )
                                    } else {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            listOf(18.dp, 28.dp, 22.dp, 14.dp).forEachIndexed { idx, baseH ->
                                                val scale = if (isPlaying) {
                                                    if (idx % 2 == 0) eqPulse else (1.25f - eqPulse * 0.6f)
                                                } else 0.45f
                                                Box(
                                                    modifier = Modifier
                                                        .width(4.dp)
                                                        .height(baseH * scale.coerceIn(0.35f, 1.1f))
                                                        .clip(CircleShape)
                                                        .background(appColors.primaryAccent)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = activeRadioSeed ?: currentTrack?.title ?: "Pick a vibe to start radio",
                                color = appColors.onBackground,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = CircularSp,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = if (currentTrack != null) {
                                    "Now playing: ${currentTrack!!.title} · ${currentTrack!!.artist}"
                                } else {
                                    "Tap any mood below or type an artist, song, or vibe"
                                },
                                color = appColors.onSurfaceVariant,
                                fontSize = 13.sp,
                                fontFamily = CircularSp,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Vibe Chips
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "Steer the vibe",
                                color = appColors.onBackground,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = CircularSp
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                moods.forEach { mood ->
                                    val selected = activeRadioSeed == mood
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(
                                                if (selected) appColors.primaryAccent
                                                else if (appColors.isLight) appColors.surfaceLowest else Color(0xFF1B1B1E)
                                            )
                                            .border(
                                                1.dp,
                                                if (selected) appColors.primaryAccent else appColors.divider,
                                                CircleShape
                                            )
                                            .clickable(enabled = !isBuildingRadio) {
                                                viewModel.startMoodRadio(mood)
                                            }
                                            .padding(horizontal = 14.dp, vertical = 9.dp)
                                    ) {
                                        Text(
                                            text = mood,
                                            color = if (selected) {
                                                if (appColors.isLight) Color.White else Color(0xFF0B0B0B)
                                            } else appColors.onBackground,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            fontFamily = CircularSp
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Custom Mix Prompt
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(if (appColors.isLight) appColors.surfaceLowest else Color(0xFF1A1A1D))
                                .border(1.dp, appColors.divider, RoundedCornerShape(18.dp))
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            BasicTextField(
                                value = customMixPrompt,
                                onValueChange = { customMixPrompt = it },
                                singleLine = true,
                                textStyle = TextStyle(
                                    color = appColors.onBackground,
                                    fontSize = 14.sp,
                                    fontFamily = CircularSp
                                ),
                                cursorBrush = SolidColor(appColors.primaryAccent),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                                keyboardActions = KeyboardActions(onSend = {
                                    if (customMixPrompt.isNotBlank() && !isBuildingRadio) {
                                        viewModel.startMoodRadio(customMixPrompt.trim())
                                        customMixPrompt = ""
                                    }
                                }),
                                modifier = Modifier.weight(1f),
                                decorationBox = { inner ->
                                    if (customMixPrompt.isEmpty()) {
                                        Text(
                                            text = "Artist, song, or mood to mix...",
                                            color = appColors.onSurfaceVariant,
                                            fontSize = 14.sp,
                                            fontFamily = CircularSp
                                        )
                                    }
                                    inner()
                                }
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(appColors.primaryAccent)
                                    .clickable(enabled = customMixPrompt.isNotBlank() && !isBuildingRadio) {
                                        viewModel.startMoodRadio(customMixPrompt.trim())
                                        customMixPrompt = ""
                                    }
                                    .padding(horizontal = 14.dp, vertical = 7.dp)
                            ) {
                                Text(
                                    text = "Mix",
                                    color = if (appColors.isLight) Color.White else Color(0xFF0B0B0B),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = CircularSp
                                )
                            }
                        }
                    }

                    // Up Next in Radio
                    if (upNext.isNotEmpty()) {
                        item {
                            Text(
                                text = "Coming up next",
                                color = appColors.onBackground,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = CircularSp
                            )
                        }
                        itemsIndexed(upNext, key = { idx, s -> "radio_next_${idx}_${s.id}" }) { _, song ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (appColors.isLight) appColors.surfaceLowest else Color(0xFF171719))
                                    .clickable {
                                        viewModel.playSongFromList(song, queue)
                                    }
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                SpotifyAsyncImage(
                                    model = song.finalCover,
                                    contentDescription = song.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = song.title,
                                        color = appColors.onBackground,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        fontFamily = CircularSp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = song.artist,
                                        color = appColors.onSurfaceVariant,
                                        fontSize = 12.sp,
                                        fontFamily = CircularSp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    item { Spacer(modifier = Modifier.height(bottomPadding)) }
                }
            } else {
                // Interactive Queue Tab
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(appColors.primaryAccent)
                                    .clickable { onAddTrackToQueue() }
                                    .padding(horizontal = 14.dp, vertical = 8.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.Add,
                                        contentDescription = null,
                                        tint = if (appColors.isLight) Color.White else Color(0xFF0B0B0B),
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Add track",
                                        color = if (appColors.isLight) Color.White else Color(0xFF0B0B0B),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = CircularSp
                                    )
                                }
                            }

                            if (currentTrack != null) {
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(if (appColors.isLight) appColors.surface else Color(0xFF1E1E22))
                                        .border(1.dp, appColors.divider, CircleShape)
                                        .clickable(enabled = !isBuildingRadio) {
                                            viewModel.startRadioFromSong(currentTrack!!)
                                        }
                                        .padding(horizontal = 14.dp, vertical = 8.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            painter = painterResource(id = R.drawable.encore_icon_track_24),
                                            contentDescription = null,
                                            tint = appColors.onBackground,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text(
                                            text = "Start Radio",
                                            color = appColors.onBackground,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            fontFamily = CircularSp
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.weight(1f))

                            if (queue.size > 1) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(if (appColors.isLight) appColors.surface else Color(0xFF1E1E22))
                                        .clickable { viewModel.clearQueue() },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        painter = painterResource(id = R.drawable.encore_icon_clear_24),
                                        contentDescription = "Clear queue",
                                        tint = appColors.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }

                    if (queue.isEmpty()) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 48.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Your queue is empty",
                                    color = appColors.onSurfaceVariant,
                                    fontSize = 15.sp,
                                    fontFamily = CircularSp
                                )
                            }
                        }
                    } else {
                        itemsIndexed(queue, key = { idx, s -> "q_item_${idx}_${s.id}" }) { index, song ->
                            val isActive = currentTrack?.id == song.id
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        if (isActive) appColors.primaryAccent.copy(alpha = 0.14f)
                                        else if (appColors.isLight) appColors.surfaceLowest else Color(0xFF171719)
                                    )
                                    .border(
                                        1.dp,
                                        if (isActive) appColors.primaryAccent.copy(alpha = 0.5f) else appColors.divider,
                                        RoundedCornerShape(14.dp)
                                    )
                                    .clickable {
                                        viewModel.playSongFromList(song, queue)
                                    }
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "#${index + 1}",
                                    color = if (isActive) appColors.primaryAccent else appColors.onSurfaceVariant,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.width(28.dp)
                                )
                                SpotifyAsyncImage(
                                    model = song.finalCover,
                                    contentDescription = song.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = song.title,
                                        color = if (isActive) appColors.primaryAccent else appColors.onBackground,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        fontFamily = CircularSp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = if (isActive) "Playing · ${song.artist}" else song.artist,
                                        color = appColors.onSurfaceVariant,
                                        fontSize = 12.sp,
                                        fontFamily = CircularSp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (index > 0) {
                                    Icon(
                                        imageVector = Icons.Default.KeyboardArrowUp,
                                        contentDescription = "Move up",
                                        tint = appColors.onSurfaceVariant,
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .clickable { viewModel.moveQueueItem(index, index - 1) }
                                            .padding(4.dp)
                                    )
                                }
                                if (index < queue.lastIndex) {
                                    Icon(
                                        imageVector = Icons.Default.KeyboardArrowDown,
                                        contentDescription = "Move down",
                                        tint = appColors.onSurfaceVariant,
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .clickable { viewModel.moveQueueItem(index, index + 1) }
                                            .padding(4.dp)
                                    )
                                }
                                if (!isActive) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Remove",
                                        tint = appColors.onSurfaceVariant,
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .clickable { viewModel.removeFromQueue(index) }
                                            .padding(5.dp)
                                    )
                                }
                            }
                        }
                    }

                    item { Spacer(modifier = Modifier.height(bottomPadding)) }
                }
            }
            }
        }
    }
}
