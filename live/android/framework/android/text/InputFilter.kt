// Translated from frameworks/base/core/java/android/text/InputFilter.java (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2006 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
@file:OptIn(ExperimentalWasmJsInterop::class)

package android.text

import java.lang.Character
import java.util.Locale
import kotlin.reflect.KClass

interface InputFilter {
    fun filter(
        source: CharSequence,
        start: Int,
        end: Int,
        dest: Spanned,
        dstart: Int,
        dend: Int,
    ): CharSequence?

    open class AllCaps : InputFilter {
        private val mLocale: Locale?

        constructor() {
            mLocale = null
        }

        constructor(locale: Locale) {
            mLocale = locale
        }

        override fun filter(
            source: CharSequence,
            start: Int,
            end: Int,
            dest: Spanned,
            dstart: Int,
            dend: Int,
        ): CharSequence? {
            val wrapper = CharSequenceWrapper(source, start, end)
            var lowerOrTitleFound = false
            var i = 0
            while (i < wrapper.length) {
                // Access the wrapper so a code point never extends beyond end.
                val cp = Character.codePointAt(wrapper, i)
                if (isLowerOrTitleCase(cp)) {
                    lowerOrTitleFound = true
                    break
                }
                i += Character.charCount(cp)
            }
            if (!lowerOrTitleFound) return null

            val copySpans = source is Spanned
            val upper = TextUtils.toUpperCase(mLocale, wrapper, copySpans)
            if (upper === wrapper) return null
            // Return a SpannableString or String for backward compatibility.
            return if (copySpans) SpannableString(upper) else upper.toString()
        }

        private class CharSequenceWrapper(
            private val mSource: CharSequence,
            private val mStart: Int,
            private val mEnd: Int,
        ) : Spanned {
            private val mLength = mEnd - mStart

            override val length: Int
                get() = mLength

            override fun get(index: Int): Char {
                if (index < 0 || index >= mLength) throw IndexOutOfBoundsException()
                return mSource[mStart + index]
            }

            override fun subSequence(start: Int, end: Int): CharSequence {
                if (start < 0 || end < 0 || end > mLength || start > end)
                    throw IndexOutOfBoundsException()
                return CharSequenceWrapper(mSource, mStart + start, mStart + end)
            }

            override fun toString(): String = mSource.subSequence(mStart, mEnd).toString()

            override fun <T : Any> getSpans(start: Int, end: Int, type: KClass<T>): Array<T> =
                (mSource as Spanned).getSpans(mStart + start, mStart + end, type)

            override fun getSpanStart(tag: Any): Int =
                (mSource as Spanned).getSpanStart(tag) - mStart

            override fun getSpanEnd(tag: Any): Int = (mSource as Spanned).getSpanEnd(tag) - mStart

            override fun getSpanFlags(tag: Any): Int = (mSource as Spanned).getSpanFlags(tag)

            override fun nextSpanTransition(start: Int, limit: Int, type: KClass<*>?): Int =
                (mSource as Spanned).nextSpanTransition(mStart + start, mStart + limit, type) -
                    mStart
        }
    }

    open class LengthFilter(max: Int) : InputFilter {
        private val mMax = max

        override fun filter(
            source: CharSequence,
            start: Int,
            end: Int,
            dest: Spanned,
            dstart: Int,
            dend: Int,
        ): CharSequence? {
            var keep = mMax - (dest.length - (dend - dstart))
            if (keep <= 0) return ""
            if (keep >= end - start) return null

            keep += start
            if (Character.isHighSurrogate(source[keep - 1])) {
                --keep
                if (keep == start) return ""
            }
            return source.subSequence(start, keep)
        }

        open val max: Int
            get() = mMax
    }
}

// Wasm's Character shim has no Unicode lowercase and titlecase classifications.
private fun isLowerOrTitleCase(cp: Int): Boolean =
    js("/[\\p{Lowercase}\\p{Lt}]/u.test(String.fromCodePoint(cp))")
