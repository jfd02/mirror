// Translated from frameworks/base/core/java/android/text/style/ReplacementSpan.java
// (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2006 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.text.style

import android.graphics.Canvas
import android.graphics.Paint
import android.text.TextPaint

abstract class ReplacementSpan : MetricAffectingSpan() {
    private var mContentDescription: CharSequence? = null

    abstract fun getSize(
        paint: Paint,
        text: CharSequence?,
        start: Int,
        end: Int,
        fm: Paint.FontMetricsInt?,
    ): Int

    abstract fun draw(
        canvas: Canvas,
        text: CharSequence?,
        start: Int,
        end: Int,
        x: Float,
        top: Int,
        y: Int,
        bottom: Int,
        paint: Paint,
    )

    open var contentDescription: CharSequence?
        get() = mContentDescription
        set(value) {
            mContentDescription = value
        }

    override fun updateMeasureState(p: TextPaint) {}

    override fun updateDrawState(ds: TextPaint) {}
}
