// Translated from frameworks/base/core/java/android/text/Spannable.java (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2006 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.text

interface Spannable : Spanned {
    companion object {
        const val SPAN_EXCLUSIVE_EXCLUSIVE = Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
    }

    fun setSpan(what: Any, start: Int, end: Int, flags: Int)

    fun removeSpan(what: Any)

    fun removeSpan(what: Any, flags: Int) = removeSpan(what)

    open class Factory {
        open fun newSpannable(source: CharSequence): Spannable = SpannableString(source)

        companion object {
            val instance: Factory = Factory()
        }
    }
}
