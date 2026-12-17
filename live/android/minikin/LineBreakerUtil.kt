// Translated from frameworks/minikin/libs/minikin/LineBreakerUtil.h (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2017 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package minikin

const val LBW_AUTO_HEURISTICS_LINE_COUNT: Int = 5

typealias ParaWidth = Float

fun hyphenate(string: U16StringPiece, hypenator: Hyphenator): MutableList<HyphenationType> = TODO("T1")

fun isLineEndSpace(c: Int): Boolean = TODO("T1")

fun trimTrailingLineEndSpaces(textBuf: U16StringPiece, range: Range): Range = TODO("T1")

fun getEffectiveLocale(localeListId: Int): Locale = TODO("T1")

fun populateHyphenationPoints(
    textBuf: U16StringPiece,
    run: Run,
    hyphenator: Hyphenator,
    contextRange: Range,
    hyphenationTargetRange: Range,
    charWidths: MutableList<Float>,
    ignoreKerning: Boolean,
    out: MutableList<HyphenBreak>,
    ctx: LayoutContext,
    pieces: LayoutPieces,
) { TODO("T1") }

class WordBreakerTransitionTracker {
    fun update(run: Run): Boolean = TODO("T1")

    fun getCurrentLocaleList(): LocaleList = TODO("T1")

    fun getCurrentLineBreakStyle(): LineBreakStyle = TODO("T1")

    fun getCurrentLineBreakWordStyle(): LineBreakWordStyle = TODO("T1")

    private var localeListId: Int
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var lineBreakStyle: LineBreakStyle
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var lineBreakWordStyle: LineBreakWordStyle
        get() = TODO("T1")
        set(value) { TODO("T1") }
}

fun resolveWordStyleAuto(
    lbWordStyle: LineBreakWordStyle,
    localeList: LocaleList,
    forceWordStyleAutoToPhrase: Boolean,
): Pair<LineBreakWordStyle, Boolean> = TODO("T1")

class CharProcessor {
    var rawSpaceCount: Int
        get() = TODO("T1")
        set(value) { TODO("T1") }

    var effectiveSpaceCount: Int
        get() = TODO("T1")
        set(value) { TODO("T1") }

    var sumOfCharWidths: ParaWidth
        get() = TODO("T1")
        set(value) { TODO("T1") }

    var effectiveWidth: ParaWidth
        get() = TODO("T1")
        set(value) { TODO("T1") }

    var sumOfCharWidthsAtPrevWordBreak: ParaWidth
        get() = TODO("T1")
        set(value) { TODO("T1") }

    var nextWordBreak: Int
        get() = TODO("T1")
        set(value) { TODO("T1") }

    var prevWordBreak: Int
        get() = TODO("T1")
        set(value) { TODO("T1") }

    var spaceWidth: Float
        get() = TODO("T1")
        set(value) { TODO("T1") }

    val hyphenator: Hyphenator
        get() = TODO("T1")

    var retryWithPhraseWordBreak: Boolean
        get() = TODO("T1")
        set(value) { TODO("T1") }

    var maxCharWidth: Float
        get() = TODO("T1")
        set(value) { TODO("T1") }

    fun wordRange(): Range = TODO("T1")

    fun contextRange(): Range = TODO("T1")

    fun widthFromLastWordBreak(): ParaWidth = TODO("T1")

    fun wordBreakPenalty(): Int = TODO("T1")

    constructor(text: U16StringPiece) { TODO("T1") }

    fun updateLocaleIfNecessary(run: Run, forceWordStyleAutoToPhrase: Boolean) { TODO("T1") }

    fun feedChar(idx: Int, c: Int, w: Float, canBreakHere: Boolean) { TODO("T1") }

    private var wbTracker: WordBreakerTransitionTracker
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var breaker: WordBreaker
        get() = TODO("T1")
        set(value) { TODO("T1") }
}
