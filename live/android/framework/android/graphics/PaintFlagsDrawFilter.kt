// Translated from frameworks/base/graphics/java/android/graphics/PaintFlagsDrawFilter.java (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2008 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.graphics

import android.graphics.natives.DrawFilterNatives

class PaintFlagsDrawFilter(clearBits: Int, setBits: Int) : DrawFilter() {
    init {
        mNativeInt = DrawFilterNatives.nativeConstructor(clearBits, setBits)
    }
}
