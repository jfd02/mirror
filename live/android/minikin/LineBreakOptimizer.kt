// Translated from frameworks/minikin/libs/minikin/OptimalLineBreaker.cpp (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2015 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package minikin

internal class LineBreakOptimizer {
    constructor() { TODO("T1") }

    fun computeBreaks(
        context: OptimizeContext,
        textBuf: U16StringPiece,
        measuredText: MeasuredText,
        lineWidth: LineWidth,
        strategy: BreakStrategy,
        justified: Boolean,
        useBoundsForWidth: Boolean,
    ): LineBreakResult = TODO("T1")

    private class OptimalBreaksData {
        var score: Float
            get() = TODO("T1")
            set(value) { TODO("T1") }

        var prev: Int
            get() = TODO("T1")
            set(value) { TODO("T1") }

        var lineNumber: Int
            get() = TODO("T1")
            set(value) { TODO("T1") }
    }

    private fun finishBreaksOptimal(
        textBuf: U16StringPiece,
        measured: MeasuredText,
        breaksData: MutableList<OptimalBreaksData>,
        candidates: MutableList<Candidate>,
        useBoundsForWidth: Boolean,
    ): LineBreakResult = TODO("T1")
}
