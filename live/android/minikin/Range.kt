// Translated from frameworks/minikin/include/minikin/Range.h (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2017 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package minikin

class Range {
    constructor(start: Int, end: Int) { TODO("T1") }

    constructor() { TODO("T1") }

    constructor(arg0: Range) { TODO("T1") }

    fun assign(arg0: Range): Range = TODO("T1")

    fun isValid(): Boolean = TODO("T1")

    fun getStart(): Int = TODO("T1")

    fun setStart(start: Int) { TODO("T1") }

    fun getEnd(): Int = TODO("T1")

    fun setEnd(end: Int) { TODO("T1") }

    fun getLength(): Int = TODO("T1")

    fun isEmpty(): Boolean = TODO("T1")

    fun toRangeOffset(globalPos: Int): Int = TODO("T1")

    fun toGlobalOffset(rangePos: Int): Int = TODO("T1")

    fun split(pos: Int): Pair<Range, Range> = TODO("T1")

    fun contains(other: Range): Boolean = TODO("T1")

    fun contains(pos: Int): Boolean = TODO("T1")

    override fun equals(other: Any?): Boolean = TODO("T1")

    fun notEquals(o: Range): Boolean = TODO("T1")

    fun plus(shift: Int): Range = TODO("T1")

    fun minus(shift: Int): Range = TODO("T1")

    class RangeIterator {
        constructor(pos: Int) { TODO("T1") }

        fun notEquals(o: RangeIterator): Boolean = TODO("T1")

        fun value(): Int = TODO("T1")

        fun advance(): RangeIterator = TODO("T1")

        private var mPos: Int
            get() = TODO("T1")
            set(value) { TODO("T1") }
    }

    fun begin(): RangeIterator = TODO("T1")

    fun end(): RangeIterator = TODO("T1")

    private var mStart: Int
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mEnd: Int
        get() = TODO("T1")
        set(value) { TODO("T1") }

    companion object {
        val NOWHERE: Int
            get() = TODO("T1")

        fun invalidRange(): Range = TODO("T1")

        fun intersects(left: Range, right: Range): Boolean = TODO("T1")

        fun intersection(left: Range, right: Range): Range = TODO("T1")

        fun merge(left: Range, right: Range): Range = TODO("T1")
    }
}
