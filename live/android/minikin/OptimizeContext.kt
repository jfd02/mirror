// Translated from frameworks/minikin/libs/minikin/OptimalLineBreaker.cpp (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2015 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package minikin

internal class OptimizeContext {
    var candidates: MutableList<Candidate>
        get() = TODO("T1")
        set(value) { TODO("T1") }

    var linePenalty: Float
        get() = TODO("T1")
        set(value) { TODO("T1") }

    var spaceWidth: Float
        get() = TODO("T1")
        set(value) { TODO("T1") }

    var retryWithPhraseWordBreak: Boolean
        get() = TODO("T1")
        set(value) { TODO("T1") }

    var maxCharWidth: Float
        get() = TODO("T1")
        set(value) { TODO("T1") }

    fun pushDesperate(
        offset: Int,
        sumOfCharWidths: ParaWidth,
        score: Float,
        spaceCount: Int,
        isRtl: Boolean,
        letterSpacing: Float,
    ) { TODO("T1") }

    fun pushHyphenation(
        offset: Int,
        preBreak: ParaWidth,
        postBreak: ParaWidth,
        penalty: Float,
        spaceCount: Int,
        type: HyphenationType,
        isRtl: Boolean,
        letterSpacing: Float,
    ) { TODO("T1") }

    fun pushWordBreak(
        offset: Int,
        preBreak: ParaWidth,
        postBreak: ParaWidth,
        penalty: Float,
        preSpaceCount: Int,
        postSpaceCount: Int,
        isRtl: Boolean,
        letterSpacing: Float,
    ) { TODO("T1") }

    constructor(firstLetterSpacing: Float) { TODO("T1") }

    private fun pushBreakCandidate(
        offset: Int,
        preBreak: ParaWidth,
        postBreak: ParaWidth,
        penalty: Float,
        preSpaceCount: Int,
        postSpaceCount: Int,
        type: HyphenationType,
        isRtl: Boolean,
        letterSpacing: Float,
    ) { TODO("T1") }
}
