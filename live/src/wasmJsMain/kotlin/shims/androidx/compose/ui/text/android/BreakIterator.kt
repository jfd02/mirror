package androidx.compose.ui.text.android

import org.jetbrains.skia.impl.use
import org.jetbrains.skia.BreakIterator as IcuBreakIterator

/** Wasm replacement for the java.text.BreakIterator operations used by the copied layout code. */
internal class BreakIterator private constructor(
    private val locale: String?,
    private val line: Boolean,
) {
    private var boundaries: List<Int> = emptyList()
    private var index = 0

    fun setText(text: CharSequence, start: Int, end: Int) {
        val iterator =
            if (line) IcuBreakIterator.makeLineInstance(locale) else IcuBreakIterator.makeWordInstance(locale)
        boundaries = iterator.use {
            it.setText(text.subSequence(start, end).toString())
            val offsets = ArrayList<Int>()
            var offset = it.first()
            while (offset != DONE) {
                offsets.add(start + offset)
                offset = it.next()
            }
            offsets
        }
        index = 0
    }

    fun next(): Int = boundaries.getOrElse(++index) { DONE }

    fun preceding(offset: Int): Int {
        val match = boundaries.binarySearch(offset)
        return boundaries.getOrElse(if (match >= 0) match - 1 else -match - 2) { DONE }
    }

    fun following(offset: Int): Int {
        val match = boundaries.binarySearch(offset)
        return boundaries.getOrElse(if (match >= 0) match + 1 else -match - 1) { DONE }
    }

    fun isBoundary(offset: Int): Boolean = boundaries.binarySearch(offset) >= 0

    companion object {
        const val DONE = -1

        fun getLineInstance(locale: String) = BreakIterator(locale.ifEmpty { null }, line = true)
        fun getWordInstance(locale: String) = BreakIterator(locale.ifEmpty { null }, line = false)
    }
}
