// Translated from frameworks/base/core/java/com/android/internal/util/GrowingArrayUtils.java (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2014 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package com.android.internal.util

class GrowingArrayUtils private constructor() {
    companion object {
        fun growSize(currentSize: Int): Int = if (currentSize <= 4) 8 else currentSize * 2

        fun append(array: IntArray, currentSize: Int, element: Int): IntArray {
            val result = if (currentSize + 1 > array.size) array.copyOf(growSize(currentSize)) else array
            result[currentSize] = element
            return result
        }

        fun append(array: LongArray, currentSize: Int, element: Long): LongArray {
            val result = if (currentSize + 1 > array.size) array.copyOf(growSize(currentSize)) else array
            result[currentSize] = element
            return result
        }

        fun append(array: BooleanArray, currentSize: Int, element: Boolean): BooleanArray {
            val result = if (currentSize + 1 > array.size) array.copyOf(growSize(currentSize)) else array
            result[currentSize] = element
            return result
        }

        fun <T> append(array: Array<T?>, currentSize: Int, element: T?): Array<T?> {
            val result = if (currentSize + 1 > array.size) array.copyOf(growSize(currentSize)) else array
            result[currentSize] = element
            return result
        }
    }
}
