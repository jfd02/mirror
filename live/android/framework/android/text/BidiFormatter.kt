// Translated from frameworks/base/core/java/android/text/BidiFormatter.java (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// SPDX-License-Identifier: Apache-2.0
/*
 * Copyright (C) 2013 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package android.text

import java.lang.Character
import java.util.Locale
import org.jetbrains.skia.icu.CharDirection

class BidiFormatter private constructor(
    val isRtlContext: Boolean,
    val stereoReset: Boolean,
    private val defaultHeuristic: TextDirectionHeuristic,
) {
    class Builder(private val rtlContext: Boolean) {
        constructor() : this(Locale.getDefault())
        constructor(locale: Locale) : this(isRtlLocale(locale))

        private var reset = true
        private var heuristic = TextDirectionHeuristics.FIRSTSTRONG_LTR

        fun stereoReset(stereoReset: Boolean) = apply { reset = stereoReset }

        fun setTextDirectionHeuristic(heuristic: TextDirectionHeuristic) = apply {
            this.heuristic = heuristic
        }

        fun build(): BidiFormatter =
            if (reset && heuristic == TextDirectionHeuristics.FIRSTSTRONG_LTR) getInstance(rtlContext)
            else BidiFormatter(rtlContext, reset, heuristic)
    }

    fun isRtl(text: CharSequence): Boolean = defaultHeuristic.isRtl(text, 0, text.length)

    fun unicodeWrap(
        text: String,
        heuristic: TextDirectionHeuristic = defaultHeuristic,
        isolate: Boolean = true,
    ): String = unicodeWrap(text as CharSequence, heuristic, isolate).toString()

    fun unicodeWrap(text: String, isolate: Boolean): String = unicodeWrap(text, defaultHeuristic, isolate)

    fun unicodeWrap(
        text: CharSequence,
        heuristic: TextDirectionHeuristic = defaultHeuristic,
        isolate: Boolean = true,
    ): CharSequence {
        val textRtl = heuristic.isRtl(text, 0, text.length)
        val result = SpannableStringBuilder()
        val mark = if (isRtlContext) '\u200f' else '\u200e'
        val oppositeDir = if (isRtlContext) -1 else 1
        val estimator = DirectionalityEstimator(text)
        if (stereoReset && isolate && (textRtl != isRtlContext || estimator.entryDir() == oppositeDir)) {
            result.append(mark)
        }
        if (textRtl != isRtlContext) {
            result.append(if (textRtl) '\u202b' else '\u202a')
            result.append(text)
            result.append('\u202c')
        } else {
            result.append(text)
        }
        if (isolate && (textRtl != isRtlContext || estimator.exitDir() == oppositeDir)) result.append(mark)
        return result
    }

    fun unicodeWrap(text: CharSequence, isolate: Boolean): CharSequence =
        unicodeWrap(text, defaultHeuristic, isolate)

    // The formatter uses the estimator in plain-text mode.
    private class DirectionalityEstimator(private val text: CharSequence) {
        private var index = 0

        fun entryDir(): Int {
            index = 0
            var embeddingLevel = 0
            var embeddingLevelDir = 0
            var firstNonEmptyEmbeddingLevel = 0
            while (index < text.length && firstNonEmptyEmbeddingLevel == 0) {
                when (dirTypeForward()) {
                    CharDirection.LEFT_TO_RIGHT_EMBEDDING,
                    CharDirection.LEFT_TO_RIGHT_OVERRIDE -> {
                        ++embeddingLevel
                        embeddingLevelDir = -1
                    }
                    CharDirection.RIGHT_TO_LEFT_EMBEDDING,
                    CharDirection.RIGHT_TO_LEFT_OVERRIDE -> {
                        ++embeddingLevel
                        embeddingLevelDir = 1
                    }
                    CharDirection.POP_DIRECTIONAL_FORMAT -> {
                        --embeddingLevel
                        embeddingLevelDir = 0
                    }
                    CharDirection.BOUNDARY_NEUTRAL -> Unit
                    CharDirection.LEFT_TO_RIGHT -> {
                        if (embeddingLevel == 0) return -1
                        firstNonEmptyEmbeddingLevel = embeddingLevel
                    }
                    CharDirection.RIGHT_TO_LEFT,
                    CharDirection.RIGHT_TO_LEFT_ARABIC -> {
                        if (embeddingLevel == 0) return 1
                        firstNonEmptyEmbeddingLevel = embeddingLevel
                    }
                    else -> firstNonEmptyEmbeddingLevel = embeddingLevel
                }
            }
            if (firstNonEmptyEmbeddingLevel == 0) return 0
            if (embeddingLevelDir != 0) return embeddingLevelDir

            // Recover the direction of the first nonempty embedding.
            while (index > 0) {
                when (dirTypeBackward()) {
                    CharDirection.LEFT_TO_RIGHT_EMBEDDING,
                    CharDirection.LEFT_TO_RIGHT_OVERRIDE -> {
                        if (firstNonEmptyEmbeddingLevel == embeddingLevel) return -1
                        --embeddingLevel
                    }
                    CharDirection.RIGHT_TO_LEFT_EMBEDDING,
                    CharDirection.RIGHT_TO_LEFT_OVERRIDE -> {
                        if (firstNonEmptyEmbeddingLevel == embeddingLevel) return 1
                        --embeddingLevel
                    }
                    CharDirection.POP_DIRECTIONAL_FORMAT -> ++embeddingLevel
                }
            }
            return 0
        }

        fun exitDir(): Int {
            index = text.length
            var embeddingLevel = 0
            var lastNonEmptyEmbeddingLevel = 0
            while (index > 0) {
                when (dirTypeBackward()) {
                    CharDirection.LEFT_TO_RIGHT -> {
                        if (embeddingLevel == 0) return -1
                        if (lastNonEmptyEmbeddingLevel == 0)
                            lastNonEmptyEmbeddingLevel = embeddingLevel
                    }
                    CharDirection.LEFT_TO_RIGHT_EMBEDDING,
                    CharDirection.LEFT_TO_RIGHT_OVERRIDE -> {
                        if (lastNonEmptyEmbeddingLevel == embeddingLevel) return -1
                        --embeddingLevel
                    }
                    CharDirection.RIGHT_TO_LEFT,
                    CharDirection.RIGHT_TO_LEFT_ARABIC -> {
                        if (embeddingLevel == 0) return 1
                        if (lastNonEmptyEmbeddingLevel == 0)
                            lastNonEmptyEmbeddingLevel = embeddingLevel
                    }
                    CharDirection.RIGHT_TO_LEFT_EMBEDDING,
                    CharDirection.RIGHT_TO_LEFT_OVERRIDE -> {
                        if (lastNonEmptyEmbeddingLevel == embeddingLevel) return 1
                        --embeddingLevel
                    }
                    CharDirection.POP_DIRECTIONAL_FORMAT -> ++embeddingLevel
                    CharDirection.BOUNDARY_NEUTRAL -> Unit
                    else ->
                        if (lastNonEmptyEmbeddingLevel == 0)
                            lastNonEmptyEmbeddingLevel = embeddingLevel
                }
            }
            return 0
        }

        private fun dirTypeForward(): Int {
            val cp = Character.codePointAt(text, index)
            index += Character.charCount(cp)
            return CharDirection.of(cp)
        }

        private fun dirTypeBackward(): Int {
            val cp = Character.codePointBefore(text, index)
            index -= Character.charCount(cp)
            return CharDirection.of(cp)
        }
    }

    companion object {
        private val LTR = BidiFormatter(false, true, TextDirectionHeuristics.FIRSTSTRONG_LTR)
        private val RTL = BidiFormatter(true, true, TextDirectionHeuristics.FIRSTSTRONG_LTR)

        fun getInstance(): BidiFormatter = getInstance(Locale.getDefault())
        fun getInstance(locale: Locale): BidiFormatter = getInstance(isRtlLocale(locale))
        fun getInstance(rtlContext: Boolean): BidiFormatter = if (rtlContext) RTL else LTR

        private fun isRtlLocale(locale: Locale): Boolean = TextUtils.getLayoutDirectionFromLocale(locale) == 1
    }
}
