// Translated from frameworks/minikin/libs/minikin/BidiUtils.h (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2018 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package minikin

class UBiDiDeleter {
    fun invoke(v: org.jetbrains.skia.shaper.IcuBidiRunIterator) { TODO("T1") }
}

typealias UBiDiUniquePtr = org.jetbrains.skia.shaper.IcuBidiRunIterator

class BidiText {
    class RunInfo {
        var runOffset: Int
            get() = TODO("T1")
            set(value) { TODO("T1") }

        var runCount: Int
            get() = TODO("T1")
            set(value) { TODO("T1") }

        var range: Range
            get() = TODO("T1")
            set(value) { TODO("T1") }

        var isRtl: Boolean
            get() = TODO("T1")
            set(value) { TODO("T1") }
    }

    constructor(textBuf: U16StringPiece, range: Range, bidiFlags: Bidi) { TODO("T1") }

    fun getRunInfoAt(runOffset: Int): RunInfo = TODO("T1")

    class iterator {
        override fun equals(other: Any?): Boolean = TODO("T1")

        fun notEquals(o: iterator): Boolean = TODO("T1")

        fun value(): RunInfo = TODO("T1")

        fun advance(): iterator = TODO("T1")

        private constructor(parent: BidiText, runOffset: Int) { TODO("T1") }

        private val mParent: BidiText
            get() = TODO("T1")

        private var mRunOffset: Int
            get() = TODO("T1")
            set(value) { TODO("T1") }
    }

    fun begin(): iterator = TODO("T1")

    fun end(): iterator = TODO("T1")

    fun getRunCount(): Int = TODO("T1")

    private var mBidi: UBiDiUniquePtr
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private val mRange: Range
        get() = TODO("T1")

    private var mIsRtl: Boolean
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mRunCount: Int
        get() = TODO("T1")
        set(value) { TODO("T1") }
}
