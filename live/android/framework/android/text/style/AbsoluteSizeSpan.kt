// Translated from frameworks/base/core/java/android/text/style/AbsoluteSizeSpan.java
// (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2008 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.text.style

import android.text.TextPaint

open class AbsoluteSizeSpan(size: Int, dip: Boolean) : MetricAffectingSpan() {
    private val mSize = size
    private val mDip = dip

    constructor(size: Int) : this(size, false)

    open val size: Int
        get() = mSize

    open val dip: Boolean
        get() = mDip

    override fun updateDrawState(ds: TextPaint) {
        ds.textSize = if (mDip) mSize * ds.density else mSize.toFloat()
    }

    override fun updateMeasureState(ds: TextPaint) {
        ds.textSize = if (mDip) mSize * ds.density else mSize.toFloat()
    }

    override fun toString(): String = "AbsoluteSizeSpan{size=$size, isDip=$dip}"
}
