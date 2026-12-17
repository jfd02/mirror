// Translated from frameworks/base/core/java/android/text/GetChars.java (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2006 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.text

interface GetChars : CharSequence {
    fun getChars(start: Int, end: Int, dest: CharArray, destoff: Int)
}
