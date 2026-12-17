// Translated from frameworks/minikin/include/minikin/SortedPackedVector.h (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2024 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package minikin

class SortedPackedVector<T> {
    constructor() { TODO("T1") }

    constructor(ptr: T, count: Int, sorted: Boolean = false) { TODO("T1") }

    constructor(vec: MutableList<T>, sorted: Boolean = false) { TODO("T1") }

    constructor(`init`: List<T>, sorted: Boolean = false) { TODO("T1") }

    constructor(o: SortedPackedVector<T>) { TODO("T1") }

    fun assign(o: SortedPackedVector<T>): SortedPackedVector<T> = TODO("T1")

    fun size(): Int = TODO("T1")

    fun empty(): Boolean = TODO("T1")

    fun `get`(i: Int): T = TODO("T1")

    fun data(): T = TODO("T1")

    override fun equals(other: Any?): Boolean = TODO("T1")

    fun notEquals(o: SortedPackedVector<T>): Boolean = TODO("T1")

    fun begin(): T = TODO("T1")

    fun end(): T = TODO("T1")

    private fun sort() { TODO("T1") }

    private var mPacked: PackedVector<T>
        get() = TODO("T1")
        set(value) { TODO("T1") }
}
