// Translated from frameworks/base/core/java/android/text/style/BulletSpan.java (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2006 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.text.style

import android.graphics.Canvas
import android.graphics.Paint
import android.text.Layout
import android.text.Spanned

open class BulletSpan : LeadingMarginSpan {
    private val mGapWidth: Int

    private val mBulletRadius: Int

    private val mColor: Int

    private val mWantColor: Boolean

    constructor() : this(STANDARD_GAP_WIDTH, STANDARD_COLOR, false, STANDARD_BULLET_RADIUS)

    constructor(gapWidth: Int) : this(gapWidth, STANDARD_COLOR, false, STANDARD_BULLET_RADIUS)

    constructor(gapWidth: Int, color: Int) : this(gapWidth, color, true, STANDARD_BULLET_RADIUS)

    constructor(
        gapWidth: Int,
        color: Int,
        bulletRadius: Int,
    ) : this(gapWidth, color, true, bulletRadius)

    constructor(gapWidth: Int, color: Int, wantColor: Boolean, bulletRadius: Int) {
        mGapWidth = gapWidth
        mBulletRadius = bulletRadius
        mColor = color
        mWantColor = wantColor
    }

    override fun getLeadingMargin(first: Boolean): Int = 2 * mBulletRadius + mGapWidth

    open val gapWidth: Int
        get() = mGapWidth

    open val bulletRadius: Int
        get() = mBulletRadius

    open val color: Int
        get() = mColor

    open val wantColor: Boolean
        get() = mWantColor

    override fun drawLeadingMargin(
        canvas: Canvas?,
        paint: Paint?,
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
        if ((text as Spanned).getSpanStart(this) == start) {
            val paint = checkNotNull(paint)
            val style = paint.style
            var oldcolor = 0

            if (mWantColor) {
                oldcolor = paint.color
                paint.color = mColor
            }

            paint.style = Paint.Style.FILL

            var bottom = bottom
            if (layout != null) {
                // Exclude the added line spacing to center the bullet vertically in the text.
                val line = layout.getLineForOffset(start)
                bottom -= layout.getLineExtra(line)
            }

            val yPosition = (top + bottom) / 2f
            val xPosition = (x + dir * mBulletRadius).toFloat()
            checkNotNull(canvas).drawCircle(xPosition, yPosition, mBulletRadius.toFloat(), paint)

            if (mWantColor) paint.color = oldcolor
            paint.style = style
        }
    }

    override fun toString(): String =
        "BulletSpan{gapWidth=$gapWidth, bulletRadius=$bulletRadius, color=" +
            color.toUInt().toString(16).uppercase().padStart(8, '0') +
            '}'

    companion object {
        private const val STANDARD_BULLET_RADIUS: Int = 4

        const val STANDARD_GAP_WIDTH: Int = 2

        private const val STANDARD_COLOR: Int = 0
    }
}
