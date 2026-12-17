package android.view

class WindowInsetsController internal constructor() {
    internal var keyboard: androidx.compose.ui.platform.SoftwareKeyboardController? = null
    var systemBarsBehavior = 1
    fun show(types: Int) { if (types and WindowInsets.Type.ime() != 0) keyboard?.show() }
    fun hide(types: Int) { if (types and WindowInsets.Type.ime() != 0) keyboard?.hide() }

    var systemBarsAppearance: Int = 0
        private set

    fun setSystemBarsAppearance(appearance: Int, mask: Int) {
        systemBarsAppearance = (systemBarsAppearance and mask.inv()) or (appearance and mask)
    }

    companion object {
        const val APPEARANCE_LIGHT_STATUS_BARS = 8
        const val APPEARANCE_LIGHT_NAVIGATION_BARS = 16
    }
}
