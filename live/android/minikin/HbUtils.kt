// Translated from frameworks/minikin/include/minikin/HbUtils.h (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2018 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package minikin

fun HBFixedToFloat(v: Int): Float = TODO("T1")

fun HBFloatToFixed(v: Float): Int = TODO("T1")

class HbBlobDeleter {
    fun invoke(v: ByteArray) { TODO("T1") }
}

class HbFaceDeleter {
    fun invoke(v: org.jetbrains.skia.Typeface) { TODO("T1") }
}

class HbFontDeleter {
    fun invoke(v: org.jetbrains.skia.Font) { TODO("T1") }
}

class HbBufferDeleter {
    fun invoke(v: org.jetbrains.skia.shaper.Shaper) { TODO("T1") }
}

typealias HbBlobUniquePtr = ByteArray

typealias HbFaceUniquePtr = org.jetbrains.skia.Typeface

typealias HbFontUniquePtr = org.jetbrains.skia.Font

typealias HbBufferUniquePtr = org.jetbrains.skia.shaper.Shaper
