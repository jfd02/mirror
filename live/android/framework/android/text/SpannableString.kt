// Translated from frameworks/base/core/java/android/text/SpannableString.java (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2006 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.text

open class SpannableString : SpannableStringInternal, CharSequence, GetChars, Spannable {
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

    override fun setSpan(what: Any, start: Int, end: Int, flags: Int) =
        super.setSpan(what, start, end, flags)

    override fun removeSpan(what: Any) = super<SpannableStringInternal>.removeSpan(what)

    override fun removeSpan(what: Any, flags: Int) =
        super<SpannableStringInternal>.removeSpan(what, flags)

    override fun subSequence(start: Int, end: Int): CharSequence = SpannableString(this, start, end)

    companion object {
        fun valueOf(source: CharSequence): SpannableString =
            if (source is SpannableString) source else SpannableString(source)
    }
}
