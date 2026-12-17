package android.app

class UiModeManager internal constructor() {
    val contrast: Float get() = preferredContrast()
}

private fun preferredContrast(): Float = js("matchMedia('(prefers-contrast: more)').matches ? 1 : 0")
