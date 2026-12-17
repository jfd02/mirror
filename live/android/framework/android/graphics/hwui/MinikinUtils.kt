// Translated from frameworks/base/libs/hwui/hwui/MinikinUtils.h (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2014 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.graphics.hwui

import minikin.*

class MinikinUtils {
    companion object {
        fun prepareMinikinPaint(paint: Paint, typeface: Typeface): MinikinPaint = TODO("T2")

        fun doLayout(
            paint: Paint,
            bidiFlags: Bidi,
            typeface: Typeface?,
            buf: CharArray,
            bufSize: Int,
            start: Int,
            count: Int,
            contextStart: Int,
            contextCount: Int,
            mt: MeasuredText?,
        ): Layout = TODO("T2")

        fun getBounds(
            paint: Paint,
            bidiFlags: Bidi,
            typeface: Typeface?,
            buf: CharArray,
            bufSize: Int,
            out: MinikinRect,
        ) { TODO("T2") }

        fun measureText(
            paint: Paint,
            bidiFlags: Bidi,
            typeface: Typeface?,
            buf: CharArray,
            start: Int,
            count: Int,
            bufSize: Int,
            advances: FloatArray?,
            bounds: MinikinRect?,
            clusterCount: IntArray?,
        ): Float = TODO("T2")

        fun getFontExtent(
            paint: Paint,
            bidiFlags: Bidi,
            typeface: Typeface,
            buf: CharArray,
            start: Int,
            count: Int,
            bufSize: Int,
        ): MinikinExtent = TODO("T2")

        fun hasVariationSelector(typeface: Typeface, codepoint: Int, vs: Int): Boolean = TODO("T2")

        fun xOffsetForTextAlign(paint: Paint, layout: Layout): Float = TODO("T2")

        fun hOffsetForTextAlign(paint: Paint, layout: Layout, path: org.jetbrains.skia.Path): Float = TODO("T2")

        fun <F> forFontRun(layout: Layout, paint: Paint, f: F) { TODO("T2") }
    }
}
