// Translated from frameworks/base/core/java/android/util/Pools.java (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2009 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.util

class Pools private constructor() {
    interface Pool<T : Any> {
        fun acquire(): T?
        fun release(instance: T): Boolean
    }

    open class SimplePool<T : Any>(maxPoolSize: Int) : Pool<T> {
        private val pool: Array<Any?>
        private var poolSize = 0

        init {
            require(maxPoolSize > 0) { "The max pool size must be > 0" }
            pool = arrayOfNulls(maxPoolSize)
        }

        @Suppress("UNCHECKED_CAST")
        override fun acquire(): T? {
            if (poolSize == 0) return null
            val index = --poolSize
            val instance = pool[index] as T
            pool[index] = null
            return instance
        }

        override fun release(instance: T): Boolean {
            for (index in 0 until poolSize) {
                if (pool[index] === instance) throw IllegalStateException("Already in the pool!")
            }
            if (poolSize == pool.size) return false
            pool[poolSize++] = instance
            return true
        }
    }

    // Not ported: Wasm runs the text stack on one thread. The pool needs no lock.
    class SynchronizedPool<T : Any>(maxPoolSize: Int) : SimplePool<T>(maxPoolSize)
}
