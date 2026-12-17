// Translated from frameworks/base/core/java/android/text/TextDirectionHeuristic.java (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2011 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.text

interface TextDirectionHeuristic {
    fun isRtl(array: CharArray, start: Int, count: Int): Boolean

    fun isRtl(cs: CharSequence, start: Int, count: Int): Boolean
}
