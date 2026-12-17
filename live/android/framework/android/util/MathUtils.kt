// Translated from frameworks/base/core/java/android/util/MathUtils.java (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2009 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.util

class MathUtils private constructor() {
    companion object {
        fun constrain(amount: Int, low: Int, high: Int): Int =
            if (amount < low) low else if (amount > high) high else amount

        fun constrain(amount: Long, low: Long, high: Long): Long =
            if (amount < low) low else if (amount > high) high else amount

        fun constrain(amount: Float, low: Float, high: Float): Float =
            if (amount < low) low else if (amount > high) high else amount

        fun lerp(start: Float, stop: Float, amount: Float): Float =
            start + (stop - start) * amount
    }
}
