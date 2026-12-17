// Translated from frameworks/minikin/include/minikin/LayoutCore.h (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2018 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package minikin

typealias FontIndexVector = PackedVector<Int>

typealias GlyphIdVector = PackedVector<Int>

typealias PointVector = PackedVector<Point>

typealias ClusterVector = PackedVector<Int>

typealias AdvanceVector = PackedVector<Float>

class LayoutPiece {
    constructor(
        textBuf: U16StringPiece,
        range: Range,
        isRtl: Boolean,
        paint: MinikinPaint,
        startHyphen: StartHyphenEdit,
        endHyphen: EndHyphenEdit,
        context: LayoutContext,
    ) { TODO("T1") }

    fun points(): PointVector = TODO("T1")

    fun advances(): AdvanceVector = TODO("T1")

    fun advance(): Float = TODO("T1")

    fun extent(): MinikinExtent = TODO("T1")

    fun fonts(): MutableList<FakedFont> = TODO("T1")

    fun clusterCount(): Int = TODO("T1")

    fun glyphCount(): Int = TODO("T1")

    fun fontAt(glyphPos: Int): FakedFont = TODO("T1")

    fun glyphIdAt(glyphPos: Int): Int = TODO("T1")

    fun pointAt(glyphPos: Int): Point = TODO("T1")

    fun clusterAt(glyphPos: Int): Int = TODO("T1")

    fun isVerticalText(): Boolean = TODO("T1")

    fun getMemoryUsage(): Int = TODO("T1")

    private var mFontIndices: FontIndexVector
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mGlyphIds: GlyphIdVector
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mPoints: PointVector
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mClusters: ClusterVector
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mAdvances: AdvanceVector
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mAdvance: Float
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mExtent: MinikinExtent
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mClusterCount: Int
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mVerticalText: Boolean
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mFonts: MutableList<FakedFont>
        get() = TODO("T1")
        set(value) { TODO("T1") }

    companion object {
        fun calculateBounds(layout: LayoutPiece, paint: MinikinPaint): MinikinRect = TODO("T1")
    }
}
