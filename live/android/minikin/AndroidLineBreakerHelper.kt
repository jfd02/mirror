// Translated from frameworks/minikin/include/minikin/AndroidLineBreakerHelper.h (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2017 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package minikin

class AndroidLineWidth : LineWidth {
    constructor(
        firstWidth: Float,
        firstLineCount: Int,
        restWidth: Float,
        indents: MutableList<Float>,
        indentsOffset: Int,
    ) : super() { TODO("T1") }

    override fun getAt(lineNo: Int): Float = TODO("T1")

    override fun getMin(): Float = TODO("T1")

    private fun `get`(vec: MutableList<Float>, lineNo: Int): Float = TODO("T1")

    private val mFirstWidth: Float
        get() = TODO("T1")

    private val mFirstLineCount: Int
        get() = TODO("T1")

    private val mRestWidth: Float
        get() = TODO("T1")

    private val mIndents: MutableList<Float>
        get() = TODO("T1")

    private val mOffset: Int
        get() = TODO("T1")
}

class StaticLayoutNative {
    constructor(
        strategy: BreakStrategy,
        frequency: HyphenationFrequency,
        isJustified: Boolean,
        indents: MutableList<Float>,
        useBoundsForWidth: Boolean,
    ) { TODO("T1") }

    constructor(
        strategy: BreakStrategy,
        frequency: HyphenationFrequency,
        isJustified: Boolean,
        indents: MutableList<Float>,
    ) { TODO("T1") }

    fun computeBreaks(
        textBuf: U16StringPiece,
        measuredText: MeasuredText,
        firstWidth: Float,
        firstWidthLineCount: Int,
        restWidth: Float,
        indentsOffset: Int,
        tabStops: FloatArray,
        tabStopSize: Int,
        defaultTabStopWidth: Float,
    ): LineBreakResult = TODO("T1")

    fun getStrategy(): BreakStrategy = TODO("T1")

    fun getFrequency(): HyphenationFrequency = TODO("T1")

    fun isJustified(): Boolean = TODO("T1")

    private val mStrategy: BreakStrategy
        get() = TODO("T1")

    private val mFrequency: HyphenationFrequency
        get() = TODO("T1")

    private val mIsJustified: Boolean
        get() = TODO("T1")

    private val mIndents: MutableList<Float>
        get() = TODO("T1")

    private val mLeftPaddings: MutableList<Float>
        get() = TODO("T1")

    private val mRightPaddings: MutableList<Float>
        get() = TODO("T1")

    private val mUseBoundsForWidth: Boolean
        get() = TODO("T1")
}
