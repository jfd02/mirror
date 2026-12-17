// Translated from frameworks/minikin/libs/minikin/StringPiece.h (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2017 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package minikin

class StringPiece {
    constructor() { TODO("T1") }

    constructor(data: ByteArray) { TODO("T1") }

    constructor(data: ByteArray, length: Int) { TODO("T1") }

    constructor(str: String) { TODO("T1") }

    fun data(): ByteArray = TODO("T1")

    fun length(): Int = TODO("T1")

    fun size(): Int = TODO("T1")

    fun empty(): Boolean = TODO("T1")

    fun `get`(i: Int): Byte = TODO("T1")

    fun substr(from: Int, length: Int): StringPiece = TODO("T1")

    fun find(from: Int, c: Byte): Int = TODO("T1")

    override fun toString(): String = TODO("T1")

    private val mData: ByteArray
        get() = TODO("T1")

    private var mLength: Int
        get() = TODO("T1")
        set(value) { TODO("T1") }
}

fun equals(l: StringPiece, r: StringPiece): Boolean = TODO("T1")

fun notEquals(l: StringPiece, r: StringPiece): Boolean = TODO("T1")

fun notEquals(l: StringPiece, s: ByteArray): Boolean = TODO("T1")

class SplitIterator {
    constructor(string: StringPiece, delimiter: Byte) { TODO("T1") }

    fun next(): StringPiece = TODO("T1")

    fun hasNext(): Boolean = TODO("T1")

    private var mStarted: Boolean
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mCurrent: Int
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mString: StringPiece
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mDelimiter: Byte
        get() = TODO("T1")
        set(value) { TODO("T1") }
}
