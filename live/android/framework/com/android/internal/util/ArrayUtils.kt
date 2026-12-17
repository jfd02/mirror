// Translated from frameworks/base/core/java/com/android/internal/util/ArrayUtils.java (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2006 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package com.android.internal.util

import kotlin.reflect.KClass

class ArrayUtils private constructor() {
    companion object {
        // Divergence: Kotlin arrays use their requested size. There is no Dalvik unpadded allocation API.
        fun newUnpaddedByteArray(minLen: Int): ByteArray = ByteArray(minLen)
        fun newUnpaddedBooleanArray(minLen: Int): BooleanArray = BooleanArray(minLen)
        fun newUnpaddedLongArray(minLen: Int): LongArray = LongArray(minLen)
        fun newUnpaddedCharArray(minLen: Int): CharArray = CharArray(minLen)
        fun newUnpaddedFloatArray(minLen: Int): FloatArray = FloatArray(minLen)
        fun newUnpaddedIntArray(minLen: Int): IntArray = IntArray(minLen)
        fun newUnpaddedObjectArray(minLen: Int): Array<Any?> = arrayOfNulls(minLen)
        inline fun <reified T : Any> newUnpaddedArray(minLen: Int): Array<T?> = arrayOfNulls(minLen)
        inline fun <reified T> emptyArray(): Array<T> = kotlin.emptyArray()

        // Divergence: Wasm uses the same element storage for all reference arrays.
        @Suppress("UNCHECKED_CAST")
        fun <T : Any> newUnpaddedArray(kind: KClass<T>, minLen: Int): Array<T?> =
            arrayOfNulls<Any?>(minLen) as Array<T?>

        @Suppress("UNCHECKED_CAST")
        fun <T : Any> emptyArray(kind: KClass<T>): Array<T> =
            newUnpaddedArray(kind, 0) as Array<T>

        @Suppress("UNCHECKED_CAST")
        fun <T : Any> appendElement(
            kind: KClass<T>, array: Array<T>?, element: T, allowDuplicates: Boolean = false,
        ): Array<T> {
            if (!allowDuplicates && array?.contains(element) == true) return array
            val end = array?.size ?: 0
            val result = newUnpaddedArray(kind, end + 1)
            array?.copyInto(result)
            result[end] = element
            return result as Array<T>
        }

        @Suppress("UNCHECKED_CAST")
        fun <T : Any> removeElement(kind: KClass<T>, array: Array<T>?, element: T): Array<T>? {
            if (array == null) return null
            val index = array.indexOf(element)
            if (index < 0) return array
            if (array.size == 1) return null
            val result = newUnpaddedArray(kind, array.size - 1)
            array.copyInto(result, endIndex = index)
            array.copyInto(result, destinationOffset = index, startIndex = index + 1)
            return result as Array<T>
        }

        @Suppress("UNCHECKED_CAST")
        fun <T : Any> concat(kind: KClass<T>, vararg arrays: Array<out T>?): Array<T> {
            val result = newUnpaddedArray(kind, arrays.sumOf { it?.size ?: 0 })
            var position = 0
            for (array in arrays) {
                if (array == null) continue
                array.copyInto(result, position)
                position += array.size
            }
            return result as Array<T>
        }


        fun <T> containsAll(array: Array<out T>?, check: Array<out T>?): Boolean =
            check == null || check.all { array?.contains(it) == true }

        inline fun <reified T> appendElement(array: Array<T>?, element: T, allowDuplicates: Boolean = false): Array<T> {
            if (array == null) return arrayOf(element)
            if (!allowDuplicates && element in array) return array
            return array + element
        }

        inline fun <reified T> removeElement(array: Array<T>?, element: T): Array<T>? {
            if (array == null) return null
            val index = array.indexOf(element)
            if (index < 0) return array
            if (array.size == 1) return null
            return Array(array.size - 1) { array[if (it < index) it else it + 1] }
        }

        inline fun <reified T> concat(vararg arrays: Array<out T>?): Array<T> =
            arrays.filterNotNull().flatMap { it.asList() }.toTypedArray()

        fun <T> filter(
            items: Array<T>?, arrayConstructor: (Int) -> Array<T>, predicate: (T) -> Boolean,
        ): Array<T>? {
            if (items.isNullOrEmpty()) return items
            val matches = BooleanArray(items.size)
            var count = 0
            for (index in items.indices) {
                matches[index] = predicate(items[index])
                if (matches[index]) count++
            }
            if (count == items.size) return items
            val result = arrayConstructor(count)
            var next = 0
            for (index in items.indices) {
                if (matches[index]) result[next++] = items[index]
            }
            return result
        }

        inline fun <reified T> filter(array: Array<T>, predicate: (T) -> Boolean): Array<T> {
            val filtered = array.filter(predicate)
            return if (filtered.size == array.size) array else filtered.toTypedArray()
        }
    }
}
