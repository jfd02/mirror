// Translated from frameworks/base/libs/hwui/jni/PaintFilter.cpp (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright 2006, The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.graphics.natives

import android.graphics.natives.wasm.at_draw_filter_free
import android.graphics.natives.wasm.at_draw_filter_new

object DrawFilterNatives {
    internal fun nativeConstructor(clear: Int, set: Int): Long = at_draw_filter_new(clear, set).toLong()

    fun nativeDestructor(nativeDrawFilter: Long) = at_draw_filter_free(nativeDrawFilter.toInt())
}
