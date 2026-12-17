// Translated from frameworks/base/core/java/android/text/Spanned.java (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2006 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.text

import kotlin.reflect.KClass

interface Spanned : CharSequence {
    fun <T : Any> getSpans(start: Int, end: Int, type: KClass<T>): Array<T>

    fun getSpanStart(tag: Any): Int

    fun getSpanEnd(tag: Any): Int

    fun getSpanFlags(tag: Any): Int

    fun nextSpanTransition(start: Int, limit: Int, type: KClass<*>?): Int

    companion object {
        const val SPAN_POINT_MARK_MASK: Int = 51

        const val SPAN_MARK_MARK: Int = 17

        const val SPAN_MARK_POINT: Int = 18

        const val SPAN_POINT_MARK: Int = 33

        const val SPAN_POINT_POINT: Int = 34

        const val SPAN_PARAGRAPH: Int = 51

        const val SPAN_INCLUSIVE_EXCLUSIVE: Int = SPAN_MARK_MARK

        const val SPAN_INCLUSIVE_INCLUSIVE: Int = SPAN_MARK_POINT

        const val SPAN_EXCLUSIVE_EXCLUSIVE: Int = SPAN_POINT_MARK

        const val SPAN_EXCLUSIVE_INCLUSIVE: Int = SPAN_POINT_POINT

        const val SPAN_COMPOSING: Int = 256

        const val SPAN_INTERMEDIATE: Int = 512

        const val SPAN_USER_SHIFT: Int = 24

        const val SPAN_USER: Int = -1 shl SPAN_USER_SHIFT

        const val SPAN_PRIORITY_SHIFT: Int = 16

        const val SPAN_PRIORITY: Int = 255 shl SPAN_PRIORITY_SHIFT
    }
}
