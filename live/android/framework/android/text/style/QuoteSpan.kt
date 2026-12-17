// Translated from frameworks/base/core/java/android/text/style/QuoteSpan.java (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2006 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.text.style

import android.graphics.Canvas
import android.graphics.Paint
import android.text.Layout

open class QuoteSpan : LeadingMarginSpan {
    private val mColor: Int

    private val mStripeWidth: Int

    private val mGapWidth: Int

    constructor() : this(STANDARD_COLOR, STANDARD_STRIPE_WIDTH_PX, STANDARD_GAP_WIDTH_PX)

    constructor(color: Int) : this(color, STANDARD_STRIPE_WIDTH_PX, STANDARD_GAP_WIDTH_PX)

    constructor(color: Int, stripeWidth: Int, gapWidth: Int) {
        mColor = color
        mStripeWidth = stripeWidth
        mGapWidth = gapWidth
    }

    open val color: Int
        get() = mColor

    open val stripeWidth: Int
        get() = mStripeWidth

    open val gapWidth: Int
        get() = mGapWidth

    override fun getLeadingMargin(first: Boolean): Int = mStripeWidth + mGapWidth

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
    ) {
        val paint = checkNotNull(p)
        val style = paint.style
        val color = paint.color
        paint.style = Paint.Style.FILL
        paint.color = mColor
        checkNotNull(c)
            .drawRect(
                x.toFloat(),
                top.toFloat(),
                (x + dir * mStripeWidth).toFloat(),
                bottom.toFloat(),
                paint,
            )
        paint.style = style
        paint.color = color
    }

    override fun toString(): String =
        "QuoteSpan{color=#" +
            color.toUInt().toString(16).uppercase().padStart(8, '0') +
            ", stripeWidth=$stripeWidth, gapWidth=$gapWidth}"

    companion object {
        const val STANDARD_STRIPE_WIDTH_PX: Int = 2

        const val STANDARD_GAP_WIDTH_PX: Int = 2

        const val STANDARD_COLOR: Int = -16776961
    }
}
