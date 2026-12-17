// Translated from frameworks/base/core/java/android/text/style/MetricAffectingSpan.java
// (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2006 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.text.style

import android.text.TextPaint

abstract class MetricAffectingSpan : CharacterStyle(), UpdateLayout {
    abstract fun updateMeasureState(textPaint: TextPaint)

    override val underlying: MetricAffectingSpan
        get() = this

    open class Passthrough(cs: MetricAffectingSpan) : MetricAffectingSpan() {
        private var mStyle = cs

        override fun updateDrawState(tp: TextPaint) = mStyle.updateDrawState(tp)

        override fun updateMeasureState(tp: TextPaint) = mStyle.updateMeasureState(tp)

        override val underlying: MetricAffectingSpan
            get() = mStyle.underlying
    }
}
