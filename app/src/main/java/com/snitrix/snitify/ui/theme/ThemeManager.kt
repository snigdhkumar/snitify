package com.snitrix.snitify.ui.theme

import android.app.UiModeManager
import android.content.Context
import android.content.SharedPreferences
import android.content.res.Configuration
import android.os.Build
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ThemeMode(val key: String, val displayName: String) {
    AUTO("auto", "Auto"),
    LIGHT("light", "Light"),
    DARK("dark", "Dark")
}

enum class AppTheme(val key: String, val displayName: String) {
    BLOOD_RED("blood_red", "Blood Red"),
    CLASSIC_PINK("classic_pink", "Classic Pink"),
    EMERALD_GREEN("emerald_green", "Emerald Green"),
    SAPPHIRE_BLUE("sapphire_blue", "Sapphire Blue"),
    GOLD_SUNSET("gold_sunset", "Gold Sunset"),
    OLED_PURE_BLACK("oled_pure_black", "OLED Pure Black"),
    RHYTHM_HUES_LIGHT("rhythm_hues_light", "Light Mode")
}

enum class PlayerBackgroundStyle(val key: String, val displayName: String) {
    BLURRED_COVER("blurred", "Blurred Artwork"),
    DYNAMIC_GRADIENT("gradient", "Dynamic Gradient"),
    SOLID_DARK("solid", "Solid Dark")
}

data class AppThemeColors(
    val primaryAccent: Color,
    val primaryAccentBright: Color,
    val background: Color,
    val gradientTop: Color,
    val gradientMid: Color,
    val isLight: Boolean = false,
    val surfaceLowest: Color = Color(0xFF121212),
    val surfaceLow: Color = Color(0xFF181818),
    val surface: Color = Color(0xFF282828),
    val surfaceHigh: Color = Color(0xFF2E2E2E),
    val surfaceHighest: Color = Color(0xFF383838),
    val onBackground: Color = Color.White,
    val onSurfaceVariant: Color = Color(0xFFB3B3B3),
    val divider: Color = Color(0xFF2A2A2A)
)

val BloodRedThemeColors = AppThemeColors(
    primaryAccent = Color(0xFFE50914),
    primaryAccentBright = Color(0xFFFF2E3B),
    background = Color(0xFF0B0B0B),
    gradientTop = Color(0xFF000000),
    gradientMid = Color(0xFF000000)
)

val ClassicPinkThemeColors = AppThemeColors(
    primaryAccent = Color(0xFFFF4081),
    primaryAccentBright = Color(0xFFFF80AB),
    background = Color(0xFF0B0B0B),
    gradientTop = Color(0xFF000000),
    gradientMid = Color(0xFF000000)
)

val EmeraldGreenThemeColors = AppThemeColors(
    primaryAccent = Color(0xFF1DB954),
    primaryAccentBright = Color(0xFF1ED760),
    background = Color(0xFF111112),
    gradientTop = Color(0xFF5E5648),
    gradientMid = Color(0xFF2D2923),
    surfaceLowest = Color(0xFF111112),
    surfaceLow = Color(0xFF1A1A1C),
    surface = Color(0xFF1E1E21),
    surfaceHigh = Color(0xFF28282C),
    surfaceHighest = Color(0xFF323236),
    onBackground = Color(0xFFF5F3EF),
    onSurfaceVariant = Color(0xFF98989C),
    divider = Color(0x14FFFFFF)
)

val SapphireBlueThemeColors = AppThemeColors(
    primaryAccent = Color(0xFF1E88E5),
    primaryAccentBright = Color(0xFF42A5F5),
    background = Color(0xFF0B0B0B),
    gradientTop = Color(0xFF000000),
    gradientMid = Color(0xFF000000)
)

val GoldSunsetThemeColors = AppThemeColors(
    primaryAccent = Color(0xFFFFA000),
    primaryAccentBright = Color(0xFFFFB300),
    background = Color(0xFF0B0B0B),
    gradientTop = Color(0xFF000000),
    gradientMid = Color(0xFF000000)
)

val OledPureBlackThemeColors = AppThemeColors(
    primaryAccent = Color(0xFF1DB954),
    primaryAccentBright = Color(0xFF1ED760),
    background = Color(0xFF000000),
    gradientTop = Color(0xFF000000),
    gradientMid = Color(0xFF000000)
)

val RhythmHuesLightThemeColors = AppThemeColors(
    primaryAccent = Color(0xFF026E00),
    primaryAccentBright = Color(0xFF58B947),
    background = Color(0xFFFFF9ED),
    gradientTop = Color(0xFFF4EDE1),
    gradientMid = Color(0xFFFFF9ED),
    isLight = true,
    surfaceLowest = Color(0xFFFFFFFF),
    surfaceLow = Color(0xFFF9F3E7),
    surface = Color(0xFFF4EDE1),
    surfaceHigh = Color(0xFFEEE8DB),
    surfaceHighest = Color(0xFFE8E2D6),
    onBackground = Color(0xFF1E1C14),
    onSurfaceVariant = Color(0xFF3F4A3B),
    divider = Color(0xFFE8E2D6)
)

val LocalAppThemeColors = compositionLocalOf { EmeraldGreenThemeColors }

object ThemeManager {
    private const val PREFS_NAME = "metrolist_theme_prefs"
    private const val KEY_THEME = "selected_theme"
    private const val KEY_THEME_MODE = "selected_theme_mode"
    private const val KEY_OS_NIGHT_SYNCED = "os_night_mode_synced"
    private const val KEY_WAVY_SLIDER = "wavy_slider_enabled"
    private const val KEY_BG_STYLE = "player_bg_style"
    private const val KEY_THUMBNAIL_ROTATION = "thumbnail_rotation_enabled"
    private const val KEY_LYRICS_ENABLED = "now_playing_lyrics_enabled"

    private var appContext: Context? = null
    private var prefs: SharedPreferences? = null
    private var isSystemDark: Boolean = true
    private var preferredDarkTheme: AppTheme = AppTheme.EMERALD_GREEN

    private val _themeMode = MutableStateFlow(ThemeMode.AUTO)
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    private val _currentTheme = MutableStateFlow(AppTheme.EMERALD_GREEN)
    val currentTheme: StateFlow<AppTheme> = _currentTheme.asStateFlow()

    private val _themeColors = MutableStateFlow(EmeraldGreenThemeColors)
    val themeColors: StateFlow<AppThemeColors> = _themeColors.asStateFlow()

    private val _wavySliderEnabled = MutableStateFlow(false)
    val wavySliderEnabled: StateFlow<Boolean> = _wavySliderEnabled.asStateFlow()

    private val _thumbnailRotationEnabled = MutableStateFlow(true)
    val thumbnailRotationEnabled: StateFlow<Boolean> = _thumbnailRotationEnabled.asStateFlow()

    private val _playerBgStyle = MutableStateFlow(PlayerBackgroundStyle.DYNAMIC_GRADIENT)
    val playerBgStyle: StateFlow<PlayerBackgroundStyle> = _playerBgStyle.asStateFlow()

    private val _lyricsEnabled = MutableStateFlow(true)
    val lyricsEnabled: StateFlow<Boolean> = _lyricsEnabled.asStateFlow()

    fun init(context: Context) {
        if (appContext == null) {
            appContext = context.applicationContext
        }
        if (prefs == null) {
            prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            isSystemDark = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES

            val savedThemeKey = prefs?.getString(KEY_THEME, null)
            val savedDarkTheme = savedThemeKey
                ?.let { key -> AppTheme.entries.firstOrNull { it.key == key && it != AppTheme.RHYTHM_HUES_LIGHT } }
            if (savedDarkTheme != null) {
                preferredDarkTheme = savedDarkTheme
            }

            val savedModeKey = prefs?.getString(KEY_THEME_MODE, null)
            val mode = if (savedModeKey != null) {
                ThemeMode.entries.firstOrNull { it.key == savedModeKey } ?: ThemeMode.AUTO
            } else {
                when {
                    savedThemeKey == AppTheme.RHYTHM_HUES_LIGHT.key -> ThemeMode.LIGHT
                    savedThemeKey != null -> ThemeMode.DARK
                    else -> ThemeMode.AUTO
                }
            }
            _themeMode.value = mode
            applyResolvedTheme()

            if (prefs?.getString(KEY_OS_NIGHT_SYNCED, null) != mode.key) {
                syncApplicationNightMode(mode)
            }

            val wavy = prefs?.getBoolean(KEY_WAVY_SLIDER, false) ?: false
            _wavySliderEnabled.value = wavy

            val rotation = prefs?.getBoolean(KEY_THUMBNAIL_ROTATION, true) ?: true
            _thumbnailRotationEnabled.value = rotation

            val bgKey = prefs?.getString(KEY_BG_STYLE, PlayerBackgroundStyle.DYNAMIC_GRADIENT.key) ?: PlayerBackgroundStyle.DYNAMIC_GRADIENT.key
            val bgStyle = PlayerBackgroundStyle.entries.firstOrNull { it.key == bgKey } ?: PlayerBackgroundStyle.DYNAMIC_GRADIENT
            _playerBgStyle.value = bgStyle

            val lyrics = prefs?.getBoolean(KEY_LYRICS_ENABLED, true) ?: true
            _lyricsEnabled.value = lyrics
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        _themeMode.value = mode
        prefs?.edit()?.putString(KEY_THEME_MODE, mode.key)?.apply()
        syncApplicationNightMode(mode)
        applyResolvedTheme()
    }

    fun updateSystemDarkMode(systemIsDark: Boolean) {
        if (isSystemDark != systemIsDark) {
            isSystemDark = systemIsDark
            if (_themeMode.value == ThemeMode.AUTO) {
                applyResolvedTheme()
            }
        }
    }

    fun setTheme(theme: AppTheme) {
        val targetMode = if (theme != AppTheme.RHYTHM_HUES_LIGHT) {
            preferredDarkTheme = theme
            ThemeMode.DARK
        } else {
            ThemeMode.LIGHT
        }
        _themeMode.value = targetMode
        prefs?.edit()
            ?.putString(KEY_THEME, theme.key)
            ?.putString(KEY_THEME_MODE, targetMode.key)
            ?.apply()
        syncApplicationNightMode(targetMode)
        setThemeInternal(theme)
    }

    private fun syncApplicationNightMode(mode: ThemeMode) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        val ctx = appContext ?: return
        try {
            val uiModeManager = ctx.getSystemService(UiModeManager::class.java) ?: return
            val targetNightMode = when (mode) {
                ThemeMode.AUTO -> UiModeManager.MODE_NIGHT_AUTO
                ThemeMode.LIGHT -> UiModeManager.MODE_NIGHT_NO
                ThemeMode.DARK -> UiModeManager.MODE_NIGHT_YES
            }
            uiModeManager.setApplicationNightMode(targetNightMode)
            prefs?.edit()?.putString(KEY_OS_NIGHT_SYNCED, mode.key)?.apply()
        } catch (_: Throwable) {
        }
    }

    private fun applyResolvedTheme() {
        val resolved = when (_themeMode.value) {
            ThemeMode.AUTO -> if (isSystemDark) preferredDarkTheme else AppTheme.RHYTHM_HUES_LIGHT
            ThemeMode.LIGHT -> AppTheme.RHYTHM_HUES_LIGHT
            ThemeMode.DARK -> preferredDarkTheme
        }
        setThemeInternal(resolved)
    }

    fun setWavySliderEnabled(enabled: Boolean) {
        prefs?.edit()?.putBoolean(KEY_WAVY_SLIDER, enabled)?.apply()
        _wavySliderEnabled.value = enabled
    }

    fun setThumbnailRotationEnabled(enabled: Boolean) {
        prefs?.edit()?.putBoolean(KEY_THUMBNAIL_ROTATION, enabled)?.apply()
        _thumbnailRotationEnabled.value = enabled
    }

    fun setPlayerBgStyle(style: PlayerBackgroundStyle) {
        prefs?.edit()?.putString(KEY_BG_STYLE, style.key)?.apply()
        _playerBgStyle.value = style
    }

    fun setLyricsEnabled(enabled: Boolean) {
        prefs?.edit()?.putBoolean(KEY_LYRICS_ENABLED, enabled)?.apply()
        _lyricsEnabled.value = enabled
    }

    private fun setThemeInternal(theme: AppTheme) {
        _currentTheme.value = theme
        _themeColors.value = when (theme) {
            AppTheme.BLOOD_RED -> BloodRedThemeColors
            AppTheme.CLASSIC_PINK -> ClassicPinkThemeColors
            AppTheme.EMERALD_GREEN -> EmeraldGreenThemeColors
            AppTheme.SAPPHIRE_BLUE -> SapphireBlueThemeColors
            AppTheme.GOLD_SUNSET -> GoldSunsetThemeColors
            AppTheme.OLED_PURE_BLACK -> OledPureBlackThemeColors
            AppTheme.RHYTHM_HUES_LIGHT -> RhythmHuesLightThemeColors
        }
    }
}
