// Translated from frameworks/minikin/include/minikin/LayoutPieces.h (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2018 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package minikin

open class LayoutPieces {
    class Key {
        constructor(range: Range, hyphenEdit: HyphenEdit, dir: Boolean, paintId: Int) { TODO("T1") }

        var range: Range
            get() = TODO("T1")
            set(value) { TODO("T1") }

        var hyphenEdit: HyphenEdit
            get() = TODO("T1")
            set(value) { TODO("T1") }

        var dir: Boolean
            get() = TODO("T1")
            set(value) { TODO("T1") }

        var paintId: Int
            get() = TODO("T1")
            set(value) { TODO("T1") }

        var hash: Int
            get() = TODO("T1")
            set(value) { TODO("T1") }

        fun calcHash(): Int = TODO("T1")

        override fun equals(other: Any?): Boolean = TODO("T1")

        fun getMemoryUsage(): Int = TODO("T1")
    }

    class KeyHasher {
        fun invoke(key: Key): Int = TODO("T1")
    }

    class PaintHasher {
        fun invoke(paint: MinikinPaint): Int = TODO("T1")
    }

    constructor() { TODO("T1") }

    var nextPaintId: Int
        get() = TODO("T1")
        set(value) { TODO("T1") }

    var paintMap: MutableMap<MinikinPaint, Int>
        get() = TODO("T1")
        set(value) { TODO("T1") }

    var offsetMap: MutableMap<Key, LayoutSlot>
        get() = TODO("T1")
        set(value) { TODO("T1") }

    fun insert(
        range: Range,
        edit: HyphenEdit,
        layout: LayoutPiece,
        dir: Boolean,
        paint: MinikinPaint,
        rect: MinikinRect,
    ) { TODO("T1") }

    fun <F> getOrCreate(
        textBuf: U16StringPiece,
        range: Range,
        context: Range,
        paint: MinikinPaint,
        dir: Boolean,
        startEdit: StartHyphenEdit,
        endEdit: EndHyphenEdit,
        paintId: Int,
        boundsCalculation: Boolean,
        ctx: LayoutContext,
        f: F,
    ) { TODO("T1") }

    fun findPaintId(paint: MinikinPaint): Int = TODO("T1")

    fun getMemoryUsage(): Int = TODO("T1")

    companion object {
        const val kNoPaintId: Int = -1
    }
}
