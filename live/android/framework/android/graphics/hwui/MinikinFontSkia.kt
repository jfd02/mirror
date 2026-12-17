// Translated from frameworks/base/libs/hwui/hwui/MinikinSkia.h (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2013 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.graphics.hwui

import minikin.*

open class MinikinFontSkia : MinikinFont {
    constructor(
        typeface: org.jetbrains.skia.Typeface,
        sourceId: Int,
        fontData: ByteArray,
        fontSize: Int,
        filePath: String,
        ttcIndex: Int,
        axes: VariationSettings,
    ) : super() { TODO("T2") }

    override fun GetHorizontalAdvance(glyph_id: Int, paint: MinikinPaint, fakery: FontFakery): Float = TODO("T2")

    override fun GetHorizontalAdvances(
        glyph_ids: CharArray,
        count: Int,
        paint: MinikinPaint,
        fakery: FontFakery,
        outAdvances: FloatArray,
    ) { TODO("T2") }

    override fun GetBounds(
        bounds: MinikinRect,
        glyph_id: Int,
        paint: MinikinPaint,
        fakery: FontFakery,
    ) { TODO("T2") }

    override fun GetFontExtent(extent: MinikinExtent, paint: MinikinPaint, fakery: FontFakery) { TODO("T2") }

    override fun GetFontPath(): String = TODO("T2")

    fun GetSkTypeface(): org.jetbrains.skia.Typeface = TODO("T2")

    fun RefSkTypeface(): org.jetbrains.skia.Typeface = TODO("T2")

    override fun GetFontData(): ByteArray = TODO("T2")

    override fun GetFontSize(): Int = TODO("T2")

    override fun GetFontIndex(): Int = TODO("T2")

    fun getFilePath(): String = TODO("T2")

    override fun GetAxes(): VariationSettings = TODO("T2")

    override fun createFontWithVariation(arg0: VariationSettings): MinikinFont = TODO("T2")

    override fun GetSourceId(): Int = TODO("T2")

    private var mTypeface: org.jetbrains.skia.Typeface
        get() = TODO("T2")
        set(value) { TODO("T2") }

    private var mSourceId: Int
        get() = TODO("T2")
        set(value) { TODO("T2") }

    private val mFontData: ByteArray
        get() = TODO("T2")

    private var mFontSize: Int
        get() = TODO("T2")
        set(value) { TODO("T2") }

    private var mTtcIndex: Int
        get() = TODO("T2")
        set(value) { TODO("T2") }

    private var mAxes: VariationSettings
        get() = TODO("T2")
        set(value) { TODO("T2") }

    private var mFilePath: String
        get() = TODO("T2")
        set(value) { TODO("T2") }

    companion object {
        fun packFontFlags(arg0: org.jetbrains.skia.Font): Int = TODO("T2")

        fun unpackFontFlags(arg0: org.jetbrains.skia.Font, fontFlags: Int) { TODO("T2") }

        fun populateSkFont(arg0: org.jetbrains.skia.Font, font: MinikinFont, fakery: FontFakery) { TODO("T2") }
    }
}
