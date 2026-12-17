package android.widget

import android.content.Context

// Previews have no window to toast in: the text goes to the console.
class Toast private constructor(private val text: CharSequence) {
    fun show() = println("Toast: $text")
    fun cancel() {}
    fun setText(s: CharSequence) {}

    companion object {
        const val LENGTH_SHORT = 0
        const val LENGTH_LONG = 1
        fun makeText(context: Context?, text: CharSequence, duration: Int): Toast = Toast(text)
        fun makeText(context: Context?, resId: Int, duration: Int): Toast = Toast("#$resId")
    }
}
