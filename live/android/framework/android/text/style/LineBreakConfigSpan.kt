// Translated from frameworks/base/core/java/android/text/style/LineBreakConfigSpan.java
// (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2023 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.text.style

import android.graphics.text.LineBreakConfig

class LineBreakConfigSpan(lineBreakConfig: LineBreakConfig) {
    // Not ported: Parcel serialization requires Android runtime services.
    private val mLineBreakConfig = lineBreakConfig
    val lineBreakConfig: LineBreakConfig
        get() = mLineBreakConfig

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        return other is LineBreakConfigSpan && mLineBreakConfig == other.mLineBreakConfig
    }

    override fun hashCode(): Int = 31 + mLineBreakConfig.hashCode()

    override fun toString(): String = "LineBreakConfigSpan{mLineBreakConfig=$mLineBreakConfig}"

    companion object {
        fun createNoBreakSpan(): LineBreakConfigSpan = LineBreakConfigSpan(sNoBreakConfig)

        fun createNoHyphenationSpan(): LineBreakConfigSpan =
            LineBreakConfigSpan(sNoHyphenationConfig)

        private val sNoHyphenationConfig =
            LineBreakConfig.Builder().setHyphenation(LineBreakConfig.HYPHENATION_DISABLED).build()

        private val sNoBreakConfig =
            LineBreakConfig.Builder()
                .setLineBreakStyle(LineBreakConfig.LINE_BREAK_STYLE_NO_BREAK)
                .build()
    }
}
