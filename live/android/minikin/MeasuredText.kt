// Translated from frameworks/minikin/include/minikin/MeasuredText.h (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2017 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package minikin

class LineMetrics {
    constructor() { TODO("T1") }

    constructor(extent: MinikinExtent, bounds: MinikinRect, advance: Float) { TODO("T1") }

    fun append(metrics: LineMetrics) { TODO("T1") }

    fun append(nextExtent: MinikinExtent, nextBounds: MinikinRect, nextAdvance: Float) { TODO("T1") }

    var extent: MinikinExtent
        get() = TODO("T1")
        set(value) { TODO("T1") }

    var bounds: MinikinRect
        get() = TODO("T1")
        set(value) { TODO("T1") }

    var advance: Float
        get() = TODO("T1")
        set(value) { TODO("T1") }
}

abstract class Run {
    constructor(range: Range) { TODO("T1") }

    abstract fun isRtl(): Boolean

    abstract fun canBreak(): Boolean

    abstract fun canHyphenate(): Boolean

    abstract fun lineBreakStyle(): LineBreakStyle

    abstract fun lineBreakWordStyle(): LineBreakWordStyle

    abstract fun getLocaleListId(): Int

    abstract fun getMetrics(
        text: U16StringPiece,
        advances: MutableList<Float>,
        flags: MutableList<Int>,
        precomputed: LayoutPieces,
        boundsCalculation: Boolean,
        outPieces: LayoutPieces,
    )

    abstract fun getBounds(text: U16StringPiece, range: Range, pieces: LayoutPieces): Pair<Float, MinikinRect>

    abstract fun getExtent(text: U16StringPiece, range: Range, pieces: LayoutPieces): MinikinExtent

    abstract fun getLineMetrics(text: U16StringPiece, range: Range, pieces: LayoutPieces): LineMetrics

    abstract fun appendLayout(
        text: U16StringPiece,
        range: Range,
        contextRange: Range,
        pieces: LayoutPieces,
        paint: MinikinPaint,
        outOrigin: Int,
        startHyphen: StartHyphenEdit,
        endHyphen: EndHyphenEdit,
        outLayout: Layout,
    )

    abstract fun measureText(text: U16StringPiece): Float

    open fun getPaint(): MinikinPaint = TODO("T1")

    open fun measureHyphenPiece(
        arg0: U16StringPiece,
        arg1: Range,
        arg2: StartHyphenEdit,
        arg3: EndHyphenEdit,
        arg4: LayoutPieces,
        arg5: LayoutContext,
    ): Float = TODO("T1")

    fun getRange(): Range = TODO("T1")

    fun getLetterSpacingInPx(): Float = TODO("T1")

    protected val mRange: Range
        get() = TODO("T1")
}

class StyleRun : Run {
    constructor(
        range: Range,
        paint: MinikinPaint,
        lineBreakStyle: Int,
        lineBreakWordStyle: Int,
        hyphenation: Boolean,
        isRtl: Boolean,
    ) : super(range) { TODO("T1") }

    override fun canBreak(): Boolean = TODO("T1")

    override fun lineBreakStyle(): LineBreakStyle = TODO("T1")

    override fun lineBreakWordStyle(): LineBreakWordStyle = TODO("T1")

    override fun canHyphenate(): Boolean = TODO("T1")

    override fun getLocaleListId(): Int = TODO("T1")

    override fun isRtl(): Boolean = TODO("T1")

    override fun getMetrics(
        text: U16StringPiece,
        advances: MutableList<Float>,
        flags: MutableList<Int>,
        precomputed: LayoutPieces,
        boundsCalculation: Boolean,
        outPieces: LayoutPieces,
    ) { TODO("T1") }

    override fun getBounds(
        text: U16StringPiece,
        range: Range,
        pieces: LayoutPieces,
    ): Pair<Float, MinikinRect> = TODO("T1")

    override fun getExtent(text: U16StringPiece, range: Range, pieces: LayoutPieces): MinikinExtent = TODO("T1")

    override fun getLineMetrics(text: U16StringPiece, range: Range, pieces: LayoutPieces): LineMetrics = TODO("T1")

    override fun appendLayout(
        text: U16StringPiece,
        range: Range,
        contextRange: Range,
        pieces: LayoutPieces,
        paint: MinikinPaint,
        outOrigin: Int,
        startHyphen: StartHyphenEdit,
        endHyphen: EndHyphenEdit,
        outLayout: Layout,
    ) { TODO("T1") }

    override fun getPaint(): MinikinPaint = TODO("T1")

    override fun measureHyphenPiece(
        text: U16StringPiece,
        range: Range,
        startHyphen: StartHyphenEdit,
        endHyphen: EndHyphenEdit,
        pieces: LayoutPieces,
        ctx: LayoutContext,
    ): Float = TODO("T1")

    override fun measureText(text: U16StringPiece): Float = TODO("T1")

    private var mPaint: MinikinPaint
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mLineBreakStyle: Int
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mLineBreakWordStyle: Int
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private val mHyphenation: Boolean
        get() = TODO("T1")

    private val mIsRtl: Boolean
        get() = TODO("T1")
}

class ReplacementRun : Run {
    constructor(range: Range, width: Float, localeListId: Int) : super(range) { TODO("T1") }

    override fun isRtl(): Boolean = TODO("T1")

    override fun canBreak(): Boolean = TODO("T1")

    override fun canHyphenate(): Boolean = TODO("T1")

    override fun lineBreakStyle(): LineBreakStyle = TODO("T1")

    override fun lineBreakWordStyle(): LineBreakWordStyle = TODO("T1")

    override fun getLocaleListId(): Int = TODO("T1")

    override fun getMetrics(
        arg0: U16StringPiece,
        advances: MutableList<Float>,
        arg2: MutableList<Int>,
        arg3: LayoutPieces,
        arg4: Boolean,
        arg5: LayoutPieces,
    ) { TODO("T1") }

    override fun getBounds(
        arg0: U16StringPiece,
        arg1: Range,
        arg2: LayoutPieces,
    ): Pair<Float, MinikinRect> = TODO("T1")

    override fun getExtent(arg0: U16StringPiece, arg1: Range, arg2: LayoutPieces): MinikinExtent = TODO("T1")

    override fun getLineMetrics(arg0: U16StringPiece, arg1: Range, arg2: LayoutPieces): LineMetrics = TODO("T1")

    override fun appendLayout(
        arg0: U16StringPiece,
        arg1: Range,
        arg2: Range,
        arg3: LayoutPieces,
        arg4: MinikinPaint,
        arg5: Int,
        arg6: StartHyphenEdit,
        arg7: EndHyphenEdit,
        arg8: Layout,
    ) { TODO("T1") }

    override fun measureText(arg0: U16StringPiece): Float = TODO("T1")

    private val mWidth: Float
        get() = TODO("T1")

    private val mLocaleListId: Int
        get() = TODO("T1")
}

class HyphenBreak {
    var offset: Int
        get() = TODO("T1")
        set(value) { TODO("T1") }

    var type: HyphenationType
        get() = TODO("T1")
        set(value) { TODO("T1") }

    var first: Float
        get() = TODO("T1")
        set(value) { TODO("T1") }

    var second: Float
        get() = TODO("T1")
        set(value) { TODO("T1") }

    constructor(offset: Int, type: HyphenationType, first: Float, second: Float) { TODO("T1") }
}

class MeasuredText {
    var widths: MutableList<Float>
        get() = TODO("T1")
        set(value) { TODO("T1") }

    var hyphenBreaks: MutableList<HyphenBreak>
        get() = TODO("T1")
        set(value) { TODO("T1") }

    var runs: MutableList<Run>
        get() = TODO("T1")
        set(value) { TODO("T1") }

    var flags: MutableList<Int>
        get() = TODO("T1")
        set(value) { TODO("T1") }

    var layoutPieces: LayoutPieces
        get() = TODO("T1")
        set(value) { TODO("T1") }

    fun hasOverhang(range: Range): Boolean = TODO("T1")

    fun getMemoryUsage(): Int = TODO("T1")

    fun buildLayout(
        textBuf: U16StringPiece,
        range: Range,
        contextRange: Range,
        paint: MinikinPaint,
        startHyphen: StartHyphenEdit,
        endHyphen: EndHyphenEdit,
    ): Layout = TODO("T1")

    fun getBounds(textBuf: U16StringPiece, range: Range): MinikinRect = TODO("T1")

    fun getExtent(textBuf: U16StringPiece, range: Range): MinikinExtent = TODO("T1")

    fun getLineMetrics(textBuf: U16StringPiece, range: Range): LineMetrics = TODO("T1")

    constructor(arg0: MeasuredText) { TODO("T1") }

    fun assign(arg0: MeasuredText): MeasuredText = TODO("T1")

    private fun measure(
        textBuf: U16StringPiece,
        computeHyphenation: Boolean,
        computeLayout: Boolean,
        computeBounds: Boolean,
        ignoreHyphenKerning: Boolean,
        hint: MeasuredText,
    ) { TODO("T1") }

    private constructor(
        textBuf: U16StringPiece,
        runs: MutableList<Run>,
        computeHyphenation: Boolean,
        computeLayout: Boolean,
        computeBounds: Boolean,
        ignoreHyphenKerning: Boolean,
        hint: MeasuredText,
    ) { TODO("T1") }

    companion object {
        const val MAY_OVERHANG_BIT: Int = 0b0000_0001
    }
}

class MeasuredTextBuilder {
    constructor() { TODO("T1") }

    fun addStyleRun(
        start: Int,
        end: Int,
        paint: MinikinPaint,
        lineBreakStyle: Int,
        lineBreakWordStyle: Int,
        hyphenation: Boolean,
        isRtl: Boolean,
    ) { TODO("T1") }

    fun addReplacementRun(start: Int, end: Int, width: Float, localeListId: Int) { TODO("T1") }

    fun <T, Args> addCustomRun(arg0: Args) { TODO("T1") }

    fun build(
        textBuf: U16StringPiece,
        computeHyphenation: Boolean,
        computeLayout: Boolean,
        ignoreHyphenKerning: Boolean,
        hint: MeasuredText,
    ): MeasuredText = TODO("T1")

    fun build(
        textBuf: U16StringPiece,
        computeHyphenation: Boolean,
        computeLayout: Boolean,
        computeBounds: Boolean,
        ignoreHyphenKerning: Boolean,
        hint: MeasuredText,
    ): MeasuredText = TODO("T1")

    private var mRuns: MutableList<Run>
        get() = TODO("T1")
        set(value) { TODO("T1") }
}
