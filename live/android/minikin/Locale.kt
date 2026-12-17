// Translated from frameworks/minikin/libs/minikin/Locale.h (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2015 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package minikin

const val FONT_LOCALE_LIMIT: Int = 11

const val NO_LANGUAGE: Int = 0x7fff

const val NO_REGION: Int = 0x7fff

const val NO_SCRIPT: Int = 0xfffff

enum class SubtagBits(val value: Int) {
    EMPTY(0),
    LANGUAGE(1),
    SCRIPT(2),
    REGION(4),
    VARIANT(8),
    EMOJI(16),
    ALL(31),
}

enum class EmojiStyle(val value: Int) {
    EMPTY(0),
    DEFAULT(1),
    EMOJI(2),
    TEXT(3),
}

class Locale {
    enum class Variant(val value: Int) {
        NO_VARIANT(0),
        GERMAN_1901_ORTHOGRAPHY(1),
        GERMAN_1996_ORTHOGRAPHY(2),
    }

    constructor() { TODO("T1") }

    constructor(buf: StringPiece) { TODO("T1") }

    constructor(identifier: Long) { TODO("T1") }

    override fun equals(other: Any?): Boolean = TODO("T1")

    fun notEquals(other: Locale): Boolean = TODO("T1")

    fun hasLanguage(): Boolean = TODO("T1")

    fun hasScript(): Boolean = TODO("T1")

    fun hasRegion(): Boolean = TODO("T1")

    fun hasVariant(): Boolean = TODO("T1")

    fun hasEmojiStyle(): Boolean = TODO("T1")

    fun isSupported(): Boolean = TODO("T1")

    fun isUnsupported(): Boolean = TODO("T1")

    fun getEmojiStyle(): EmojiStyle = TODO("T1")

    fun isEqualScript(other: Locale): Boolean = TODO("T1")

    fun isEqualRegion(other: Locale): Boolean = TODO("T1")

    fun supportsScript(script: Int): Boolean = TODO("T1")

    fun supportsScript(c1: Byte, c2: Byte, c3: Byte, c4: Byte): Boolean = TODO("T1")

    fun getHbScript(): Int = TODO("T1")

    fun getString(): String = TODO("T1")

    fun getStringWithLineBreakOption(lbStyle: LineBreakStyle, lbWordStyle: LineBreakWordStyle): String = TODO("T1")

    fun calcScoreFor(supported: LocaleList): Int = TODO("T1")

    fun getIdentifier(): Long = TODO("T1")

    fun getPartialLocale(bits: SubtagBits): Locale = TODO("T1")

    private var mScript: Int
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mLanguage: Int
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mRegion: Int
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mSubScriptBits: Int
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mVariant: Variant
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mEmojiStyle: EmojiStyle
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private fun resolveUnicodeExtension(buf: ByteArray, length: Int) { TODO("T1") }

    private fun buildLocaleString(buf: ByteArray): Int = TODO("T1")

    companion object {
        private const val kBopomofoFlag: Int = 1

        private const val kHanFlag: Int = 1 shl 1

        private const val kHangulFlag: Int = 1 shl 2

        private const val kHiraganaFlag: Int = 1 shl 3

        private const val kKatakanaFlag: Int = 1 shl 4

        private const val kSimplifiedChineseFlag: Int = 1 shl 5

        private const val kTraditionalChineseFlag: Int = 1 shl 6

        private fun extractBits(value: Long, shift: Int, nBits: Int): Long = TODO("T1")

        private fun scriptToSubScriptBits(rawScript: Int): Int = TODO("T1")

        private fun resolveEmojiStyle(buf: ByteArray, length: Int): EmojiStyle = TODO("T1")

        private fun scriptToEmojiStyle(script: Int): EmojiStyle = TODO("T1")

        private fun supportsScript(providedBits: Int, requestedBits: Int): Boolean = TODO("T1")
    }
}

class LocaleList {
    constructor(locales: MutableList<Locale>) { TODO("T1") }

    constructor() { TODO("T1") }

    constructor(arg0: LocaleList) { TODO("T1") }

    fun size(): Int = TODO("T1")

    fun empty(): Boolean = TODO("T1")

    fun `get`(n: Int): Locale = TODO("T1")

    fun getHbLanguage(n: Int): String = TODO("T1")

    fun getEmojiStyle(): EmojiStyle = TODO("T1")

    fun atLeastOneScriptMatch(list: LocaleList): Boolean = TODO("T1")

    fun hasJapanese(): Boolean = TODO("T1")

    fun hasKorean(): Boolean = TODO("T1")

    private var mLocales: MutableList<Locale>
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mHbLangs: MutableList<String>
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mUnionOfSubScriptBits: Int
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mIsAllTheSameLocale: Boolean
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mEmojiStyle: EmojiStyle
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private fun getUnionOfSubScriptBits(): Int = TODO("T1")

    private fun isAllTheSameLocale(): Boolean = TODO("T1")

    private fun hasScript(c1: Byte, c2: Byte, c3: Byte, c4: Byte): Boolean = TODO("T1")
}
