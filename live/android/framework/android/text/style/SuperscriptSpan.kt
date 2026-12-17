// Translated from frameworks/base/core/java/android/text/style/SuperscriptSpan.java
// (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2006 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.text.style

import android.text.TextPaint

open class SuperscriptSpan : MetricAffectingSpan() {
    override fun updateDrawState(textPaint: TextPaint) {
        textPaint.baselineShift += (textPaint.ascent() / 2).toInt()
    }

    override fun updateMeasureState(textPaint: TextPaint) {
        textPaint.baselineShift += (textPaint.ascent() / 2).toInt()
    }

    override fun toString(): String = "SuperscriptSpan{}"
}
