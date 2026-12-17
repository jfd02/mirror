// Translated from frameworks/base/graphics/java/android/graphics/text/GraphemeBreak.java
// (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2023 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.graphics.text

import android.graphics.natives.GraphemeBreakNatives

open class GraphemeBreak {
    private constructor()

    companion object {
        private fun nIsGraphemeBreak(
            advances: FloatArray,
            text: CharArray,
            start: Int,
            end: Int,
            isGraphemeBreak: BooleanArray,
        ) = GraphemeBreakNatives.nIsGraphemeBreak(advances, text, start, end, isGraphemeBreak)

        fun isGraphemeBreak(
            advances: FloatArray,
            text: CharArray,
            start: Int,
            end: Int,
            isGraphemeBreak: BooleanArray,
        ) {
            require(start <= end) { "start is greater than end: start = $start end = $end" }
            require(advances.size >= end) {
                "the length of advances is less than end advances.length = ${advances.size} end = $end"
            }
            if (isGraphemeBreak.size < end - start) {
                throw IndexOutOfBoundsException(
                    "isGraphemeBreak doesn't have enough space to receive the result, " +
                        "isGraphemeBreak.length: ${isGraphemeBreak.size} needed space: ${end - start}"
                )
            }
            nIsGraphemeBreak(advances, text, start, end, isGraphemeBreak)
        }
    }
}
