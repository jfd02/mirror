// Translated from frameworks/minikin/include/minikin/Hyphenator.h (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2015 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package minikin

fun addHyphenator(localeStr: String, hyphenator: Hyphenator) { TODO("T1") }

fun addHyphenatorAlias(fromLocaleStr: String, toLocaleStr: String) { TODO("T1") }

enum class HyphenationType(val value: Int) {
    DONT_BREAK(0),
    BREAK_AND_INSERT_HYPHEN(1),
    BREAK_AND_INSERT_ARMENIAN_HYPHEN(2),
    BREAK_AND_INSERT_MAQAF(3),
    BREAK_AND_INSERT_UCAS_HYPHEN(4),
    BREAK_AND_DONT_INSERT_HYPHEN(5),
    BREAK_AND_REPLACE_WITH_HYPHEN(6),
    BREAK_AND_INSERT_HYPHEN_AT_NEXT_LINE(7),
    BREAK_AND_INSERT_HYPHEN_AND_ZWJ(8),
}

enum class EndHyphenEdit(val value: Int) {
    NO_EDIT(0),
    REPLACE_WITH_HYPHEN(1),
    INSERT_HYPHEN(2),
    INSERT_ARMENIAN_HYPHEN(3),
    INSERT_MAQAF(4),
    INSERT_UCAS_HYPHEN(5),
    INSERT_ZWJ_AND_HYPHEN(6),
}

enum class StartHyphenEdit(val value: Int) {
    NO_EDIT(0),
    INSERT_HYPHEN(1),
    INSERT_ZWJ(2),
}

typealias HyphenEdit = Int

const val START_BITS_SHIFT: Int = 3

const val MASK_END_OF_LINE: Int = 0b00111

const val MASK_START_OF_LINE: Int = 0b11000

fun packHyphenEdit(start: StartHyphenEdit, end: EndHyphenEdit): HyphenEdit = TODO("T1")

fun endHyphenEdit(hyphenEdit: HyphenEdit): EndHyphenEdit = TODO("T1")

fun startHyphenEdit(hyphenEdit: HyphenEdit): StartHyphenEdit = TODO("T1")

fun isReplacement(hyph: EndHyphenEdit): Boolean = TODO("T1")

fun isInsertion(hyph: StartHyphenEdit): Boolean = TODO("T1")

fun isInsertion(hyph: EndHyphenEdit): Boolean = TODO("T1")

fun <T, size> ARRAY_SIZE(arg0: Array<T>): Int = TODO("T1")

val HYPHEN_STR_ZWJ: IntArray
    get() = TODO("T1")

val HYPHEN_STR_HYPHEN: IntArray
    get() = TODO("T1")

val HYPHEN_STR_ARMENIAN_HYPHEN: IntArray
    get() = TODO("T1")

val HYPHEN_STR_MAQAF: IntArray
    get() = TODO("T1")

val HYPHEN_STR_UCAS_HYPHEN: IntArray
    get() = TODO("T1")

val HYPHEN_STR_ZWJ_AND_HYPHEN: IntArray
    get() = TODO("T1")

val EMPTY_HYPHEN_STR: Pair<CharArray, Int>
    get() = TODO("T1")

fun getHyphenString(hyph: StartHyphenEdit): Pair<CharArray, Int> = TODO("T1")

fun getHyphenString(hyph: EndHyphenEdit): Pair<CharArray, Int> = TODO("T1")

fun editForThisLine(type: HyphenationType): EndHyphenEdit = TODO("T1")

fun editForNextLine(type: HyphenationType): StartHyphenEdit = TODO("T1")

abstract class Hyphenator {
    abstract fun hyphenate(word: U16StringPiece, out: Array<HyphenationType>)

    open fun hyphenate(word: U16StringPiece, out: MutableList<HyphenationType>) { TODO("T1") }

    abstract fun ensure_initialized(): Boolean

    protected enum class HyphenationLocale(val value: Int) {
        OTHER(0),
        CATALAN(1),
        POLISH(2),
        SLOVENIAN(3),
        PORTUGUESE(4),
    }

    companion object {
        fun isLineBreakingHyphen(cp: Int): Boolean = TODO("T1")

        fun loadBinary(
            patternData: ByteArray,
            dataSize: Int,
            minPrefix: Int,
            minSuffix: Int,
            locale: String,
        ): Hyphenator = TODO("T1")

        fun loadBinaryFromPath(
            path: String,
            minPrefix: Int,
            minSuffix: Int,
            locale: String,
        ): Hyphenator = TODO("T1")

        fun loadBinaryForRust(
            patternData: ByteArray,
            dataSize: Int,
            minPrefix: Int,
            minSuffix: Int,
            locale: String,
        ): Hyphenator = TODO("T1")
    }
}

class HyphenatorCXX : Hyphenator {
    override fun hyphenate(word: U16StringPiece, out: Array<HyphenationType>) { TODO("T1") }

    override fun hyphenate(word: U16StringPiece, out: MutableList<HyphenationType>) { TODO("T1") }

    override fun ensure_initialized(): Boolean = TODO("T1")

    private constructor(
        patternData: ByteArray,
        minPrefix: Int,
        minSuffix: Int,
        hyphenLocale: HyphenationLocale,
    ) : super() { TODO("T1") }

    private fun hyphenateWithNoPatterns(word: U16StringPiece, out: Array<HyphenationType>) { TODO("T1") }

    private fun alphabetLookup(alpha_codes: CharArray, word: U16StringPiece): HyphenationType = TODO("T1")

    private fun hyphenateFromCodes(
        codes: CharArray,
        len: Int,
        hyphenValue: HyphenationType,
        word: U16StringPiece,
        out: Array<HyphenationType>,
    ) { TODO("T1") }

    private val mPatternData: ByteArray
        get() = TODO("T1")

    private val mMinPrefix: Int
        get() = TODO("T1")

    private val mMinSuffix: Int
        get() = TODO("T1")

    private val mHyphenationLocale: HyphenationLocale
        get() = TODO("T1")

    private fun getHeader(): Header = TODO("T1")

    companion object {
        fun loadBinary(
            patternData: ByteArray,
            dataSize: Int,
            minPrefix: Int,
            minSuffix: Int,
            locale: String,
        ): Hyphenator = TODO("T1")

        private const val MAX_HYPHENATED_SIZE: Int = 64
    }
}
