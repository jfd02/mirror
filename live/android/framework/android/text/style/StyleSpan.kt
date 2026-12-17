// Translated from frameworks/base/core/java/android/text/style/StyleSpan.java (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2006 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.text.style

import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.fonts.FontStyle
import android.text.TextPaint

open class StyleSpan(style: Int, fontWeightAdjustment: Int) : MetricAffectingSpan() {
    private val mStyle = style
    private val mFontWeightAdjustment = fontWeightAdjustment

    constructor(style: Int) : this(style, FONT_WEIGHT_ADJUSTMENT_UNDEFINED)

    open val style: Int
        get() = mStyle

    open val fontWeightAdjustment: Int
        get() = mFontWeightAdjustment

    override fun updateDrawState(ds: TextPaint) = apply(ds, mStyle, mFontWeightAdjustment)

    override fun updateMeasureState(paint: TextPaint) = apply(paint, mStyle, mFontWeightAdjustment)

    override fun toString(): String =
        "StyleSpan{style=$style, fontWeightAdjustment=$fontWeightAdjustment}"

    companion object {
        // The Configuration shim does not declare this framework constant.
        private const val FONT_WEIGHT_ADJUSTMENT_UNDEFINED = Int.MAX_VALUE

        private fun apply(paint: Paint, style: Int, fontWeightAdjustment: Int) {
            val old = paint.typeface
            val oldStyle = old?.style ?: 0
            val want = oldStyle or style
            var tf =
                if (old == null) Typeface.defaultFromStyle(want) else Typeface.create(old, want)

            // Base typeface may already be bolded by auto bold. Bold further.
            if (
                (style and Typeface.BOLD) != 0 &&
                    fontWeightAdjustment != 0 &&
                    fontWeightAdjustment != FONT_WEIGHT_ADJUSTMENT_UNDEFINED
            ) {
                val newWeight =
                    minOf(
                        maxOf(tf.weight + fontWeightAdjustment, FontStyle.FONT_WEIGHT_MIN),
                        FontStyle.FONT_WEIGHT_MAX,
                    )
                tf = Typeface.create(tf, newWeight, (want and Typeface.ITALIC) != 0)
            }

            val fake = want and tf.style.inv()
            if ((fake and Typeface.BOLD) != 0) paint.isFakeBoldText = true
            if ((fake and Typeface.ITALIC) != 0) paint.textSkewX = -0.25f
            paint.typeface = tf
        }
    }
}
