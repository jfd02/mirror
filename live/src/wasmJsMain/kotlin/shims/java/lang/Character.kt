package java.lang

object Character {
    const val MIN_SUPPLEMENTARY_CODE_POINT = 0x10000
    const val MAX_CODE_POINT = 0x10FFFF

    // The scripts needed for line breaking between letters without spaces.
    enum class UnicodeScript {
        HAN, HIRAGANA, KATAKANA, THAI, OTHER;

        companion object {
            fun of(codePoint: Int): UnicodeScript {
                require(isValidCodePoint(codePoint))
                return when (scriptWithoutSpaces(codePoint)) {
                    "Han" -> HAN
                    "Hiragana" -> HIRAGANA
                    "Katakana" -> KATAKANA
                    "Thai" -> THAI
                    else -> OTHER
                }
            }
        }
    }

    fun isDigit(ch: Char): Boolean = ch.isDigit()
    fun isWhitespace(ch: Char): Boolean = ch in '\u0009'..'\u000D' || ch in '\u001C'..'\u001F' ||
        ch.category in whitespaceCategories && ch != '\u00A0' && ch != '\u2007' && ch != '\u202F'

    fun isHighSurrogate(ch: Char): Boolean = ch in '\uD800'..'\uDBFF'
    fun isLowSurrogate(ch: Char): Boolean = ch in '\uDC00'..'\uDFFF'
    fun isSurrogate(ch: Char): Boolean = ch in '\uD800'..'\uDFFF'
    fun isSurrogatePair(high: Char, low: Char): Boolean =
        isHighSurrogate(high) && isLowSurrogate(low)

    fun isValidCodePoint(codePoint: Int): Boolean = codePoint in 0..MAX_CODE_POINT
    fun isSupplementaryCodePoint(codePoint: Int): Boolean =
        codePoint in MIN_SUPPLEMENTARY_CODE_POINT..MAX_CODE_POINT
    fun charCount(codePoint: Int): Int = if (codePoint >= MIN_SUPPLEMENTARY_CODE_POINT) 2 else 1
    fun toCodePoint(high: Char, low: Char): Int =
        MIN_SUPPLEMENTARY_CODE_POINT + ((high.code - 0xD800) shl 10) + low.code - 0xDC00

    fun codePointAt(text: CharSequence, index: Int): Int = at(index, text.length) { text[it] }
    fun codePointAt(text: CharArray, index: Int): Int = codePointAt(text, index, text.size)
    fun codePointAt(text: CharArray, index: Int, limit: Int): Int {
        if (limit > text.size) throw IndexOutOfBoundsException()
        return at(index, limit) { text[it] }
    }

    fun codePointBefore(text: CharSequence, index: Int): Int = before(index, 0) { text[it] }
    fun codePointBefore(text: CharArray, index: Int): Int = codePointBefore(text, index, 0)
    fun codePointBefore(text: CharArray, index: Int, start: Int): Int {
        if (start < 0 || index > text.size) throw IndexOutOfBoundsException()
        return before(index, start) { text[it] }
    }

    fun toChars(codePoint: Int): CharArray {
        require(isValidCodePoint(codePoint))
        if (codePoint < MIN_SUPPLEMENTARY_CODE_POINT) return charArrayOf(codePoint.toChar())
        val offset = codePoint - MIN_SUPPLEMENTARY_CODE_POINT
        return charArrayOf((0xD800 + (offset shr 10)).toChar(), (0xDC00 + (offset and 0x3FF)).toChar())
    }

    fun toChars(codePoint: Int, destination: CharArray, index: Int): Int {
        val chars = toChars(codePoint)
        chars.copyInto(destination, index)
        return chars.size
    }

    private val whitespaceCategories = setOf(CharCategory.SPACE_SEPARATOR, CharCategory.LINE_SEPARATOR, CharCategory.PARAGRAPH_SEPARATOR)

    private inline fun at(index: Int, limit: Int, charAt: (Int) -> Char): Int {
        if (index !in 0 until limit) throw IndexOutOfBoundsException()
        val high = charAt(index)
        if (isHighSurrogate(high) && index + 1 < limit) {
            val low = charAt(index + 1)
            if (isLowSurrogate(low)) return toCodePoint(high, low)
        }
        return high.code
    }

    private inline fun before(index: Int, start: Int, charAt: (Int) -> Char): Int {
        if (index <= start) throw IndexOutOfBoundsException()
        val low = charAt(index - 1)
        if (isLowSurrogate(low) && index - 2 >= start) {
            val high = charAt(index - 2)
            if (isHighSurrogate(high)) return toCodePoint(high, low)
        }
        return low.code
    }
}

private fun scriptWithoutSpaces(codePoint: Int): String = js(
    """(() => {
        const letter = String.fromCodePoint(codePoint);
        if (/\p{Script=Han}/u.test(letter)) return "Han";
        if (/\p{Script=Hiragana}/u.test(letter)) return "Hiragana";
        if (/\p{Script=Katakana}/u.test(letter)) return "Katakana";
        if (/\p{Script=Thai}/u.test(letter)) return "Thai";
        return "";
    })()""",
)
