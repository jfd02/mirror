// Translated from frameworks/minikin/libs/minikin/ScriptUtils.h (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2023 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package minikin

class ScriptText {
    class RunInfo {
        var range: Range
            get() = TODO("T1")
            set(value) { TODO("T1") }

        var script: Int
            get() = TODO("T1")
            set(value) { TODO("T1") }
    }

    constructor(textBuf: U16StringPiece, start: Int, end: Int) { TODO("T1") }

    constructor(textBuf: U16StringPiece) { TODO("T1") }

    class iterator {
        override fun equals(other: Any?): Boolean = TODO("T1")

        fun notEquals(o: iterator): Boolean = TODO("T1")

        fun value(): Pair<Range, Int> = TODO("T1")

        fun advance(): iterator = TODO("T1")

        private constructor(parent: ScriptText, start: Int) { TODO("T1") }

        private val mParent: ScriptText
            get() = TODO("T1")

        private var mStart: Int
            get() = TODO("T1")
            set(value) { TODO("T1") }

        private var mEnd: Int
            get() = TODO("T1")
            set(value) { TODO("T1") }

        private var mScript: Int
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

    companion object {
        private fun getScriptRun(text: U16StringPiece, range: Range, pos: Int): Pair<Int, Int> = TODO("T1")
    }
}
