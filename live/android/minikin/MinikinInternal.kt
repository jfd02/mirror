// Translated from frameworks/minikin/libs/minikin/MinikinInternal.h (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2014 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package minikin

const val MAX_UNICODE_CODE_POINT: Int = 0x10FFFF

const val VS1: Int = 0xFE00

const val VS16: Int = 0xFE0F

const val VS17: Int = 0xE0100

const val VS256: Int = 0xE01EF

const val INVALID_VS_INDEX: Int = 0xFFFF

fun getVsIndex(codePoint: Int): Int = TODO("T1")

fun isVariationSelector(codePoint: Int): Boolean = TODO("T1")

class HbBlob {
    constructor(face: HbFaceUniquePtr, tag: Int) { TODO("T1") }

    constructor(font: HbFontUniquePtr, tag: Int) { TODO("T1") }

    fun `get`(): ByteArray = TODO("T1")

    fun size(): Int = TODO("T1")

    private var mBlob: HbBlobUniquePtr
        get() = TODO("T1")
        set(value) { TODO("T1") }
}

fun <T> sortedArrayFromSet(`set`: MutableSet<T>): Array<T> = TODO("T1")
