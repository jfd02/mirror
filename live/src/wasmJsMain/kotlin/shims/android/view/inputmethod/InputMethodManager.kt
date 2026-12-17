package android.view.inputmethod

import android.os.IBinder
import android.os.ResultReceiver
import android.view.View
import android.view.WindowInsets
import android.view.WindowToken
import kotlinx.browser.window

class InputMethodManager internal constructor() {
    val isAcceptingText: Boolean get() = hasTextInput()

    fun showSoftInput(view: View, flags: Int): Boolean {
        val keyboard = view.windowInsetsController?.keyboard ?: return false
        keyboard.show()
        return true
    }

    fun hideSoftInputFromWindow(windowToken: IBinder?, flags: Int, resultReceiver: ResultReceiver? = null): Boolean {
        val view = (windowToken as? WindowToken)?.view ?: return false
        val keyboard = view.windowInsetsController?.keyboard
        if (keyboard != null) {
            val visible = view.rootWindowInsets.isVisible(WindowInsets.Type.ime())
            keyboard.hide()
            resultReceiver?.send(if (visible) RESULT_HIDDEN else RESULT_UNCHANGED_HIDDEN, null)
            return true
        }
        if (!hasTextInput()) return false
        val visible = keyboardVisible()
        blurTextInput()
        resultReceiver?.send(if (visible) RESULT_HIDDEN else RESULT_UNCHANGED_HIDDEN, null)
        // The visual viewport can resize several frames after the text input loses focus.
        val start = window.performance.now()
        fun checkInsets() {
            view.dispatchApplyWindowInsets(view.rootWindowInsets)
            if (keyboardVisible() && window.performance.now() - start < 1000) {
                window.requestAnimationFrame { checkInsets() }
            }
        }
        window.requestAnimationFrame { checkInsets() }
        return true
    }

    companion object {
        const val RESULT_UNCHANGED_HIDDEN = 1
        const val RESULT_HIDDEN = 3
    }
}

private fun hasTextInput(): Boolean = js("""(() => {
    const e = document.activeElement;
    return !!e && (e.matches('input, textarea') || e.isContentEditable);
})()""")

private fun blurTextInput(): Unit = js("document.activeElement.blur()")

private fun keyboardVisible(): Boolean = WindowInsets.current().isVisible(WindowInsets.Type.ime())
