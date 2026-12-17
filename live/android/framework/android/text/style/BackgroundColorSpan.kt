// Translated from frameworks/base/core/java/android/text/style/BackgroundColorSpan.java
// (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2006 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.text.style

import android.text.TextPaint

open class BackgroundColorSpan(color: Int) : CharacterStyle(), UpdateAppearance {
    private val mColor = color
    open val backgroundColor: Int
        get() = mColor

    override fun updateDrawState(textPaint: TextPaint) {
        textPaint.bgColor = mColor
    }

    override fun toString(): String =
        "BackgroundColorSpan{color=#" +
            backgroundColor.toUInt().toString(16).uppercase().padStart(8, '0') +
            '}'
}
