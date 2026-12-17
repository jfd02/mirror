// Translated from frameworks/base/core/java/android/text/AutoGrowArray.java (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2017 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.text

class AutoGrowArray {
    open class ByteArray(initialCapacity: Int) {
        private var mValues = kotlin.ByteArray(initialCapacity)
        private var mSize = 0

        constructor() : this(10)

        open fun resize(newSize: Int) {
            if (newSize > mValues.size) {
                ensureCapacity(newSize - mSize)
            }
            mSize = newSize
        }

        open fun append(value: Byte) {
            ensureCapacity(1)
            mValues[mSize++] = value
        }

        private fun ensureCapacity(count: Int) {
            val requestedSize = mSize + count
            if (requestedSize >= mValues.size) {
                val newValues = kotlin.ByteArray(computeNewCapacity(mSize, requestedSize))
                mValues.copyInto(newValues, endIndex = mSize)
                mValues = newValues
            }
        }

        open fun clear() {
            mSize = 0
        }

        open fun clearWithReleasingLargeArray() {
            clear()
            if (mValues.size > MAX_CAPACITY_TO_BE_KEPT) {
                mValues = kotlin.ByteArray(0)
            }
        }

        open operator fun get(index: Int): Byte = mValues[index]

        open operator fun set(index: Int, value: Byte) {
            mValues[index] = value
        }

        open val size: Int
            get() = mSize

        // The backing array may have a larger capacity than size.
        open val rawArray: kotlin.ByteArray
            get() = mValues
    }

    open class IntArray(initialCapacity: Int) {
        private var mValues = kotlin.IntArray(initialCapacity)
        private var mSize = 0

        constructor() : this(10)

        open fun resize(newSize: Int) {
            if (newSize > mValues.size) {
                ensureCapacity(newSize - mSize)
            }
            mSize = newSize
        }

        open fun append(value: Int) {
            ensureCapacity(1)
            mValues[mSize++] = value
        }

        private fun ensureCapacity(count: Int) {
            val requestedSize = mSize + count
            if (requestedSize >= mValues.size) {
                val newValues = kotlin.IntArray(computeNewCapacity(mSize, requestedSize))
                mValues.copyInto(newValues, endIndex = mSize)
                mValues = newValues
            }
        }

        open fun clear() {
            mSize = 0
        }

        open fun clearWithReleasingLargeArray() {
            clear()
            if (mValues.size > MAX_CAPACITY_TO_BE_KEPT) {
                mValues = kotlin.IntArray(0)
            }
        }

        open operator fun get(index: Int): Int = mValues[index]

        open operator fun set(index: Int, value: Int) {
            mValues[index] = value
        }

        open val size: Int
            get() = mSize

        // The backing array may have a larger capacity than size.
        open val rawArray: kotlin.IntArray
            get() = mValues
    }

    open class FloatArray(initialCapacity: Int) {
        private var mValues = kotlin.FloatArray(initialCapacity)
        private var mSize = 0

        constructor() : this(10)

        open fun resize(newSize: Int) {
            if (newSize > mValues.size) {
                ensureCapacity(newSize - mSize)
            }
            mSize = newSize
        }

        open fun append(value: Float) {
            ensureCapacity(1)
            mValues[mSize++] = value
        }

        private fun ensureCapacity(count: Int) {
            val requestedSize = mSize + count
            if (requestedSize >= mValues.size) {
                val newValues = kotlin.FloatArray(computeNewCapacity(mSize, requestedSize))
                mValues.copyInto(newValues, endIndex = mSize)
                mValues = newValues
            }
        }

        open fun clear() {
            mSize = 0
        }

        open fun clearWithReleasingLargeArray() {
            clear()
            if (mValues.size > MAX_CAPACITY_TO_BE_KEPT) {
                mValues = kotlin.FloatArray(0)
            }
        }

        open operator fun get(index: Int): Float = mValues[index]

        open operator fun set(index: Int, value: Float) {
            mValues[index] = value
        }

        open val size: Int
            get() = mSize

        // The backing array may have a larger capacity than size.
        open val rawArray: kotlin.FloatArray
            get() = mValues
    }

    companion object {
        private const val MIN_CAPACITY_INCREMENT = 12
        private const val MAX_CAPACITY_TO_BE_KEPT = 10000

        private fun computeNewCapacity(currentSize: Int, requested: Int): Int {
            val targetCapacity =
                currentSize +
                    if (currentSize < MIN_CAPACITY_INCREMENT / 2) {
                        MIN_CAPACITY_INCREMENT
                    } else {
                        currentSize shr 1
                    }
            return maxOf(targetCapacity, requested)
        }
    }
}
