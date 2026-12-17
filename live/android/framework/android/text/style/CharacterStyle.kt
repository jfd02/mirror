// Translated from frameworks/base/core/java/android/text/style/CharacterStyle.java
// (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2006 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.text.style

import android.text.TextPaint

abstract class CharacterStyle {
    abstract fun updateDrawState(tp: TextPaint)

    open val underlying: CharacterStyle
        get() = this

    // The wrapper can be attached to the same text independently of its underlying span.
    private class Passthrough(private val mStyle: CharacterStyle) : CharacterStyle() {
        override fun updateDrawState(tp: TextPaint) = mStyle.updateDrawState(tp)

        override val underlying: CharacterStyle
            get() = mStyle.underlying
    }

    companion object {
        fun wrap(cs: CharacterStyle): CharacterStyle =
            if (cs is MetricAffectingSpan) MetricAffectingSpan.Passthrough(cs) else Passthrough(cs)
    }
}
