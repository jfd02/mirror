// Translated from frameworks/base/core/java/android/text/SpanColors.java (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2024 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.text

import android.graphics.Color
import android.text.style.CharacterStyle

open class SpanColors {
    private val mCharacterStyleSpanSet = SpanSet(CharacterStyle::class)
    private var mWorkPaint: TextPaint? = null

    companion object {
        const val NO_COLOR_FOUND: Int = Color.TRANSPARENT
    }

    open fun `init`(workPaint: TextPaint, spanned: Spanned, start: Int, end: Int) {
        mWorkPaint = workPaint
        mCharacterStyleSpanSet.`init`(spanned, start, end)
    }

    open fun recycle() {
        mWorkPaint = null
        mCharacterStyleSpanSet.recycle()
    }

    open fun getColorAt(index: Int): Int {
        var finalColor = NO_COLOR_FOUND
        // Reset the paint so if we get a CharacterStyle that doesn't actually specify color,
        // (like UnderlineSpan), we still return no color found.
        val workPaint = checkNotNull(mWorkPaint)
        workPaint.color = finalColor
        for (k in 0 until mCharacterStyleSpanSet.numberOfSpans) {
            if (
                (index >= mCharacterStyleSpanSet.spanStarts[k]) &&
                    (index < mCharacterStyleSpanSet.spanEnds[k])
            ) {
                val span = mCharacterStyleSpanSet.spans[k]
                span.updateDrawState(workPaint)

                finalColor = calculateFinalColor(workPaint)
            }
        }
        return finalColor
    }

    private fun calculateFinalColor(workPaint: TextPaint): Int {
        // TODO: can we figure out what the getColorFilter() will do?
        //  if so, we also need to reset colorFilter before the loop in getColorAt()
        return workPaint.color
    }
}
