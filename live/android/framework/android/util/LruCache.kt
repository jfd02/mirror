// Translated from frameworks/base/core/java/android/util/LruCache.java (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2011 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.util

// Not ported: Wasm runs the text stack on one thread. Cache access needs no lock.
open class LruCache<K : Any, V : Any>(private var maxSize: Int) {
    private val map = linkedMapOf<K, V>()
    private var size = 0
    private var putCount = 0
    private var createCount = 0
    private var evictionCount = 0
    private var hitCount = 0
    private var missCount = 0

    init {
        require(maxSize > 0) { "maxSize <= 0" }
    }

    fun resize(maxSize: Int) {
        require(maxSize > 0) { "maxSize <= 0" }
        this.maxSize = maxSize
        trimToSize(maxSize)
    }

    operator fun get(key: K): V? {
        val existing = map.remove(key)
        if (existing != null) {
            map[key] = existing
            hitCount++
            return existing
        }
        missCount++

        val created = create(key) ?: return null
        createCount++
        val previous = map.remove(key)
        if (previous != null) {
            map[key] = previous
            entryRemoved(false, key, created, previous)
            return previous
        }
        map[key] = created
        size += safeSizeOf(key, created)
        trimToSize(maxSize)
        return created
    }

    fun put(key: K, value: V): V? {
        putCount++
        size += safeSizeOf(key, value)
        val previous = map.remove(key)
        map[key] = value
        if (previous != null) {
            size -= safeSizeOf(key, previous)
            entryRemoved(false, key, previous, value)
        }
        trimToSize(maxSize)
        return previous
    }

    open fun trimToSize(maxSize: Int) {
        while (true) {
            check(size >= 0 && (map.isNotEmpty() || size == 0)) { "Inconsistent sizeOf results" }
            if (size <= maxSize || map.isEmpty()) return
            val (key, value) = map.entries.first()
            map.remove(key)
            size -= safeSizeOf(key, value)
            evictionCount++
            entryRemoved(true, key, value, null)
        }
    }

    fun remove(key: K): V? {
        val previous = map.remove(key) ?: return null
        size -= safeSizeOf(key, previous)
        entryRemoved(false, key, previous, null)
        return previous
    }

    protected open fun entryRemoved(evicted: Boolean, key: K, oldValue: V, newValue: V?) {}
    protected open fun create(key: K): V? = null
    protected open fun sizeOf(key: K, value: V): Int = 1

    private fun safeSizeOf(key: K, value: V): Int {
        val entrySize = sizeOf(key, value)
        check(entrySize >= 0) { "Negative size: $key=$value" }
        return entrySize
    }

    fun evictAll() = trimToSize(-1)
    fun size(): Int = size
    fun maxSize(): Int = maxSize
    fun hitCount(): Int = hitCount
    fun missCount(): Int = missCount
    fun createCount(): Int = createCount
    fun putCount(): Int = putCount
    fun evictionCount(): Int = evictionCount
    fun snapshot(): Map<K, V> = LinkedHashMap(map)
}
