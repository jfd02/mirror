// Translated from frameworks/base/core/java/android/util/LongSparseArray.java (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2009 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.util

// Divergence: Compact lists keep keys sorted without Java's tombstone storage.
class LongSparseArray<E>(initialCapacity: Int = 10) {
    private val keys = ArrayList<Long>(initialCapacity)
    private val values = ArrayList<E?>(initialCapacity)

    operator fun get(key: Long): E? = get(key, null)

    fun get(key: Long, valueIfKeyNotFound: E?): E? {
        val index = indexOfKey(key)
        return if (index < 0) valueIfKeyNotFound else values[index]
    }

    fun delete(key: Long) {
        val index = indexOfKey(key)
        if (index >= 0) removeAt(index)
    }

    fun remove(key: Long) = delete(key)

    fun removeAt(index: Int) {
        keys.removeAt(index)
        values.removeAt(index)
    }

    fun removeAtRange(index: Int, size: Int) {
        repeat(minOf(size, keys.size - index).coerceAtLeast(0)) { removeAt(index) }
    }

    fun put(key: Long, value: E?) {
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
    fun keyAt(index: Int): Long = keys[index]
    fun valueAt(index: Int): E? = values[index]

    fun setValueAt(index: Int, value: E?) {
        values[index] = value
    }

    fun indexOfKey(key: Long): Int = keys.binarySearch(key)
    fun indexOfValue(value: E?): Int = values.indexOfFirst { it === value }
    fun indexOfValueByValue(value: E?): Int = values.indexOf(value)

    fun clear() {
        keys.clear()
        values.clear()
    }

    fun append(key: Long, value: E?) {
        if (keys.isNotEmpty() && key <= keys.last()) {
            put(key, value)
        } else {
            keys.add(key)
            values.add(value)
        }
    }
}
