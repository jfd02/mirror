package android.icu.lang

import java.lang.Character

object UProperty {
    const val EMOJI_PRESENTATION = 58
}

object UCharacter {
    fun codePointAt(text: CharArray, index: Int, limit: Int): Int = Character.codePointAt(text, index, limit)

    fun getIntPropertyValue(codePoint: Int, property: Int): Int =
        if (property == UProperty.EMOJI_PRESENTATION && isEmojiPresentation(codePoint)) 1 else 0
}

private fun isEmojiPresentation(codePoint: Int): Boolean =
    js("/^\\p{Emoji_Presentation}$/u.test(String.fromCodePoint(codePoint))")
