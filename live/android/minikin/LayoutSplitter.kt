// Translated from frameworks/minikin/libs/minikin/LayoutSplitter.h (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2018 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package minikin

class LayoutSplitter {
    constructor(textBuf: U16StringPiece, range: Range, isRtl: Boolean) { TODO("T1") }

    class iterator {
        override fun equals(other: Any?): Boolean = TODO("T1")

        fun notEquals(o: iterator): Boolean = TODO("T1")

        fun value(): Pair<Range, Range> = TODO("T1")

        fun advance(): iterator = TODO("T1")

        private constructor(parent: LayoutSplitter, pos: Int) { TODO("T1") }

        private val mParent: LayoutSplitter
            get() = TODO("T1")

        private var mPos: Int
            get() = TODO("T1")
            set(value) { TODO("T1") }

        private var mContextRange: Range
            get() = TODO("T1")
            set(value) { TODO("T1") }

        private var mPieceRange: Range
            get() = TODO("T1")
            set(value) { TODO("T1") }
    }

    fun begin(): iterator = TODO("T1")

    fun end(): iterator = TODO("T1")

    private var mTextBuf: U16StringPiece
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mRange: Range
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mIsRtl: Boolean
        get() = TODO("T1")
        set(value) { TODO("T1") }
}
