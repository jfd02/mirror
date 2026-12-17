// Translated from frameworks/minikin/libs/minikin/GreedyLineBreaker.h (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2017 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package minikin

internal class GreedyLineBreaker {
    constructor(
        textBuf: U16StringPiece,
        measured: MeasuredText,
        lineWidthLimits: LineWidth,
        tabStops: TabStops,
        enableHyphenation: Boolean,
        useBoundsForWidth: Boolean,
    ) { TODO("T1") }

    fun process(forceWordStyleAutoToPhrase: Boolean) { TODO("T1") }

    fun getResult(): LineBreakResult = TODO("T1")

    var retryWithPhraseWordBreak: Boolean
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private class BreakPoint {
        constructor(
            offset: Int,
            lineWidth: Float,
            startHyphen: StartHyphenEdit,
            endHyphen: EndHyphenEdit,
        ) { TODO("T1") }

        var offset: Int
            get() = TODO("T1")
            set(value) { TODO("T1") }

        var lineWidth: Float
            get() = TODO("T1")
            set(value) { TODO("T1") }

        var hyphenEdit: HyphenEdit
            get() = TODO("T1")
            set(value) { TODO("T1") }
    }

    private fun getPrevLineBreakOffset(): Int = TODO("T1")

    private fun breakLineAt(
        offset: Int,
        lineWidth: Float,
        remainingNextLineWidth: Float,
        remainingNextSumOfCharWidths: Float,
        thisLineEndHyphen: EndHyphenEdit,
        nextLineStartHyphen: StartHyphenEdit,
    ) { TODO("T1") }

    private fun updateLineWidth(c: Int, width: Float) { TODO("T1") }

    private fun processLineBreak(offset: Int, breaker: WordBreaker, doHyphenation: Boolean) { TODO("T1") }

    private fun tryLineBreakWithWordBreak(): Boolean = TODO("T1")

    private fun tryLineBreakWithHyphenation(range: Range, breaker: WordBreaker): Boolean = TODO("T1")

    private fun doLineBreakWithGraphemeBounds(range: Range): Boolean = TODO("T1")

    private fun overhangExceedLineLimit(range: Range): Boolean = TODO("T1")

    private fun doLineBreakWithFallback(range: Range): Boolean = TODO("T1")

    private fun isWidthExceeded(): Boolean = TODO("T1")

    private var mLineNum: Int
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mLineWidth: Double
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mSumOfCharWidths: Double
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mLineWidthLimit: Double
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mStartHyphenEdit: StartHyphenEdit
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mPrevWordBoundsOffset: Int
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mLineWidthAtPrevWordBoundary: Double
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mSumOfCharWidthsAtPrevWordBoundary: Double
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mIsPrevWordBreakIsInEmailOrUrl: Boolean
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mLineStartLetterSpacing: Float
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mCurrentLetterSpacing: Float
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private val mHyphenator: Hyphenator
        get() = TODO("T1")

    private val mTextBuf: U16StringPiece
        get() = TODO("T1")

    private val mMeasuredText: MeasuredText
        get() = TODO("T1")

    private val mLineWidthLimits: LineWidth
        get() = TODO("T1")

    private val mTabStops: TabStops
        get() = TODO("T1")

    private var mEnableHyphenation: Boolean
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mUseBoundsForWidth: Boolean
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mBreakPoints: MutableList<BreakPoint>
        get() = TODO("T1")
        set(value) { TODO("T1") }
}

fun breakLineGreedy(
    textBuf: U16StringPiece,
    measured: MeasuredText,
    lineWidthLimits: LineWidth,
    tabStops: TabStops,
    enableHyphenation: Boolean,
    useBoundsForWidth: Boolean,
): LineBreakResult = TODO("T1")
