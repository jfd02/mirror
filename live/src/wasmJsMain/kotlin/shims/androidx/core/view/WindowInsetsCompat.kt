package androidx.core.view

import android.view.View
import android.view.WindowInsets
import androidx.core.graphics.Insets

class WindowInsetsCompat private constructor(private val platform: WindowInsets) {
    fun getInsets(mask: Int): Insets = platform.getInsets(mask)
    fun isVisible(mask: Int): Boolean = platform.isVisible(mask)
    fun toWindowInsets(): WindowInsets = platform

    object Type {
        fun statusBars() = WindowInsets.Type.statusBars()
        fun navigationBars() = WindowInsets.Type.navigationBars()
        fun systemBars() = WindowInsets.Type.systemBars()
        fun ime() = WindowInsets.Type.ime()
    }

    companion object {
        val CONSUMED = WindowInsetsCompat(WindowInsets(0))
        fun toWindowInsetsCompat(insets: WindowInsets, view: View? = null): WindowInsetsCompat = WindowInsetsCompat(insets)
    }
}
