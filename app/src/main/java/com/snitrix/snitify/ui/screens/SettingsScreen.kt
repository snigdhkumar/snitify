package com.snitrix.snitify.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.snitrix.snitify.ui.screens.settings.AboutScreen
import com.snitrix.snitify.ui.screens.settings.AppUpdateStep
import com.snitrix.snitify.ui.screens.settings.BackupAndRestoreScreen
import com.snitrix.snitify.ui.screens.settings.ContentAndDisplayScreen
import com.snitrix.snitify.ui.screens.settings.DataSavingAndOfflineScreen
import com.snitrix.snitify.ui.screens.settings.MediaQualityScreen
import com.snitrix.snitify.ui.screens.settings.ProfileScreen
import com.snitrix.snitify.ui.screens.settings.SettingsMainStep
import com.snitrix.snitify.ui.screens.settings.StreamingQualityScreen

enum class SettingsSubScreen {
    MAIN,
    PROFILE,
    ABOUT,
    APP_UPDATE,
    MEDIA_QUALITY,
    STREAMING_QUALITY,
    CONTENT_AND_DISPLAY,
    DATA_SAVING,
    BACKUP_AND_RESTORE
}

@Composable
fun SettingsScreen(
    initialSubScreen: SettingsSubScreen = SettingsSubScreen.MAIN,
    onBackToHome: () -> Unit = {},
    onNavigateToArtist: (String) -> Unit = {},
    viewModel: com.snitrix.snitify.ui.viewmodel.MusicViewModel? = null,
    isPlayerOpen: Boolean = false,
    modifier: Modifier = Modifier
) {
    var currentSubScreen by remember(initialSubScreen) { mutableStateOf(initialSubScreen) }

    val currentTrack by (viewModel?.currentTrack?.collectAsState() ?: remember { mutableStateOf(null) })
    val bottomPadding = if (currentTrack != null) 160.dp else 100.dp

    // Handle Android back button when viewing sub-screens (only if Now Playing player is not open)
    BackHandler(enabled = currentSubScreen != SettingsSubScreen.MAIN && !isPlayerOpen) {
        currentSubScreen = SettingsSubScreen.MAIN
    }

    AnimatedContent(
        targetState = currentSubScreen,
        transitionSpec = {
            if (targetState != SettingsSubScreen.MAIN) {
                (slideInHorizontally(animationSpec = tween(200)) { it } + fadeIn(animationSpec = tween(200)))
                    .togetherWith(slideOutHorizontally(animationSpec = tween(200)) { -it } + fadeOut(animationSpec = tween(200)))
            } else {
                (slideInHorizontally(animationSpec = tween(200)) { -it } + fadeIn(animationSpec = tween(200)))
                    .togetherWith(slideOutHorizontally(animationSpec = tween(200)) { it } + fadeOut(animationSpec = tween(200)))
            }
        },
        modifier = modifier
            .fillMaxSize()
            .background(com.snitrix.snitify.ui.theme.LocalAppThemeColors.current.background),
        label = "settings_subscreen_transition"
    ) { subScreen ->
        when (subScreen) {
            SettingsSubScreen.MAIN -> SettingsMainStep(
                onNavigateToProfile = { currentSubScreen = SettingsSubScreen.PROFILE },
                onNavigateToAbout = { currentSubScreen = SettingsSubScreen.ABOUT },
                onNavigateToUpdate = { currentSubScreen = SettingsSubScreen.APP_UPDATE },
                onNavigateToMediaQuality = { currentSubScreen = SettingsSubScreen.MEDIA_QUALITY },
                onNavigateToContent = { currentSubScreen = SettingsSubScreen.CONTENT_AND_DISPLAY },
                onNavigateToDataSaving = { currentSubScreen = SettingsSubScreen.DATA_SAVING },
                onNavigateToBackup = { currentSubScreen = SettingsSubScreen.BACKUP_AND_RESTORE },
                onBackClick = onBackToHome,
                viewModel = viewModel,
                bottomPadding = bottomPadding
            )
            SettingsSubScreen.PROFILE -> ProfileScreen(
                onBackClick = { currentSubScreen = SettingsSubScreen.MAIN },
                viewModel = viewModel,
                onNavigateToArtist = onNavigateToArtist,
                bottomPadding = bottomPadding
            )
            SettingsSubScreen.ABOUT -> AboutScreen(
                onBackClick = { currentSubScreen = SettingsSubScreen.MAIN },
                bottomPadding = bottomPadding
            )
            SettingsSubScreen.APP_UPDATE -> AppUpdateStep(
                onBackClick = { currentSubScreen = SettingsSubScreen.MAIN },
                bottomPadding = bottomPadding
            )
            SettingsSubScreen.MEDIA_QUALITY -> MediaQualityScreen(
                onBackClick = { currentSubScreen = SettingsSubScreen.MAIN },
                onOpenStreamingQuality = { currentSubScreen = SettingsSubScreen.STREAMING_QUALITY },
                bottomPadding = bottomPadding
            )
            SettingsSubScreen.STREAMING_QUALITY -> StreamingQualityScreen(
                onBackClick = { currentSubScreen = SettingsSubScreen.MEDIA_QUALITY },
                bottomPadding = bottomPadding
            )
            SettingsSubScreen.CONTENT_AND_DISPLAY -> ContentAndDisplayScreen(
                onBackClick = { currentSubScreen = SettingsSubScreen.MAIN },
                bottomPadding = bottomPadding
            )
            SettingsSubScreen.DATA_SAVING -> DataSavingAndOfflineScreen(
                onBackClick = { currentSubScreen = SettingsSubScreen.MAIN },
                viewModel = viewModel,
                bottomPadding = bottomPadding
            )
            SettingsSubScreen.BACKUP_AND_RESTORE -> BackupAndRestoreScreen(
                onBackClick = { currentSubScreen = SettingsSubScreen.MAIN },
                viewModel = viewModel,
                bottomPadding = bottomPadding
            )
        }
    }
}
