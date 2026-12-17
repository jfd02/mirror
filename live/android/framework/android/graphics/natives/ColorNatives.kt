// Translated from frameworks/base/libs/hwui/jni/android_graphics_Color.cpp (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2024 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.graphics.natives

import android.graphics.natives.wasm.*

object ColorNatives {
    fun nativeRGBToHSV(red: Int, green: Int, blue: Int, hsv: FloatArray) = NativeMemory().use { memory ->
        val values = memory.alloc(12)
        at_color_rgb_to_hsv(red, green, blue, values)
        copyNativeFloats(values, hsv, 0, 3)
    }

    fun nativeHSVToColor(alpha: Int, hsv: FloatArray): Int = NativeMemory().use { memory ->
        at_color_hsv_to_color(alpha, memory.floats(hsv.copyOfRange(0, 3)))
    }
}
