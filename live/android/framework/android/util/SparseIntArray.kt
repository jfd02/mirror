// Translated from frameworks/base/core/java/android/util/SparseIntArray.java (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2006 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.util

// Divergence: Compact lists keep keys sorted without Java's tombstone storage.
class SparseIntArray(initialCapacity: Int = 10) {
    private val keys = ArrayList<Int>(initialCapacity)
    private val values = ArrayList<Int>(initialCapacity)

    operator fun get(key: Int): Int = get(key, 0)

    fun get(key: Int, valueIfKeyNotFound: Int): Int {
        val index = indexOfKey(key)
        return if (index < 0) valueIfKeyNotFound else values[index]
    }

    fun delete(key: Int) {
        val index = indexOfKey(key)
        if (index >= 0) removeAt(index)
    }

    fun remove(key: Int) = delete(key)

    fun removeAt(index: Int) {
        keys.removeAt(index)
        values.removeAt(index)
    }

    fun removeAtRange(index: Int, size: Int) {
        repeat(minOf(size, keys.size - index).coerceAtLeast(0)) { removeAt(index) }
    }

    fun put(key: Int, value: Int) {
        val index = indexOfKey(key)
        if (index >= 0) {
            values[index] = value
        } else {
            val insertion = index.inv()
            keys.add(insertion, key)
            values.add(insertion, value)
        }
    }

    fun size(): Int = keys.size
    fun keyAt(index: Int): Int = keys[index]
    fun valueAt(index: Int): Int = values[index]

    fun setValueAt(index: Int, value: Int) {
        values[index] = value
    }

    fun indexOfKey(key: Int): Int = keys.binarySearch(key)
    fun indexOfValue(value: Int): Int = values.indexOf(value)

    fun clear() {
        keys.clear()
        values.clear()
    }

    fun append(key: Int, value: Int) {
        if (keys.isNotEmpty() && key <= keys.last()) {
            put(key, value)
        } else {
            keys.add(key)
            values.add(value)
        }
    }
}
