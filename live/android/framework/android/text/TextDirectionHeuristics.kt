// Translated from frameworks/base/core/java/android/text/TextDirectionHeuristics.java
// (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2011 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
@file:OptIn(ExperimentalWasmJsInterop::class)

package android.text

import java.lang.Character
import java.util.Locale
import org.jetbrains.skia.icu.CharDirection

open class TextDirectionHeuristics {
    companion object {
        val LTR: TextDirectionHeuristic = TextDirectionHeuristicInternal(null, false)
        val RTL: TextDirectionHeuristic = TextDirectionHeuristicInternal(null, true)
        val FIRSTSTRONG_LTR: TextDirectionHeuristic =
            TextDirectionHeuristicInternal(FirstStrong.INSTANCE, false)
        val FIRSTSTRONG_RTL: TextDirectionHeuristic =
            TextDirectionHeuristicInternal(FirstStrong.INSTANCE, true)
        val ANYRTL_LTR: TextDirectionHeuristic =
            TextDirectionHeuristicInternal(AnyStrong.INSTANCE_RTL, false)
        val LOCALE: TextDirectionHeuristic = TextDirectionHeuristicLocale.INSTANCE

        private const val STATE_TRUE = 0
        private const val STATE_FALSE = 1
        private const val STATE_UNKNOWN = 2

        private fun isRtlCodePoint(codePoint: Int): Int {
            // Java Character reports UNDEFINED for unassigned characters and lone surrogates.
            // ICU's direction lookup supplies the derived bidi class for both.
            if (isUndefined(codePoint)) {
                return when {
                    codePoint in 0x0590..0x08FF ||
                        codePoint in 0xFB1D..0xFDCF ||
                        codePoint in 0xFDF0..0xFDFF ||
                        codePoint in 0xFE70..0xFEFF ||
                        codePoint in 0x10800..0x10FFF ||
                        codePoint in 0x1E800..0x1EFFF -> STATE_TRUE
                    codePoint in 0x2065..0x2069 ||
                        codePoint in 0xFFF0..0xFFF8 ||
                        codePoint in 0xE0000..0xE0FFF ||
                        codePoint in 0xFDD0..0xFDEF ||
                        (codePoint and 0xFFFE) == 0xFFFE ||
                        codePoint in 0x20A0..0x20CF ||
                        codePoint in 0xD800..0xDFFF -> STATE_UNKNOWN
                    else -> STATE_FALSE
                }
            }
            return when (CharDirection.of(codePoint)) {
                CharDirection.LEFT_TO_RIGHT -> STATE_FALSE
                CharDirection.RIGHT_TO_LEFT,
                CharDirection.RIGHT_TO_LEFT_ARABIC -> STATE_TRUE
                else -> STATE_UNKNOWN
            }
        }
    }

    private abstract class TextDirectionHeuristicImpl(
        private val mAlgorithm: TextDirectionAlgorithm?
    ) : TextDirectionHeuristic {
        protected abstract fun defaultIsRtl(): Boolean

        override fun isRtl(array: CharArray, start: Int, count: Int): Boolean =
            isRtl(array.concatToString(), start, count)

        override fun isRtl(cs: CharSequence, start: Int, count: Int): Boolean {
            require(start >= 0 && count >= 0 && cs.length - count >= start)
            if (mAlgorithm == null) return defaultIsRtl()
            return doCheck(cs, start, count)
        }

        private fun doCheck(cs: CharSequence, start: Int, count: Int): Boolean =
            when (mAlgorithm!!.checkRtl(cs, start, count)) {
                STATE_TRUE -> true
                STATE_FALSE -> false
                else -> defaultIsRtl()
            }
    }

    private class TextDirectionHeuristicInternal(
        algorithm: TextDirectionAlgorithm?,
        private val mDefaultIsRtl: Boolean,
    ) : TextDirectionHeuristicImpl(algorithm) {
        override fun defaultIsRtl(): Boolean = mDefaultIsRtl
    }

    private interface TextDirectionAlgorithm {
        fun checkRtl(cs: CharSequence, start: Int, count: Int): Int
    }

    private class FirstStrong private constructor() : TextDirectionAlgorithm {
        override fun checkRtl(cs: CharSequence, start: Int, count: Int): Int {
            var result = STATE_UNKNOWN
            var openIsolateCount = 0
            var i = start
            val end = start + count
            while (i < end && result == STATE_UNKNOWN) {
                val cp = Character.codePointAt(cs, i)
                if (cp in 0x2066..0x2068) {
                    openIsolateCount++
                } else if (cp == 0x2069) {
                    if (openIsolateCount > 0) openIsolateCount--
                } else if (openIsolateCount == 0) {
                    // Only consider the characters outside isolate pairs.
                    result = isRtlCodePoint(cp)
                }
                i += Character.charCount(cp)
            }
            return result
        }

        companion object {
            val INSTANCE = FirstStrong()
        }
    }

    private class AnyStrong private constructor(private val mLookForRtl: Boolean) :
        TextDirectionAlgorithm {
        override fun checkRtl(cs: CharSequence, start: Int, count: Int): Int {
            var haveUnlookedFor = false
            var openIsolateCount = 0
            var i = start
            val end = start + count
            while (i < end) {
                val cp = Character.codePointAt(cs, i)
                if (cp in 0x2066..0x2068) {
                    openIsolateCount++
                } else if (cp == 0x2069) {
                    if (openIsolateCount > 0) openIsolateCount--
                } else if (openIsolateCount == 0) {
                    when (isRtlCodePoint(cp)) {
                        STATE_TRUE -> {
                            if (mLookForRtl) return STATE_TRUE
                            haveUnlookedFor = true
                        }
                        STATE_FALSE -> {
                            if (!mLookForRtl) return STATE_FALSE
                            haveUnlookedFor = true
                        }
                    }
                }
                i += Character.charCount(cp)
            }
            if (haveUnlookedFor) return if (mLookForRtl) STATE_FALSE else STATE_TRUE
            return STATE_UNKNOWN
        }

        companion object {
            val INSTANCE_RTL = AnyStrong(true)
            val INSTANCE_LTR = AnyStrong(false)
        }
    }

    private class TextDirectionHeuristicLocale : TextDirectionHeuristicImpl(null) {
        override fun defaultIsRtl(): Boolean =
            TextUtils.getLayoutDirectionFromLocale(Locale.getDefault()) == 1

        companion object {
            val INSTANCE = TextDirectionHeuristicLocale()
        }
    }
}

// Divergence: Wasm's Java Character shim has no general category query.
private fun isUndefined(codePoint: Int): Boolean =
    js("/[\\p{Cn}\\p{Cs}]/u.test(String.fromCodePoint(codePoint))")
