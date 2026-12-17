// Translated from frameworks/base/core/java/android/text/GraphemeClusterSegmentFinder.java
// (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2022 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.text

import android.graphics.text.GraphemeBreak

open class GraphemeClusterSegmentFinder(text: CharSequence, textPaint: TextPaint) :
    SegmentFinder() {
    private val mIsGraphemeBreak: BooleanArray

    init {
        val advancesArray =
            sTempAdvances ?: AutoGrowArray.FloatArray(text.length).also { sTempAdvances = it }
        if (advancesArray.size < text.length) {
            advancesArray.resize(text.length)
        }

        mIsGraphemeBreak = BooleanArray(text.length)
        val advances = advancesArray.rawArray
        val chars = TextUtils.obtain(text.length)
        TextUtils.getChars(text, 0, text.length, chars, 0)
        textPaint.getTextWidths(chars, 0, text.length, advances)
        GraphemeBreak.isGraphemeBreak(advances, chars, 0, text.length, mIsGraphemeBreak)
        TextUtils.recycle(chars)
    }

    companion object {
        private var sTempAdvances: AutoGrowArray.FloatArray? = null
    }

    private fun previousBoundary(offset: Int): Int {
        var offset = offset
        if (offset <= 0) return DONE
        do {
            --offset
        } while (offset > 0 && !mIsGraphemeBreak[offset])
        return offset
    }

    private fun nextBoundary(offset: Int): Int {
        var offset = offset
        if (offset >= mIsGraphemeBreak.size) return DONE
        do {
            ++offset
        } while (offset < mIsGraphemeBreak.size && !mIsGraphemeBreak[offset])
        return offset
    }

    override fun previousStartBoundary(offset: Int): Int {
        return previousBoundary(offset)
    }

    override fun previousEndBoundary(offset: Int): Int {
        if (offset == 0) return DONE
        var boundary = previousBoundary(offset)
        // Check that there is another cursor position before, otherwise this is not a valid
        // end boundary.
        if (boundary == DONE || previousBoundary(boundary) == DONE) {
            return DONE
        }
        return boundary
    }

    override fun nextStartBoundary(offset: Int): Int {
        if (offset == mIsGraphemeBreak.size) return DONE
        var boundary = nextBoundary(offset)
        // Check that there is another cursor position after, otherwise this is not a valid
        // start boundary.
        if (boundary == DONE || nextBoundary(boundary) == DONE) {
            return DONE
        }
        return boundary
    }

    override fun nextEndBoundary(offset: Int): Int {
        return nextBoundary(offset)
    }
}
