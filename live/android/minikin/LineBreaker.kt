// Translated from frameworks/minikin/include/minikin/LineBreaker.h (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2015 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package minikin

enum class BreakStrategy(val value: Int) {
    Greedy(0),
    HighQuality(1),
    Balanced(2),
}

enum class HyphenationFrequency(val value: Int) {
    None(0),
    Normal(1),
    Full(2),
}

class TabStops {
    constructor(stops: FloatArray, nStops: Int, tabWidth: Float) { TODO("T1") }

    fun nextTab(widthSoFar: Float): Float = TODO("T1")

    private val mStops: FloatArray
        get() = TODO("T1")

    private var mStopsSize: Int
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mTabWidth: Float
        get() = TODO("T1")
        set(value) { TODO("T1") }
}

abstract class LineWidth {
    abstract fun getAt(lineNo: Int): Float

    abstract fun getMin(): Float
}

class LineBreakResult {
    constructor() { TODO("T1") }

    var breakPoints: MutableList<Int>
        get() = TODO("T1")
        set(value) { TODO("T1") }

    var widths: MutableList<Float>
        get() = TODO("T1")
        set(value) { TODO("T1") }

    var ascents: MutableList<Float>
        get() = TODO("T1")
        set(value) { TODO("T1") }

    var descents: MutableList<Float>
        get() = TODO("T1")
        set(value) { TODO("T1") }

    var flags: MutableList<Int>
        get() = TODO("T1")
        set(value) { TODO("T1") }

    var bounds: MutableList<MinikinRect>
        get() = TODO("T1")
        set(value) { TODO("T1") }

    constructor(arg0: LineBreakResult) { TODO("T1") }

    fun assign(arg0: LineBreakResult): LineBreakResult = TODO("T1")

    fun reverse() { TODO("T1") }
}

fun breakIntoLines(
    textBuffer: U16StringPiece,
    strategy: BreakStrategy,
    frequency: HyphenationFrequency,
    justified: Boolean,
    measuredText: MeasuredText,
    lineWidth: LineWidth,
    tabStops: TabStops,
    useBoundsForWidth: Boolean,
): LineBreakResult = TODO("T1")
