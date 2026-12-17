// Translated from frameworks/base/core/java/android/text/style/LeadingMarginSpan.java
// (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2006 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.text.style

import android.graphics.Canvas
import android.graphics.Paint
import android.text.Layout

interface LeadingMarginSpan : ParagraphStyle {
    fun getLeadingMargin(first: Boolean): Int

    fun drawLeadingMargin(
        c: Canvas?,
        p: Paint?,
        x: Int,
        dir: Int,
        top: Int,
        baseline: Int,
        bottom: Int,
        text: CharSequence?,
        start: Int,
        end: Int,
        first: Boolean,
        layout: Layout?,
    )

    interface LeadingMarginSpan2 : LeadingMarginSpan, WrapTogetherSpan {
        val leadingMarginLineCount: Int
    }

    open class Standard : LeadingMarginSpan {
        private val mFirst: Int

        private val mRest: Int

        constructor(first: Int, rest: Int) {
            mFirst = first
            mRest = rest
        }

        constructor(every: Int) : this(every, every)

        override fun getLeadingMargin(first: Boolean): Int = if (first) mFirst else mRest

        override fun drawLeadingMargin(
            c: Canvas?,
            p: Paint?,
            x: Int,
            dir: Int,
            top: Int,
            baseline: Int,
            bottom: Int,
            text: CharSequence?,
            start: Int,
            end: Int,
            first: Boolean,
            layout: Layout?,
        ) {}
    }
}
