// Translated from frameworks/base/core/java/android/text/SpanWatcher.java (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2006 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.text

interface SpanWatcher : NoCopySpan {
    fun onSpanAdded(text: Spannable, what: Any, start: Int, end: Int)

    fun onSpanRemoved(text: Spannable, what: Any, start: Int, end: Int)

    fun onSpanChanged(text: Spannable, what: Any, ostart: Int, oend: Int, nstart: Int, nend: Int)
}
