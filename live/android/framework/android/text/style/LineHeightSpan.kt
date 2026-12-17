// Translated from frameworks/base/core/java/android/text/style/LineHeightSpan.java
// (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2006 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.text.style

import android.graphics.Paint
import android.text.TextPaint
import kotlin.math.roundToInt

interface LineHeightSpan : ParagraphStyle, WrapTogetherSpan {
    fun chooseHeight(
        text: CharSequence,
        start: Int,
        end: Int,
        spanstartv: Int,
        lineHeight: Int,
        fm: Paint.FontMetricsInt,
    )

    interface WithDensity : LineHeightSpan {
        fun chooseHeight(
            text: CharSequence,
            start: Int,
            end: Int,
            spanstartv: Int,
            lineHeight: Int,
            fm: Paint.FontMetricsInt,
            paint: TextPaint,
        )
    }

    open class Standard : LineHeightSpan {
        private val mHeight: Int

        constructor(height: Int) {
            require(height > 0) { "Height: $height must be positive" }
            mHeight = height
        }

        open val height: Int
            get() = mHeight

        override fun chooseHeight(
            text: CharSequence,
            start: Int,
            end: Int,
            spanstartv: Int,
            lineHeight: Int,
            fm: Paint.FontMetricsInt,
        ) {
            val originHeight = fm.descent - fm.ascent
            if (originHeight <= 0) return
            val ratio = mHeight * 1.0f / originHeight
            fm.descent = (fm.descent * ratio).roundToInt()
            fm.ascent = fm.descent - mHeight
        }
    }
}
