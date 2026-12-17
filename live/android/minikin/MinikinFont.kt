// Translated from frameworks/minikin/include/minikin/MinikinFont.h (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2013 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package minikin

abstract class MinikinFont {
    constructor() { TODO("T1") }

    abstract fun GetHorizontalAdvance(glyph_id: Int, paint: MinikinPaint, fakery: FontFakery): Float

    open fun GetHorizontalAdvances(
        glyph_ids: CharArray,
        count: Int,
        paint: MinikinPaint,
        fakery: FontFakery,
        outAdvances: FloatArray,
    ) { TODO("T1") }

    abstract fun GetBounds(bounds: MinikinRect, glyph_id: Int, paint: MinikinPaint, fakery: FontFakery)

    abstract fun GetFontExtent(extent: MinikinExtent, paint: MinikinPaint, fakery: FontFakery)

    abstract fun GetFontPath(): String

    open fun GetFontData(): ByteArray = TODO("T1")

    open fun GetFontSize(): Int = TODO("T1")

    open fun GetFontIndex(): Int = TODO("T1")

    open fun GetSourceId(): Int = TODO("T1")

    abstract fun GetAxes(): VariationSettings

    open fun createFontWithVariation(arg0: VariationSettings): MinikinFont = TODO("T1")
}
