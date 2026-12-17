package androidx.core.view

import android.view.View
import android.view.Window
import android.view.WindowInsetsController.Companion.APPEARANCE_LIGHT_NAVIGATION_BARS
import android.view.WindowInsetsController.Companion.APPEARANCE_LIGHT_STATUS_BARS

object WindowCompat {
    fun getInsetsController(window: Window, view: View): WindowInsetsControllerCompat =
        WindowInsetsControllerCompat(window, view)

    fun setDecorFitsSystemWindows(window: Window, decorFitsSystemWindows: Boolean) {
        window.decorFitsSystemWindows = decorFitsSystemWindows
    }
}

class WindowInsetsControllerCompat(window: Window, view: View) {
    private val controller = window.insetsController
    companion object { const val BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE = 2 }
    var systemBarsBehavior: Int
        get() = controller.systemBarsBehavior
        set(value) { controller.systemBarsBehavior = value }
    fun show(types: Int) = controller.show(types)
    fun hide(types: Int) = controller.hide(types)

    var isAppearanceLightNavigationBars: Boolean
        get() = (controller.systemBarsAppearance and APPEARANCE_LIGHT_NAVIGATION_BARS) != 0
        set(value) {
            val appearance = if (value) APPEARANCE_LIGHT_NAVIGATION_BARS else 0
            controller.setSystemBarsAppearance(appearance, APPEARANCE_LIGHT_NAVIGATION_BARS)
        }

    var isAppearanceLightStatusBars: Boolean
        get() = (controller.systemBarsAppearance and APPEARANCE_LIGHT_STATUS_BARS) != 0
        set(value) {
            val appearance = if (value) APPEARANCE_LIGHT_STATUS_BARS else 0
            controller.setSystemBarsAppearance(appearance, APPEARANCE_LIGHT_STATUS_BARS)
        }

    fun setAppearanceLightNavigationBars(light: Boolean) { isAppearanceLightNavigationBars = light }
    fun setAppearanceLightStatusBars(light: Boolean) { isAppearanceLightStatusBars = light }
}
