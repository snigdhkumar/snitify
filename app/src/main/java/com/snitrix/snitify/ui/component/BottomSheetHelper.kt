package com.snitrix.snitify.ui.component

import android.view.View
import android.view.Window
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import com.snitrix.snitify.ui.theme.LocalAppThemeColors

/**
 * Ensures that a Compose ModalBottomSheet renders completely edge-to-edge
 * with a fully transparent status bar and navigation bar, preventing the
 * upper status bar / taskbar from turning solid black while matching
 * navigation bar icon contrast to the active sheet theme.
 */
@Composable
fun TransparentDialogSystemBars() {
    val view = LocalView.current
    val isLight = LocalAppThemeColors.current.isLight
    SideEffect {
        var current: Any? = view
        var window: Window? = null

        // Traverse up the view hierarchy
        while (current != null) {
            if (current is DialogWindowProvider) {
                window = current.window
                break
            }
            current = (current as? View)?.parent
        }

        // Fallback checks on root view
        if (window == null) {
            val fromRoot = (view.rootView.parent as? DialogWindowProvider)
                ?: (view.parent as? DialogWindowProvider)
            window = fromRoot?.window
        }

        window?.let { win ->
            WindowCompat.setDecorFitsSystemWindows(win, false)
            win.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS)
            win.clearFlags(WindowManager.LayoutParams.FLAG_TRANSLUCENT_STATUS)
            win.statusBarColor = android.graphics.Color.TRANSPARENT
            win.navigationBarColor = android.graphics.Color.TRANSPARENT
            val controller = WindowCompat.getInsetsController(win, win.decorView)
            // Status bar sits over the dark modal scrim; nav bar sits over the sheet surface itself.
            controller.isAppearanceLightStatusBars = false
            controller.isAppearanceLightNavigationBars = isLight
        }
    }
}
