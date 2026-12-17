// Translated from frameworks/minikin/include/minikin/SparseBitSet.h (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2012 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package minikin

class SparseBitSet {
    constructor() { TODO("T1") }

    constructor(ranges: IntArray, nRanges: Int) { TODO("T1") }

    constructor(reader: BufferReader) { TODO("T1") }

    constructor(arg0: SparseBitSet) { TODO("T1") }

    fun assign(arg0: SparseBitSet): SparseBitSet = TODO("T1")

    fun writeTo(writer: BufferWriter) { TODO("T1") }

    fun `get`(ch: Int): Boolean = TODO("T1")

    fun length(): Int = TODO("T1")

    fun empty(): Boolean = TODO("T1")

    fun nextSetBit(fromIndex: Int): Int = TODO("T1")

    private fun initFromRanges(ranges: IntArray, nRanges: Int) { TODO("T1") }

    private fun initFromBuffer(reader: BufferReader) { TODO("T1") }

    private class MappableData {
        var mMaxVal: Int
            get() = TODO("T1")
            set(value) { TODO("T1") }

        var mIndicesCount: Int
            get() = TODO("T1")
            set(value) { TODO("T1") }

        var mBitmapsCount: Int
            get() = TODO("T1")
            set(value) { TODO("T1") }

        var mZeroPageIndex: Int
            get() = TODO("T1")
            set(value) { TODO("T1") }

        var mIsMapped: Int
            get() = TODO("T1")
            set(value) { TODO("T1") }

        var mArray: IntArray
            get() = TODO("T1")
            set(value) { TODO("T1") }

        fun bitmaps(): Int = TODO("T1")

        fun indices(): CharArray = TODO("T1")

        fun size(): Int = TODO("T1")

        companion object {
            fun calcSize(indicesCount: Int, bitmapsCount: Int): Int = TODO("T1")

            fun allocate(indicesCount: Int, bitmapsCount: Int): MappableData = TODO("T1")
        }
    }

    private class MappableDataDeleter {
        fun invoke(data: MappableData) { TODO("T1") }
    }

    private var mData: MappableData
        get() = TODO("T1")
        set(value) { TODO("T1") }

    companion object {
        val kNotFound: Int
            get() = TODO("T1")

        private const val kMaximumCapacity: Int = 0xFFFFFF

        private const val kLogValuesPerPage: Int = 8

        private const val kPageMask: Int = (1 shl kLogValuesPerPage) - 1

        private const val kLogBytesPerEl: Int = 2

        private const val kLogBitsPerEl: Int = kLogBytesPerEl + 3

        private const val kElMask: Int = (1 shl kLogBitsPerEl) - 1

        private val kElAllOnes: Int
            get() = TODO("T1")

        private val kElFirst: Int
            get() = TODO("T1")

        private const val noZeroPage: Int = 0xFFFF

        private fun calcNumPages(ranges: IntArray, nRanges: Int): Int = TODO("T1")

        private fun CountLeadingZeros(x: Int): Int = TODO("T1")
    }
}
