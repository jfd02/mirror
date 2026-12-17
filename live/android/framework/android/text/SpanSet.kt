// Translated from frameworks/base/core/java/android/text/SpanSet.java (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2012 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.text

import com.android.internal.util.ArrayUtils
import kotlin.reflect.KClass

open class SpanSet<E : Any>(private val classType: KClass<out E>) {
    var numberOfSpans = 0
    private var mSpans = ArrayUtils.newUnpaddedArray(classType, 0)

    @Suppress("UNCHECKED_CAST")
    var spans: Array<E>
        get() = mSpans as Array<E>
        set(value) {
            mSpans = value as Array<out E?>
        }

    var spanStarts = IntArray(0)
    var spanEnds = IntArray(0)
    var spanFlags = IntArray(0)

    @Suppress("UNCHECKED_CAST")
    open fun `init`(spanned: Spanned, start: Int, limit: Int) {
        val allSpans = spanned.getSpans(start, limit, classType)
        val length = allSpans.size
        if (length > mSpans.size) {
            // The arrays may end up being too large because of the discarded empty spans.
            mSpans = ArrayUtils.newUnpaddedArray(classType, length)
            spanStarts = IntArray(length)
            spanEnds = IntArray(length)
            spanFlags = IntArray(length)
        }

        val buffer = mSpans as Array<E?>
        val prevNumberOfSpans = numberOfSpans
        numberOfSpans = 0
        for (span in allSpans) {
            val spanStart = spanned.getSpanStart(span)
            val spanEnd = spanned.getSpanEnd(span)
            if (spanStart == spanEnd) continue

            buffer[numberOfSpans] = span
            spanStarts[numberOfSpans] = spanStart
            spanEnds[numberOfSpans] = spanEnd
            spanFlags[numberOfSpans] = spanned.getSpanFlags(span)
            numberOfSpans++
        }

        if (numberOfSpans < prevNumberOfSpans) {
            buffer.fill(null, numberOfSpans, prevNumberOfSpans)
        }
    }

    open fun hasSpansIntersecting(start: Int, end: Int): Boolean {
        for (i in 0 until numberOfSpans) {
            // Both intervals are nonempty.
            if (spanStarts[i] >= end || spanEnds[i] <= start) continue
            return true
        }
        return false
    }

    open fun getNextTransition(start: Int, limit: Int): Int {
        var limit = limit
        for (i in 0 until numberOfSpans) {
            val spanStart = spanStarts[i]
            val spanEnd = spanEnds[i]
            if (spanStart > start && spanStart < limit) limit = spanStart
            if (spanEnd > start && spanEnd < limit) limit = spanEnd
        }
        return limit
    }

    @Suppress("UNCHECKED_CAST")
    open fun recycle() {
        (mSpans as Array<E?>).fill(null, 0, numberOfSpans)
    }
}
