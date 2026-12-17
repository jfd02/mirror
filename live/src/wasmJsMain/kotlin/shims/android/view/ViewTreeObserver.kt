package android.view

import kotlinx.browser.window

class ViewTreeObserver internal constructor() {
    fun interface OnGlobalLayoutListener {
        fun onGlobalLayout()
    }

    private val listeners = linkedSetOf<OnGlobalLayoutListener>()
    private var observesViewport = false

    fun addOnGlobalLayoutListener(listener: OnGlobalLayoutListener) {
        listeners += listener
        if (!observesViewport) {
            observesViewport = true
            window.addEventListener("resize", { dispatchGlobalLayout() })
            observeVisualViewport { dispatchGlobalLayout() }
        }
    }

    fun removeOnGlobalLayoutListener(listener: OnGlobalLayoutListener) {
        listeners -= listener
    }

    internal fun dispatchGlobalLayout() = listeners.toList().forEach { it.onGlobalLayout() }
}

private fun observeVisualViewport(callback: () -> Unit): Unit = js("{ window.visualViewport?.addEventListener('resize', callback); }")
