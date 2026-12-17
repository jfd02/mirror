// Translated from frameworks/minikin/include/minikin/Hasher.h (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2018 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package minikin

class Hasher {
    constructor() { TODO("T1") }

    fun update(data: Int): Int = TODO("T1")

    fun update(data: Long): Hasher = TODO("T1")

    fun update(data: Float): Hasher = TODO("T1")

    fun update(features: MutableList<FontFeature>): Hasher = TODO("T1")

    fun update(feature: FontFeature): Hasher = TODO("T1")

    fun update(vars: VariationSettings): Hasher = TODO("T1")

    fun <V> updatePackedVector(vec: V): Hasher = TODO("T1")

    fun updateShorts(data: CharArray, length: Int): Hasher = TODO("T1")

    fun updateString(str: String): Hasher = TODO("T1")

    fun update(`var`: FontVariation): Hasher = TODO("T1")

    fun <T, ARRAYSIZE> update(vec: SortedPackedVector<T>): Hasher = TODO("T1")

    fun hash(): Int = TODO("T1")

    private var mHash: Int
        get() = TODO("T1")
        set(value) { TODO("T1") }
}
