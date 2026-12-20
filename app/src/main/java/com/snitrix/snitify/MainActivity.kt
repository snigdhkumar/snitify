package com.snitrix.snitify

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.metrolist.innertube.YouTube
import com.metrolist.innertube.models.YouTubeLocale
import com.snitrix.snitify.data.repository.MusicRepository
import com.snitrix.snitify.playback.PlaybackManager
import com.snitrix.snitify.ui.screens.MainScreen
import com.snitrix.snitify.ui.theme.MetrolistSnitrixAndroidTheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.snitrix.snitify.ui.viewmodel.MusicViewModel
import com.snitrix.snitify.ui.viewmodel.OnboardingViewModel
import com.snitrix.snitify.utils.cipher.CipherDeobfuscator
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import timber.log.Timber

import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen

class MainActivity : ComponentActivity() {

    private val viewModel: MusicViewModel by viewModels {
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                val repository = MusicRepository()
                return MusicViewModel(repository, applicationContext) as T
            }
        }
    }

    private val onboardingViewModel: OnboardingViewModel by viewModels {
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return OnboardingViewModel(applicationContext) as T
            }
        }
    }

    // Permission launcher for POST_NOTIFICATIONS (Android 13+)
    private val notifPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* result handled silently */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        // Initialize ThemeManager before configuring edge-to-edge so status/nav bar icons match immediately
        com.snitrix.snitify.ui.theme.ThemeManager.init(this)
        val systemIsDark = (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
            android.content.res.Configuration.UI_MODE_NIGHT_YES
        com.snitrix.snitify.ui.theme.ThemeManager.updateSystemDarkMode(systemIsDark)
        val isLight = com.snitrix.snitify.ui.theme.ThemeManager.themeColors.value.isLight
        val barStyle = if (isLight) {
            androidx.activity.SystemBarStyle.light(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            )
        } else {
            androidx.activity.SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        }

        val splashScreen = installSplashScreen()
        splashScreen.setKeepOnScreenCondition {
            onboardingViewModel.isOnboardingFinished.value == null
        }
        splashScreen.setOnExitAnimationListener { provider ->
            runCatching {
                val iconStart = provider.iconAnimationStartMillis
                val remainingMs = if (iconStart > 0L) {
                    (iconStart + 920L - System.currentTimeMillis()).coerceIn(0L, 920L)
                } else {
                    0L
                }
                provider.view.animate()
                    .alpha(0f)
                    .scaleX(1.02f)
                    .scaleY(1.02f)
                    .setStartDelay(remainingMs)
                    .setDuration(60L)
                    .withEndAction {
                        runCatching { provider.remove() }
                        if (!isFinishing && !isDestroyed) {
                            runCatching { applySystemBarAppearance() }
                        }
                        PlaybackManager.init(applicationContext)
                    }
                    .start()
            }.onFailure {
                runCatching { provider.remove() }
                PlaybackManager.init(applicationContext)
            }
        }

        super.onCreate(savedInstanceState)
        enableEdgeToEdge(statusBarStyle = barStyle, navigationBarStyle = barStyle)
        applySystemBarAppearance()

        com.snitrix.snitify.utils.ProfileManager.init(this)

        // Request notification permission on Android 13+
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        // Initialize CipherDeobfuscator and optional Supabase CloudSync off main thread so splash Frame 1 never stalls
        CoroutineScope(Dispatchers.IO).launch {
            CipherDeobfuscator.initialize(applicationContext)
        }
        CoroutineScope(Dispatchers.IO).launch {
            com.snitrix.snitify.data.sync.CloudSyncProvider.init(applicationContext)
        }

        // Bootstrap InnerTube YouTube client locale + visitorData off main thread
        CoroutineScope(Dispatchers.IO).launch {
            YouTube.locale = YouTubeLocale(gl = "US", hl = "en")
            try {
                val visitorData = YouTube.visitorData().getOrNull()
                YouTube.visitorData = visitorData
                Timber.d("[Native] Initialized visitorData: ${visitorData?.take(20)}...")
            } catch (e: Exception) {
                Timber.e(e, "[Native] Failed to get visitor data")
            }
        }

        handleDownloadsIntent(intent)

        setContent {
            MetrolistSnitrixAndroidTheme {
                val isOnboardingFinished by onboardingViewModel.isOnboardingFinished.collectAsState()
                when (isOnboardingFinished) {
                    null -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(com.snitrix.snitify.ui.theme.LocalAppThemeColors.current.background)
                        )
                    }
                    false -> {
                        com.snitrix.snitify.ui.screens.onboarding.OnboardingScreen(
                            viewModel = onboardingViewModel,
                            onOnboardingFinished = {
                                onboardingViewModel.finishOnboarding()
                            }
                        )
                    }
                    true -> {
                        MainScreen(viewModel = viewModel)
                    }
                }
            }
        }
    }

    private fun applySystemBarAppearance() {
        val light = com.snitrix.snitify.ui.theme.ThemeManager.themeColors.value.isLight
        androidx.core.view.WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = light
            isAppearanceLightNavigationBars = light
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            applySystemBarAppearance()
        }
    }

    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        val systemIsDark = (newConfig.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
            android.content.res.Configuration.UI_MODE_NIGHT_YES
        com.snitrix.snitify.ui.theme.ThemeManager.updateSystemDarkMode(systemIsDark)
        applySystemBarAppearance()
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleDownloadsIntent(intent)
    }

    override fun onStart() {
        super.onStart()
        com.snitrix.snitify.data.sync.CloudSyncProvider.client.onAppForeground()
    }

    override fun onResume() {
        super.onResume()
        applySystemBarAppearance()
        PlaybackManager.syncState()
    }

    private fun handleDownloadsIntent(intent: android.content.Intent?) {
        if (intent?.getBooleanExtra("navigate_to_downloads", false) == true) {
            viewModel.selectTab("library")
            viewModel.selectLibraryCategory("downloads")
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (!isChangingConfigurations && !PlaybackManager.shouldKeepServiceAlive()) {
            PlaybackManager.release()
        }
    }
}