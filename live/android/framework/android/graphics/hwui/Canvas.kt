// Translated from frameworks/base/libs/hwui/hwui/Canvas.h (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2014 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.graphics.hwui

import minikin.Bidi
import minikin.Font
import minikin.Layout
import minikin.MeasuredText
import org.jetbrains.skia.Path

typealias ReadGlyphFunc = (glyphs: ShortArray, positions: FloatArray) -> Unit

class Canvas {
    val nativeCanvas: org.jetbrains.skia.Canvas
        get() = TODO("T2")

    val isHighContrastText: Boolean
        get() = TODO("T2")

    fun drawRect(left: Float, top: Float, right: Float, bottom: Float, paint: Paint) { TODO("T2") }

    fun drawGlyphs(font: Font, glyphIds: IntArray, positions: FloatArray, glyphCount: Int, paint: Paint) {
        TODO("T2")
    }

    fun drawText(
        text: CharArray, textSize: Int, start: Int, count: Int, contextStart: Int, contextCount: Int,
        x: Float, y: Float, bidiFlags: Bidi, origPaint: Paint, typeface: Typeface?, mt: MeasuredText?,
    ) { TODO("T2") }

    fun drawTextOnPath(
        text: CharArray, count: Int, bidiFlags: Bidi, path: Path, hOffset: Float, vOffset: Float,
        paint: Paint, typeface: Typeface?,
    ) { TODO("T2") }

    internal fun drawTextDecorations(x: Float, y: Float, length: Float, paint: Paint) { TODO("T2") }

    // The callback is valid only during this call. totalAdvance gives the decoration width.
    internal fun drawGlyphs(
        glyphFunc: ReadGlyphFunc,
        count: Int,
        paint: Paint,
        x: Float,
        y: Float,
        totalAdvance: Float,
    ) {
        TODO("T2")
    }

    internal fun drawLayoutOnPath(
        layout: Layout, hOffset: Float, vOffset: Float, paint: Paint, path: Path, start: Int, end: Int,
    ) { TODO("T2") }
}
