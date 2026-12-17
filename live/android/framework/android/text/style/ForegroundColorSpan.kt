// Translated from frameworks/base/core/java/android/text/style/ForegroundColorSpan.java
// (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2006 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.text.style

import android.text.TextPaint

open class ForegroundColorSpan(color: Int) : CharacterStyle(), UpdateAppearance {
    private val mColor = color
    open val foregroundColor: Int
        get() = mColor

    override fun updateDrawState(textPaint: TextPaint) {
        textPaint.color = mColor
    }

    override fun toString(): String =
        "ForegroundColorSpan{color=#" +
            foregroundColor.toUInt().toString(16).uppercase().padStart(8, '0') +
            '}'
}
