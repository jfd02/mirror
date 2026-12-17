// Translated from frameworks/base/core/java/android/text/style/TypefaceSpan.java
// (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2006 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.text.style

import android.graphics.Paint
import android.graphics.Typeface
import android.text.TextPaint

open class TypefaceSpan
private constructor(
    private val mFamily: String?,
    private val mTypeface: Typeface?,
) : MetricAffectingSpan() {
    constructor(family: String?) : this(family, null)

    constructor(typeface: Typeface) : this(null, typeface)

    open val family: String?
        get() = mFamily

    open val typeface: Typeface?
        get() = mTypeface

    override fun updateDrawState(ds: TextPaint) = updateTypeface(ds)

    override fun updateMeasureState(paint: TextPaint) = updateTypeface(paint)

    private fun updateTypeface(paint: Paint) {
        if (mTypeface != null) {
            paint.typeface = mTypeface
        } else if (mFamily != null) {
            applyFontFamily(paint, mFamily)
        }
    }

    private fun applyFontFamily(paint: Paint, family: String) {
        val style = paint.typeface?.style ?: Typeface.NORMAL
        val styledTypeface = Typeface.create(family, style)
        val fake = style and styledTypeface.style.inv()
        if ((fake and Typeface.BOLD) != 0) paint.isFakeBoldText = true
        if ((fake and Typeface.ITALIC) != 0) paint.textSkewX = -0.25f
        paint.typeface = styledTypeface
    }

    override fun toString(): String = "TypefaceSpan{family='$family', typeface=$typeface}"
}
