package com.snitrix.snitify.ui.component.playlist

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.snitrix.snitify.R
import com.snitrix.snitify.data.model.Song
import com.snitrix.snitify.playback.DownloadProgress
import com.snitrix.snitify.playback.DownloadStatus
import com.snitrix.snitify.ui.component.DownloadThumbnailOverlay
import com.snitrix.snitify.ui.component.RowVisualizer
import com.snitrix.snitify.ui.component.SpotifyAsyncImage
import com.snitrix.snitify.ui.component.TransparentDialogSystemBars
import com.snitrix.snitify.ui.theme.AppThemeColors
import com.snitrix.snitify.ui.theme.AppDimens
import com.snitrix.snitify.ui.theme.BackgroundBlack
import com.snitrix.snitify.ui.theme.CircularSp
import com.snitrix.snitify.ui.theme.TextSecondary
import com.snitrix.snitify.ui.theme.responsiveSheetContent

@Composable
fun CollectionStickyTopBar(
    title: String,
    searchPlaceholder: String,
    hasItems: Boolean,
    collapseFraction: Float,
    isSearchActive: Boolean,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onActivateSearch: () -> Unit,
    onCloseSearch: () -> Unit,
    onBack: () -> Unit,
    searchFocusRequester: FocusRequester,
    appColors: AppThemeColors,
    modifier: Modifier = Modifier
) {
    val keyboardController = LocalSoftwareKeyboardController.current
    val toolbarAlpha = collapseFraction.coerceIn(0f, 1f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .zIndex(10f)
            .background(
                if (isSearchActive || collapseFraction > 0.6f) {
                    appColors.background.copy(alpha = if (isSearchActive) 0.95f else ((collapseFraction - 0.6f) * 2.5f).coerceIn(0f, 1f))
                } else {
                    appColors.background.copy(alpha = toolbarAlpha)
                }
            )
            .statusBarsPadding()
    ) {
        if (isSearchActive) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = AppDimens.TopBarMinHeight)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = {
                    keyboardController?.hide()
                    onCloseSearch()
                }) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_back),
                        contentDescription = "Back",
                        tint = appColors.onBackground,
                        modifier = Modifier.size(24.dp)
                    )
                }

                BasicTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    singleLine = true,
                    textStyle = TextStyle(
                        color = appColors.onBackground,
                        fontSize = 16.sp,
                        fontFamily = CircularSp,
                        fontWeight = FontWeight.Normal
                    ),
                    cursorBrush = SolidColor(appColors.primaryAccent),
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 8.dp)
                        .focusRequester(searchFocusRequester),
                    decorationBox = { innerTextField ->
                        Box(contentAlignment = Alignment.CenterStart) {
                            if (searchQuery.isEmpty()) {
                                Text(
                                    text = searchPlaceholder,
                                    color = Color(0xFFA7A7A7),
                                    fontSize = 16.sp,
                                    fontFamily = CircularSp
                                )
                            }
                            innerTextField()
                        }
                    }
                )

                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchQueryChange("") }) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_close),
                            contentDescription = "Clear",
                            tint = TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = AppDimens.TopBarMinHeight)
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val barGlassBg = if (appColors.isLight) appColors.surface else Color.White.copy(alpha = 0.11f)
                val barGlassBorder = if (appColors.isLight) appColors.divider else Color.White.copy(alpha = 0.08f)

                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(barGlassBg)
                        .border(1.dp, barGlassBorder, CircleShape)
                        .clickable(onClick = onBack),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_back),
                        contentDescription = "Back",
                        tint = appColors.onBackground,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                if (collapseFraction > 0.4f) {
                    Text(
                        text = title,
                        color = appColors.onBackground,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = CircularSp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 4.dp)
                    )
                } else if (hasItems) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = AppDimens.CompactSearchPillMinHeight)
                            .clip(CircleShape)
                            .background(if (appColors.isLight) appColors.surfaceLowest else Color.White.copy(alpha = 0.10f))
                            .border(1.dp, barGlassBorder, CircleShape)
                            .clickable(onClick = onActivateSearch)
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_search),
                                contentDescription = "Search",
                                tint = appColors.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Search in $title",
                                color = appColors.onSurfaceVariant,
                                fontSize = 13.sp,
                                fontFamily = CircularSp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(44.dp))
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CollectionTrackRow(
    song: Song,
    isCurrentTrack: Boolean,
    isPlaying: Boolean,
    isDownloaded: Boolean,
    dlProgress: DownloadProgress?,
    appColors: AppThemeColors,
    onPlayClick: () -> Unit,
    onThumbnailClick: () -> Unit,
    onOptionsClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .combinedClickable(
                    onClick = onPlayClick,
                    onLongClick = onOptionsClick
                )
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (appColors.isLight) appColors.surface else Color(0xFF262626))
                    .combinedClickable(
                        onClick = onThumbnailClick,
                        onLongClick = onOptionsClick
                    ),
                contentAlignment = Alignment.Center
            ) {
                SpotifyAsyncImage(
                    model = song.finalCover,
                    contentDescription = song.title,
                    contentScale = ContentScale.Crop,
                    shape = RoundedCornerShape(4.dp),
                    fallbackIconRes = R.drawable.encore_icon_track_24,
                    modifier = Modifier.fillMaxSize()
                )

                if (dlProgress != null && (dlProgress.status == DownloadStatus.DOWNLOADING || dlProgress.status == DownloadStatus.PENDING)) {
                    DownloadThumbnailOverlay(progressPercent = dlProgress.percent)
                } else if (isCurrentTrack) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                if (isPlaying) appColors.primaryAccent.copy(alpha = 0.55f)
                                else Color.Black.copy(alpha = 0.45f)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(
                                id = if (isPlaying) R.drawable.ic_pause else R.drawable.ic_play
                            ),
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = song.title,
                    color = if (isCurrentTrack) appColors.primaryAccent else appColors.onBackground,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = CircularSp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                if (dlProgress != null && (dlProgress.status == DownloadStatus.DOWNLOADING || dlProgress.status == DownloadStatus.PENDING)) {
                    Text(
                        text = "Downloading... ${dlProgress.percent}%",
                        color = appColors.primaryAccent,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        fontFamily = CircularSp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                } else {
                    Text(
                        text = song.artist,
                        color = appColors.onSurfaceVariant,
                        fontSize = 13.sp,
                        fontFamily = CircularSp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (isCurrentTrack && (dlProgress == null || (dlProgress.status != DownloadStatus.DOWNLOADING && dlProgress.status != DownloadStatus.PENDING))) {
                RowVisualizer(isPlaying = isPlaying, color = appColors.primaryAccent)
            } else if (isDownloaded && (dlProgress == null || (dlProgress.status != DownloadStatus.DOWNLOADING && dlProgress.status != DownloadStatus.PENDING))) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = "Downloaded",
                    tint = appColors.primaryAccent,
                    modifier = Modifier.size(16.dp)
                )
            }

            IconButton(onClick = onOptionsClick) {
                Icon(
                    painter = painterResource(id = R.drawable.encore_icon_more_android_24),
                    contentDescription = "Song Options",
                    tint = appColors.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        HorizontalDivider(color = appColors.divider, thickness = 0.5.dp)
    }
}

@Composable
fun PlayPauseLoadingIcon(
    isPlaying: Boolean,
    isLoading: Boolean,
    tint: Color,
    iconSize: Dp = 22.dp,
    spinnerSize: Dp = 40.dp,
    strokeWidth: Dp = 2.5.dp
) {
    Box(contentAlignment = Alignment.Center) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(spinnerSize),
                color = tint,
                trackColor = tint.copy(alpha = 0.16f),
                strokeWidth = strokeWidth
            )
            Icon(
                painter = painterResource(id = R.drawable.encore_icon_pause_24),
                contentDescription = "Loading",
                tint = tint,
                modifier = Modifier.size((iconSize.value * 0.82f).dp)
            )
        } else {
            Icon(
                painter = painterResource(
                    id = if (isPlaying) R.drawable.encore_icon_pause_24 else R.drawable.encore_icon_play_24
                ),
                contentDescription = if (isPlaying) "Pause" else "Play",
                tint = tint,
                modifier = Modifier
                    .size(iconSize)
                    .padding(start = if (isPlaying) 0.dp else 2.dp)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CollectionOptionsBottomSheet(
    title: String,
    subtitle: String,
    coverUrl: String?,
    isSavedInLibrary: Boolean,
    sortMode: Int,
    appColors: AppThemeColors,
    onDismiss: () -> Unit,
    onAddToLibrary: () -> Unit,
    onAddToThisPlaylist: () -> Unit,
    onDeleteFromLibrary: () -> Unit,
    onCycleSort: () -> Unit,
    onDownloadAll: () -> Unit,
    onShare: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = if (appColors.isLight) appColors.surfaceLowest else Color(0xFF1E1E1E),
        scrimColor = Color.Black.copy(alpha = 0.5f),
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(vertical = 10.dp)
                    .width(36.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color(0xFF555555))
            )
        }
    ) {
        com.snitrix.snitify.ui.component.TransparentSystemBarsForDialog()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .responsiveSheetContent()
                .padding(top = 8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(8.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    SpotifyAsyncImage(
                        model = coverUrl,
                        contentDescription = title,
                        contentScale = ContentScale.Crop,
                        fallbackIconRes = R.drawable.encore_icon_track_24,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Spacer(modifier = Modifier.width(14.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        color = appColors.onBackground,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (subtitle.isNotBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = subtitle,
                            color = appColors.onSurfaceVariant,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            HorizontalDivider(color = appColors.divider, thickness = 0.5.dp)
            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        onDismiss()
                        onShare()
                    }
                    .padding(vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.encore_icon_share_android_24),
                    contentDescription = null,
                    tint = appColors.onBackground,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(18.dp))
                Text("Share", color = appColors.onBackground, fontSize = 16.sp, fontWeight = FontWeight.Medium)
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        onDismiss()
                        if (isSavedInLibrary) onAddToThisPlaylist() else onAddToLibrary()
                    }
                    .padding(vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.encore_icon_plus_24),
                    contentDescription = null,
                    tint = appColors.onBackground,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(18.dp))
                Text(
                    text = if (isSavedInLibrary) "Add to this playlist" else "Add to library",
                    color = appColors.onBackground,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        onDismiss()
                        onCycleSort()
                    }
                    .padding(vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.encore_icon_sort_by_16),
                    contentDescription = null,
                    tint = appColors.onBackground,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(18.dp))
                val sortLabel = when (sortMode) {
                    1 -> "Sort playlist (A–Z)"
                    2 -> "Sort playlist (Z–A)"
                    else -> "Sort playlist"
                }
                Text(
                    text = sortLabel,
                    color = appColors.onBackground,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        onDismiss()
                        onDownloadAll()
                    }
                    .padding(vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.encore_icon_download_24),
                    contentDescription = null,
                    tint = appColors.onBackground,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(18.dp))
                Text(
                    text = "Download all",
                    color = appColors.onBackground,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            if (isSavedInLibrary) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            onDismiss()
                            onDeleteFromLibrary()
                        }
                        .padding(vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_delete),
                        contentDescription = null,
                        tint = appColors.onBackground,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(18.dp))
                    Text(
                        text = "Delete playlist",
                        color = appColors.onBackground,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}
