// Translated from frameworks/base/core/java/android/text/style/StrikethroughSpan.java
// (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2006 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.text.style

import android.text.TextPaint

open class StrikethroughSpan : CharacterStyle(), UpdateAppearance {
    override fun updateDrawState(ds: TextPaint) {
        ds.isStrikeThruText = true
    }

    override fun toString(): String = "StrikethroughSpan{}"
}
