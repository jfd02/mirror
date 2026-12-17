// Translated from frameworks/base/core/java/android/text/style/LineBackgroundSpan.java
// (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2006 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.text.style

import android.graphics.Canvas
import android.graphics.Paint

interface LineBackgroundSpan : ParagraphStyle {
    fun drawBackground(
        canvas: Canvas,
        paint: Paint,
        left: Int,
        right: Int,
        top: Int,
        baseline: Int,
        bottom: Int,
        text: CharSequence,
        start: Int,
        end: Int,
        lineNumber: Int,
    )

    open class Standard : LineBackgroundSpan {
        private val mColor: Int

        constructor(color: Int) {
            mColor = color
        }

        val color: Int
            get() = mColor

        override fun drawBackground(
            canvas: Canvas,
            paint: Paint,
            left: Int,
            right: Int,
            top: Int,
            baseline: Int,
            bottom: Int,
            text: CharSequence,
            start: Int,
            end: Int,
            lineNumber: Int,
        ) {
            val originColor = paint.color
            paint.color = mColor
            canvas.drawRect(left.toFloat(), top.toFloat(), right.toFloat(), bottom.toFloat(), paint)
            paint.color = originColor
        }
    }
}
