// Translated from frameworks/base/graphics/java/android/graphics/text/LineBreakConfig.java
// (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2022 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.graphics.text

import android.app.compat.CompatChanges

class LineBreakConfig {
    // Not ported: Parcel serialization and native allocation registries require Android runtime
    // services.

    class Builder {
        private var mLineBreakStyle: Int = LINE_BREAK_STYLE_UNSPECIFIED

        private var mLineBreakWordStyle: Int = LINE_BREAK_WORD_STYLE_UNSPECIFIED

        private var mHyphenation: Int = HYPHENATION_UNSPECIFIED

        constructor() {
            reset(null)
        }

        fun merge(config: LineBreakConfig): Builder {
            if (config.mLineBreakStyle != LINE_BREAK_STYLE_UNSPECIFIED) {
                mLineBreakStyle = config.mLineBreakStyle
            }
            if (config.mLineBreakWordStyle != LINE_BREAK_WORD_STYLE_UNSPECIFIED) {
                mLineBreakWordStyle = config.mLineBreakWordStyle
            }
            if (config.mHyphenation != HYPHENATION_UNSPECIFIED) {
                mHyphenation = config.mHyphenation
            }
            return this
        }

        fun reset(config: LineBreakConfig?): Builder {
            if (config == null) {
                mLineBreakStyle = LINE_BREAK_STYLE_UNSPECIFIED
                mLineBreakWordStyle = LINE_BREAK_WORD_STYLE_UNSPECIFIED
                mHyphenation = HYPHENATION_UNSPECIFIED
            } else {
                mLineBreakStyle = config.mLineBreakStyle
                mLineBreakWordStyle = config.mLineBreakWordStyle
                mHyphenation = config.mHyphenation
            }
            return this
        }

        fun setLineBreakStyle(lineBreakStyle: Int): Builder {
            mLineBreakStyle = lineBreakStyle
            return this
        }

        fun setLineBreakWordStyle(lineBreakWordStyle: Int): Builder {
            mLineBreakWordStyle = lineBreakWordStyle
            return this
        }

        fun setHyphenation(hyphenation: Int): Builder {
            mHyphenation = hyphenation
            return this
        }

        fun build(): LineBreakConfig =
            LineBreakConfig(mLineBreakStyle, mLineBreakWordStyle, mHyphenation)
    }

    private val mLineBreakStyle: Int

    private val mLineBreakWordStyle: Int

    private val mHyphenation: Int

    constructor(lineBreakStyle: Int, lineBreakWordStyle: Int, hyphenation: Int) {
        mLineBreakStyle = lineBreakStyle
        mLineBreakWordStyle = lineBreakWordStyle
        mHyphenation = hyphenation
    }

    val lineBreakStyle: Int
        get() = mLineBreakStyle

    val lineBreakWordStyle: Int
        get() = mLineBreakWordStyle

    val hyphenation: Int
        get() = mHyphenation

    fun merge(config: LineBreakConfig): LineBreakConfig =
        LineBreakConfig(
            if (config.mLineBreakStyle == LINE_BREAK_STYLE_UNSPECIFIED) mLineBreakStyle
            else config.mLineBreakStyle,
            if (config.mLineBreakWordStyle == LINE_BREAK_WORD_STYLE_UNSPECIFIED) mLineBreakWordStyle
            else config.mLineBreakWordStyle,
            if (config.mHyphenation == HYPHENATION_UNSPECIFIED) mHyphenation
            else config.mHyphenation,
        )

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is LineBreakConfig) return false
        return mLineBreakStyle == other.mLineBreakStyle &&
            mLineBreakWordStyle == other.mLineBreakWordStyle &&
            mHyphenation == other.mHyphenation
    }

    override fun hashCode(): Int =
        intArrayOf(mLineBreakStyle, mLineBreakWordStyle, mHyphenation).contentHashCode()

    override fun toString(): String =
        "LineBreakConfig{mLineBreakStyle=$mLineBreakStyle, mLineBreakWordStyle=$mLineBreakWordStyle, mHyphenation= $mHyphenation}"

    companion object {
        const val HYPHENATION_UNSPECIFIED: Int = -1

        const val HYPHENATION_DISABLED: Int = 0

        const val HYPHENATION_ENABLED: Int = 1

        const val LINE_BREAK_STYLE_UNSPECIFIED: Int = -1

        const val LINE_BREAK_STYLE_NONE: Int = 0

        const val LINE_BREAK_STYLE_LOOSE: Int = 1

        const val LINE_BREAK_STYLE_NORMAL: Int = 2

        const val LINE_BREAK_STYLE_STRICT: Int = 3

        const val LINE_BREAK_STYLE_NO_BREAK: Int = 4

        const val LINE_BREAK_STYLE_AUTO: Int = 5

        const val LINE_BREAK_WORD_STYLE_UNSPECIFIED: Int = -1

        const val LINE_BREAK_WORD_STYLE_NONE: Int = 0

        const val LINE_BREAK_WORD_STYLE_PHRASE: Int = 1

        const val LINE_BREAK_WORD_STYLE_AUTO: Int = 2

        fun getLineBreakConfig(lineBreakStyle: Int, lineBreakWordStyle: Int): LineBreakConfig =
            Builder()
                .setLineBreakStyle(lineBreakStyle)
                .setLineBreakWordStyle(lineBreakWordStyle)
                .build()

        val NONE: LineBreakConfig =
            getLineBreakConfig(LINE_BREAK_STYLE_NONE, LINE_BREAK_WORD_STYLE_NONE)

        fun getResolvedLineBreakStyle(config: LineBreakConfig?): Int {
            // Divergence: the preview host supplies the app's target SDK in place of VMRuntime.
            val defaultStyle =
                if (CompatChanges.targetSdkVersion >= 35) LINE_BREAK_STYLE_AUTO
                else LINE_BREAK_STYLE_NONE
            if (config == null) return defaultStyle
            return if (config.mLineBreakStyle == LINE_BREAK_STYLE_UNSPECIFIED) defaultStyle
            else config.mLineBreakStyle
        }

        fun getResolvedLineBreakWordStyle(config: LineBreakConfig?): Int {
            // Divergence: the preview host supplies the app's target SDK in place of VMRuntime.
            val defaultStyle =
                if (CompatChanges.targetSdkVersion >= 35) LINE_BREAK_WORD_STYLE_AUTO
                else LINE_BREAK_WORD_STYLE_NONE
            if (config == null) return defaultStyle
            return if (config.mLineBreakWordStyle == LINE_BREAK_WORD_STYLE_UNSPECIFIED) defaultStyle
            else config.mLineBreakWordStyle
        }

        fun getResolvedHyphenation(config: LineBreakConfig?): Int {
            if (config == null) return HYPHENATION_ENABLED
            return if (config.mHyphenation == HYPHENATION_UNSPECIFIED) HYPHENATION_ENABLED
            else config.mHyphenation
        }
    }
}
