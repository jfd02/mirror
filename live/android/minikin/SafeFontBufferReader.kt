// Translated from frameworks/minikin/libs/minikin/FontFileParser.cpp (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2021 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package minikin

internal class SafeFontBufferReader {
    constructor(buffer: ByteArray, size: Int) { TODO("T1") }

    fun <T> readBE(): T = TODO("T1")

    fun readU16(): Int = TODO("T1")

    fun readU32(): Int = TODO("T1")

    fun seek(pos: Int) { TODO("T1") }

    fun remaining(): Int = TODO("T1")

    fun error(): Boolean = TODO("T1")

    private val mBuffer: ByteArray
        get() = TODO("T1")

    private var mSize: Int
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mPos: Int
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mError: Boolean
        get() = TODO("T1")
        set(value) { TODO("T1") }
}
