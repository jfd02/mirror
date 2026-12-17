// Translated from frameworks/base/core/java/com/android/internal/util/FastMath.java
// (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2007 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package com.android.internal.util

class FastMath private constructor() {
    companion object {
        fun round(value: Float): Int {
            val lx = (value * (65536 * 256f)).toLong()
            return ((lx + 0x800000) shr 24).toInt()
        }
    }
}
