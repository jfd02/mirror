// Translated from frameworks/minikin/include/minikin/Layout.h (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2013 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package minikin

class LayoutGlyph {
    constructor(font: FakedFont, glyph_id: Int, cluster: Int, x: Float, y: Float) { TODO("T1") }

    var font: FakedFont
        get() = TODO("T1")
        set(value) { TODO("T1") }

    var glyph_id: Int
        get() = TODO("T1")
        set(value) { TODO("T1") }

    var cluster: Int
        get() = TODO("T1")
        set(value) { TODO("T1") }

    var x: Float
        get() = TODO("T1")
        set(value) { TODO("T1") }

    var y: Float
        get() = TODO("T1")
        set(value) { TODO("T1") }
}

enum class Bidi(val value: Int) {
    LTR(0),
    RTL(1),
    DEFAULT_LTR(2),
    DEFAULT_RTL(3),
    FORCE_LTR(4),
    FORCE_RTL(5),
}

fun isRtl(bidi: Bidi): Boolean = TODO("T1")

fun isOverride(bidi: Bidi): Boolean = TODO("T1")

enum class RunFlag(val value: Int) {
    NONE(0),
    LEFT_EDGE(1),
    RIGHT_EDGE(2),
    WHOLE_LINE(3),
}

class Layout {
    constructor(
        str: U16StringPiece,
        range: Range,
        bidiFlags: Bidi,
        paint: MinikinPaint,
        startHyphen: StartHyphenEdit,
        endHyphen: EndHyphenEdit,
        runFlag: Int,
    ) { TODO("T1") }

    constructor(
        str: U16StringPiece,
        range: Range,
        bidiFlags: Bidi,
        paint: MinikinPaint,
        startHyphen: StartHyphenEdit,
        endHyphen: EndHyphenEdit,
    ) { TODO("T1") }

    constructor(count: Int) { TODO("T1") }

    fun advances(): MutableList<Float> = TODO("T1")

    fun nGlyphs(): Int = TODO("T1")

    fun getFont(i: Int): Font = TODO("T1")

    fun getFontRef(i: Int): Font = TODO("T1")

    fun getFakery(i: Int): FontFakery = TODO("T1")

    fun typeface(i: Int): MinikinFont = TODO("T1")

    fun getGlyphId(i: Int): Int = TODO("T1")

    fun getX(i: Int): Float = TODO("T1")

    fun getY(i: Int): Float = TODO("T1")

    fun getAdvance(): Float = TODO("T1")

    fun getCharAdvance(i: Int): Float = TODO("T1")

    fun getAdvances(): MutableList<Float> = TODO("T1")

    fun getFontRunCount(): Int = TODO("T1")

    fun getFontRunStart(i: Int): Int = TODO("T1")

    fun getFontRunEnd(i: Int): Int = TODO("T1")

    fun getFontRunFont(i: Int): FakedFont = TODO("T1")

    fun appendLayout(src: LayoutPiece, start: Int, extraAdvance: Float) { TODO("T1") }

    override fun toString(): String = TODO("T1")

    private fun doLayout(
        str: U16StringPiece,
        range: Range,
        bidiFlags: Bidi,
        paint: MinikinPaint,
        startHyphen: StartHyphenEdit,
        endHyphen: EndHyphenEdit,
        runFlag: RunFlag,
    ) { TODO("T1") }

    private fun doLayoutRun(
        buf: CharArray,
        start: Int,
        count: Int,
        bufSize: Int,
        isRtl: Boolean,
        paint: MinikinPaint,
        startHyphen: StartHyphenEdit,
        endHyphen: EndHyphenEdit,
        bounds: MinikinRect,
        clusterCount: IntArray,
    ) { TODO("T1") }

    private var mFonts: MutableList<FakedFont>
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mEnds: MutableList<Int>
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mGlyphs: MutableList<LayoutGlyph>
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mAdvances: MutableList<Float>
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mAdvance: Float
        get() = TODO("T1")
        set(value) { TODO("T1") }

    companion object {
        fun measureText(
            str: U16StringPiece,
            range: Range,
            bidiFlags: Bidi,
            paint: MinikinPaint,
            startHyphen: StartHyphenEdit,
            endHyphen: EndHyphenEdit,
            advances: FloatArray?,
        ): Float = TODO("T1")

        fun measureText(
            str: U16StringPiece,
            range: Range,
            bidiFlags: Bidi,
            paint: MinikinPaint,
            startHyphen: StartHyphenEdit,
            endHyphen: EndHyphenEdit,
            advances: FloatArray?,
            bounds: MinikinRect?,
            clusterCount: IntArray?,
        ): Float = TODO("T1")

        fun measureText(
            str: U16StringPiece,
            range: Range,
            bidiFlags: Bidi,
            paint: MinikinPaint,
            startHyphen: StartHyphenEdit,
            endHyphen: EndHyphenEdit,
            advances: FloatArray?,
            bounds: MinikinRect?,
            clusterCount: IntArray?,
            runFlag: RunFlag,
        ): Float = TODO("T1")

        fun purgeCaches() { TODO("T1") }

        fun dumpMinikinStats(fd: Int) { TODO("T1") }

        private fun doLayoutRunCached(
            textBuf: U16StringPiece,
            range: Range,
            isRtl: Boolean,
            paint: MinikinPaint,
            dstStart: Int,
            startHyphen: StartHyphenEdit,
            endHyphen: EndHyphenEdit,
            layout: Layout,
            advances: FloatArray,
            bounds: MinikinRect,
            clusterCount: IntArray,
            layoutContext: LayoutContext,
        ): Float = TODO("T1")

        private fun doLayoutWord(
            buf: CharArray,
            start: Int,
            count: Int,
            bufSize: Int,
            isRtl: Boolean,
            paint: MinikinPaint,
            bufStart: Int,
            startHyphen: StartHyphenEdit,
            endHyphen: EndHyphenEdit,
            layout: Layout,
            advances: FloatArray,
            bounds: MinikinRect,
            clusterCount: IntArray,
            layoutContext: LayoutContext,
        ): Float = TODO("T1")
    }
}
