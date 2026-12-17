package java.text

import android.text.AndroidBidi
import android.text.Layout

/** Paragraph direction and embedding levels backed by Android's ICU analysis. */
class Bidi(text: String, flags: Int) {
    private val chars = text.toCharArray()
    private val levels = ByteArray(chars.size)
    private val direction = AndroidBidi.bidi(
        when (flags) {
            DIRECTION_RIGHT_TO_LEFT -> Layout.DIR_REQUEST_RTL
            DIRECTION_DEFAULT_RIGHT_TO_LEFT -> Layout.DIR_REQUEST_DEFAULT_RTL
            DIRECTION_DEFAULT_LEFT_TO_RIGHT -> Layout.DIR_REQUEST_DEFAULT_LTR
            else -> Layout.DIR_REQUEST_LTR
        },
        chars,
        levels,
    )

    val baseLevel: Int get() = if (baseIsLeftToRight()) 0 else 1

    fun baseIsLeftToRight(): Boolean = direction == Layout.DIR_LEFT_TO_RIGHT

    fun getLevelAt(offset: Int): Int = levels.getOrNull(offset)?.toInt() ?: baseLevel

    companion object {
        const val DIRECTION_LEFT_TO_RIGHT = 0
        const val DIRECTION_RIGHT_TO_LEFT = 1
        const val DIRECTION_DEFAULT_LEFT_TO_RIGHT = -2
        const val DIRECTION_DEFAULT_RIGHT_TO_LEFT = -1
    }
}
