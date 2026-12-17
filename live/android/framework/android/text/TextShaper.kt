// Translated from frameworks/base/core/java/android/text/TextShaper.java (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2020 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.text

import android.graphics.text.PositionedGlyphs

open class TextShaper {
    private constructor()

    interface GlyphsConsumer {
        fun accept(start: Int, count: Int, glyphs: PositionedGlyphs, paint: TextPaint)
    }

    companion object {
        fun shapeText(
            text: CharSequence,
            start: Int,
            count: Int,
            dir: TextDirectionHeuristic,
            paint: TextPaint,
            consumer: GlyphsConsumer,
        ) {
            val mp = MeasuredParagraph.buildForBidi(text, start, start + count, dir, null)
            val tl = TextLine.obtain()
            try {
                tl.set(paint, text, start, start + count, mp.paragraphDir, mp.getDirections(0, count),
                    false, null, -1, -1, false)
                tl.shape(consumer)
            } finally {
                TextLine.recycle(tl)
            }
        }
    }
}
