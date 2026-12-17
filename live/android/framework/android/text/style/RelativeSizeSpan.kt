// Translated from frameworks/base/core/java/android/text/style/RelativeSizeSpan.java
// (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2006 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.text.style

import android.text.TextPaint

open class RelativeSizeSpan(proportion: Float) : MetricAffectingSpan() {
    private val mProportion = proportion
    open val sizeChange: Float
        get() = mProportion

    override fun updateDrawState(ds: TextPaint) {
        ds.textSize *= mProportion
    }

    override fun updateMeasureState(ds: TextPaint) {
        ds.textSize *= mProportion
    }

    override fun toString(): String = "RelativeSizeSpan{proportion=$sizeChange}"
}
