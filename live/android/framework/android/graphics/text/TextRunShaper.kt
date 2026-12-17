// Translated from frameworks/base/graphics/java/android/graphics/text/TextRunShaper.java
// (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2020 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.graphics.text

import android.graphics.Paint
import android.graphics.natives.TextRunShaperNatives
import android.text.TextUtils

open class TextRunShaper {
    private constructor()

    companion object {
        private fun nativeShapeTextRun(
            text: CharArray,
            start: Int,
            count: Int,
            contextStart: Int,
            contextCount: Int,
            isRtl: Boolean,
            nativePaint: Long,
        ): Long =
            TextRunShaperNatives.nativeShapeTextRun(
                text,
                start,
                count,
                contextStart,
                contextCount,
                isRtl,
                nativePaint,
            )

        private fun nativeShapeTextRun(
            text: String,
            start: Int,
            count: Int,
            contextStart: Int,
            contextCount: Int,
            isRtl: Boolean,
            nativePaint: Long,
        ): Long =
            TextRunShaperNatives.nativeShapeTextRun(
                text,
                start,
                count,
                contextStart,
                contextCount,
                isRtl,
                nativePaint,
            )

        fun shapeTextRun(
            text: CharArray,
            start: Int,
            count: Int,
            contextStart: Int,
            contextCount: Int,
            xOffset: Float,
            yOffset: Float,
            isRtl: Boolean,
            paint: Paint,
        ): PositionedGlyphs =
            PositionedGlyphs(
                nativeShapeTextRun(
                    text,
                    start,
                    count,
                    contextStart,
                    contextCount,
                    isRtl,
                    paint.nativeInstance,
                ),
                xOffset,
                yOffset,
            )

        fun shapeTextRun(
            text: CharSequence,
            start: Int,
            count: Int,
            contextStart: Int,
            contextCount: Int,
            xOffset: Float,
            yOffset: Float,
            isRtl: Boolean,
            paint: Paint,
        ): PositionedGlyphs {
            if (text is String) {
                return PositionedGlyphs(
                    nativeShapeTextRun(
                        text,
                        start,
                        count,
                        contextStart,
                        contextCount,
                        isRtl,
                        paint.nativeInstance,
                    ),
                    xOffset,
                    yOffset,
                )
            }
            val buf = CharArray(contextCount)
            TextUtils.getChars(text, contextStart, contextStart + contextCount, buf, 0)
            return PositionedGlyphs(
                nativeShapeTextRun(
                    buf,
                    start - contextStart,
                    count,
                    0,
                    contextCount,
                    isRtl,
                    paint.nativeInstance,
                ),
                xOffset,
                yOffset,
            )
        }
    }
}
