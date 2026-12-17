package android.view

import android.graphics.Insets

/** Insets for occlusion inside a browser preview. Browser chrome lies outside its view tree. */
class WindowInsets internal constructor(private val keyboardBottom: Int) {
    fun getInsets(mask: Int): Insets = if (mask and Type.ime() == 0) Insets.NONE else Insets.of(0, 0, 0, keyboardBottom)

    fun isVisible(mask: Int): Boolean = mask == 0 || (mask == Type.ime() && keyboardBottom > 0)

    object Type {
        fun statusBars() = 1
        fun navigationBars() = 2
        fun systemBars() = statusBars() or navigationBars() or 4
        fun ime() = 8
    }

    companion object {
        internal fun current() = WindowInsets(visualKeyboardInset())
    }
}

private fun visualKeyboardInset(): Int = js(
    """(() => {
        const viewport = window.visualViewport;
        if (!viewport || viewport.scale !== 1) return 0;
        return Math.round(Math.max(0, window.innerHeight - viewport.height - viewport.offsetTop) * devicePixelRatio);
    })()""",
)
