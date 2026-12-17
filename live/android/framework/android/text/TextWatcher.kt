// Translated from frameworks/base/core/java/android/text/TextWatcher.java (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2006 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.text

interface TextWatcher : NoCopySpan {
    fun beforeTextChanged(s: CharSequence, start: Int, count: Int, after: Int)

    fun onTextChanged(s: CharSequence, start: Int, before: Int, count: Int)

    fun afterTextChanged(s: Editable)
}
