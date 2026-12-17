package java.text

import java.util.Locale
import org.jetbrains.skia.BreakIterator as SkiaBreakIterator

class BreakIterator private constructor(private val locale: Locale) {
    var text = StringCharacterIterator("")
        set(value) {
            value.first()
            field = value
        }

    fun setText(text: String) {
        this.text = StringCharacterIterator(text)
    }

    fun next(): Int = if (text.index == text.endIndex) DONE else following(text.index)

    fun following(offset: Int): Int {
        val range = text
        require(offset in range.beginIndex..range.endIndex) { "Offset out of bounds: $offset" }
        val iterator = SkiaBreakIterator.makeCharacterInstance(locale.toLanguageTag())
        val next = try {
            iterator.setText(range.source.substring(range.beginIndex, range.endIndex))
            iterator.following(offset - range.beginIndex)
        } finally {
            iterator.close()
        }
        range.setIndex(if (next == DONE) range.endIndex else range.beginIndex + next)
        return if (next == DONE) DONE else range.index
    }

    companion object {
        const val DONE = -1
        fun getCharacterInstance(locale: Locale = Locale.getDefault()): BreakIterator = BreakIterator(locale)
    }
}
