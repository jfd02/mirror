// Translated from frameworks/base/core/java/android/util/SparseArray.java (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2006 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.util

// Divergence: Compact lists keep keys sorted without Java's tombstone storage.
class SparseArray<E>(initialCapacity: Int = 10) {
    private val keys = ArrayList<Int>(initialCapacity)
    private val values = ArrayList<E?>(initialCapacity)

    operator fun get(key: Int): E? = get(key, null)

    fun get(key: Int, valueIfKeyNotFound: E?): E? {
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

    fun put(key: Int, value: E?) {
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
    fun valueAt(index: Int): E? = values[index]

    fun setValueAt(index: Int, value: E?) {
        values[index] = value
    }

    fun indexOfKey(key: Int): Int = keys.binarySearch(key)
    fun indexOfValue(value: E?): Int = values.indexOfFirst { it === value }
    fun indexOfValueByValue(value: E?): Int = values.indexOf(value)

    fun clear() {
        keys.clear()
        values.clear()
    }

    fun append(key: Int, value: E?) {
        if (keys.isNotEmpty() && key <= keys.last()) {
            put(key, value)
        } else {
            keys.add(key)
            values.add(value)
        }
    }
}
