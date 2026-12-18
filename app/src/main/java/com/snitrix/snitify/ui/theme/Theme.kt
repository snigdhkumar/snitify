package com.snitrix.snitify.ui.theme

import android.app.Activity
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

@Composable
fun MetrolistSnitrixAndroidTheme(
    content: @Composable () -> Unit
) {
    val systemIsDark = isSystemInDarkTheme()
    LaunchedEffect(systemIsDark) {
        ThemeManager.updateSystemDarkMode(systemIsDark)
    }
    val appColors by ThemeManager.themeColors.collectAsState()

    val colorScheme = if (appColors.isLight) {
        lightColorScheme(
            primary = appColors.primaryAccent,
            secondary = appColors.primaryAccentBright,
            tertiary = AccentBlueProgress,
            background = appColors.background,
            surface = appColors.surfaceLow,
            surfaceVariant = appColors.surface,
            onPrimary = Color.White,
            onSecondary = Color(0xFF014500),
            onBackground = appColors.onBackground,
            onSurface = appColors.onBackground,
            onSurfaceVariant = appColors.onSurfaceVariant
        )
    } else {
        darkColorScheme(
            primary = appColors.primaryAccent,
            secondary = appColors.primaryAccent,
            tertiary = AccentBlueProgress,
            background = appColors.background,
            surface = appColors.background,
            surfaceVariant = appColors.surface,
            onPrimary = Color.White,
            onSecondary = Color.White,
            onBackground = appColors.onBackground,
            onSurface = appColors.onBackground,
            onSurfaceVariant = appColors.onSurfaceVariant
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        LaunchedEffect(appColors.isLight) {
            val window = (view.context as? Activity)?.window ?: return@LaunchedEffect
            val insetsController = WindowCompat.getInsetsController(window, window.decorView)
            insetsController.isAppearanceLightStatusBars = appColors.isLight
            insetsController.isAppearanceLightNavigationBars = appColors.isLight
        }
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val insetsController = WindowCompat.getInsetsController(window, window.decorView)
            window.statusBarColor = Color.Transparent.toArgb()
            window.navigationBarColor = Color.Transparent.toArgb()
            insetsController.isAppearanceLightStatusBars = appColors.isLight
            insetsController.isAppearanceLightNavigationBars = appColors.isLight
        }
    }

    CompositionLocalProvider(LocalAppThemeColors provides appColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content
        )
    }
}