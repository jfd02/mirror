package androidx.activity

import android.content.res.Resources
import android.graphics.Color
import android.view.WindowManager
import androidx.core.view.WindowCompat

class SystemBarStyle private constructor(
    internal val auto: Boolean,
    internal val detectDarkMode: (Resources) -> Boolean,
) {
    companion object {
        fun auto(
            lightScrim: Int,
            darkScrim: Int,
            detectDarkMode: (Resources) -> Boolean = { it.configuration.isNightModeActive },
        ) = SystemBarStyle(true, detectDarkMode)

        fun dark(scrim: Int) = SystemBarStyle(false) { true }

        fun light(scrim: Int, darkScrim: Int) = SystemBarStyle(false) { false }
    }
}

fun ComponentActivity.enableEdgeToEdge(
    statusBarStyle: SystemBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
    navigationBarStyle: SystemBarStyle = SystemBarStyle.auto(0xe6ffffff.toInt(), 0x801b1b1b.toInt()),
) {
    val view = window.decorView
    WindowCompat.setDecorFitsSystemWindows(window, false)
    window.statusBarColor = Color.TRANSPARENT
    window.navigationBarColor = Color.TRANSPARENT
    window.isStatusBarContrastEnforced = false
    window.isNavigationBarContrastEnforced = navigationBarStyle.auto
    window.attributes.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
    WindowCompat.getInsetsController(window, view).apply {
        isAppearanceLightStatusBars = !statusBarStyle.detectDarkMode(view.resources)
        isAppearanceLightNavigationBars = !navigationBarStyle.detectDarkMode(view.resources)
    }
}
