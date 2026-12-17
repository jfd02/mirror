// Translated from frameworks/minikin/include/minikin/Buffer.h (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2020 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package minikin

open class BufferReader {
    constructor(buffer: ByteArray) { TODO("T1") }

    constructor(buffer: ByteArray, pos: Int) { TODO("T1") }

    fun <T> read(alignment: Int? = null): T = TODO("T1")

    fun <T> map(size: Int, alignment: Int? = null): T = TODO("T1")

    fun <T> skip(alignment: Int? = null) { TODO("T1") }

    fun <T> readArray(alignment: Int? = null): Pair<Array<T>, Int> = TODO("T1")

    fun <T> skipArray(alignment: Int? = null) { TODO("T1") }

    fun readString(): String = TODO("T1")

    fun skipString() { TODO("T1") }

    fun current(): ByteArray = TODO("T1")

    private val mCurrent: ByteArray
        get() = TODO("T1")

    companion object {
        const val kMaxAlignment: Int = 8

        fun align(p: ByteArray, alignment: Int): ByteArray = TODO("T1")
    }
}

class BufferWriter {
    constructor(buffer: ByteArray) { TODO("T1") }

    constructor(buffer: ByteArray, pos: Int) { TODO("T1") }

    constructor(arg0: BufferWriter) { TODO("T1") }

    fun assign(arg0: BufferWriter): BufferWriter = TODO("T1")

    fun <T> write(data: T, alignment: Int? = null) { TODO("T1") }

    fun <T> reserve(size: Int, alignment: Int? = null): T = TODO("T1")

    fun <T> writeArray(data: Array<T>, size: Int, alignment: Int? = null) { TODO("T1") }

    fun writeString(string: String) { TODO("T1") }

    fun size(): Int = TODO("T1")

    private var mData: ByteArray
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mPos: Int
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private fun align(pos: Int, alignment: Int): Int = TODO("T1")
}
