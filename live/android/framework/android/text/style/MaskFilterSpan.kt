// Translated from frameworks/base/core/java/android/text/style/MaskFilterSpan.java
// (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2006 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.text.style

import android.graphics.MaskFilter
import android.text.TextPaint

open class MaskFilterSpan(filter: MaskFilter) : CharacterStyle(), UpdateAppearance {
    private var mFilter = filter
    open val maskFilter: MaskFilter
        get() = mFilter

    override fun updateDrawState(ds: TextPaint) {
        ds.maskFilter = mFilter
    }

    override fun toString(): String = "MaskFilterSpan{filter=$maskFilter}"
}
