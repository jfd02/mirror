// Translated from frameworks/base/core/java/android/text/SpannedString.java (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2006 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.text

class SpannedString : SpannableStringInternal, CharSequence, GetChars, Spanned {
    constructor(
        source: CharSequence,
        ignoreNoCopySpan: Boolean,
    ) : super(source, 0, source.length, ignoreNoCopySpan)

    constructor(source: CharSequence) : super(source, 0, source.length, false)

    private constructor(
        source: CharSequence,
        start: Int,
        end: Int,
    ) : super(source, start, end, false)

    override fun subSequence(start: Int, end: Int): CharSequence = SpannedString(this, start, end)

    companion object {
        fun valueOf(source: CharSequence): SpannedString =
            if (source is SpannedString) source else SpannedString(source)
    }
}
