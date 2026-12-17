// Translated from frameworks/minikin/include/minikin/PackedVector.h (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2024 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package minikin

class PackedVector<T> {
    constructor() { TODO("T1") }

    constructor(ptr: T, size: Int) { TODO("T1") }

    constructor(src: MutableList<T>) { TODO("T1") }

    constructor(`init`: List<T>) { TODO("T1") }

    constructor(o: PackedVector<T>) { TODO("T1") }

    fun assign(o: PackedVector<T>): PackedVector<T> = TODO("T1")

    override fun equals(other: Any?): Boolean = TODO("T1")

    fun notEquals(o: PackedVector<T>): Boolean = TODO("T1")

    fun data(): T = TODO("T1")

    fun `get`(i: Int): T = TODO("T1")

    fun reserve(capacity: Int) { TODO("T1") }

    fun resize(size: Int, value: T) { TODO("T1") }

    fun push_back(x: T) { TODO("T1") }

    fun shrink_to_fit() { TODO("T1") }

    fun clear() { TODO("T1") }

    fun empty(): Boolean = TODO("T1")

    fun size(): Int = TODO("T1")

    fun capacity(): Int = TODO("T1")

    private var mArray: LongArray
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mSize: Int
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mCapacity: Int
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private fun copy(src: T, count: Int) { TODO("T1") }

    private fun move(o: PackedVector<T>) { TODO("T1") }

    private fun isArrayUsed(): Boolean = TODO("T1")

    private fun ensureCapacity(capacity: Int) { TODO("T1") }

    private fun free() { TODO("T1") }

    private fun getPtr(): T = TODO("T1")

    fun begin(): T = TODO("T1")

    fun end(): T = TODO("T1")

    fun back(): T = TODO("T1")

    companion object {
        private val PTR_ARRAY_SIZE: Int
            get() = TODO("T1")

        private val ARRAY_CAPACITY: Int
            get() = TODO("T1")
    }
}
