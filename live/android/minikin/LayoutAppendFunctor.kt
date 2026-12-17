// Translated from frameworks/minikin/libs/minikin/Layout.cpp (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2013 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package minikin

internal class LayoutAppendFunctor {
    constructor(
        layout: Layout,
        advances: FloatArray,
        outOffset: Int,
        wordSpacing: Float,
        bounds: MinikinRect,
    ) { TODO("T1") }

    fun invoke(layoutPiece: LayoutPiece, arg1: MinikinPaint, bounds: MinikinRect) { TODO("T1") }

    fun getTotalAdvance(): Float = TODO("T1")

    fun getClusterCount(): Int = TODO("T1")

    private var mLayout: Layout
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mAdvances: FloatArray
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mTotalAdvance: Float
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private val mOutOffset: Int
        get() = TODO("T1")

    private val mWordSpacing: Float
        get() = TODO("T1")

    private var mClusterCount: Int
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mBounds: MinikinRect
        get() = TODO("T1")
        set(value) { TODO("T1") }
}
