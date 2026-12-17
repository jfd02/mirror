// Translated from frameworks/base/graphics/java/android/graphics/text/LineBreaker.java
// (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2018 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.graphics.natives

import libcore.util.NativeAllocationRegistry
import android.graphics.natives.wasm.*

object LineBreakerNatives {
    fun nInit(
        breakStrategy: Int,
        hyphenationFrequency: Int,
        isJustified: Boolean,
        indents: IntArray?,
        useBoundsForWidth: Boolean,
    ): Long = NativeMemory().use { memory ->
        at_line_breaker_new(breakStrategy, hyphenationFrequency, isJustified.native(),
            indents?.let(memory::ints) ?: 0, indents?.size ?: 0, useBoundsForWidth.native()).toLong()
    }

    private val finalizer = NativeAllocationRegistry.finalizer { at_line_breaker_free(it.toInt()) }

    fun nGetReleaseFunc(): Long = finalizer

    fun nComputeLineBreaks(
        nativePtr: Long,
        text: CharArray,
        measuredTextPtr: Long,
        length: Int,
        firstWidth: Float,
        firstWidthLineCount: Int,
        restWidth: Float,
        variableTabStops: FloatArray?,
        defaultTabStop: Float,
        indentsOffset: Int,
    ): Long = NativeMemory().use { memory ->
        at_line_breaker_compute(nativePtr.toInt(), measuredTextPtr.toInt(), memory.utf16(text.concatToString()),
            length, firstWidth, firstWidthLineCount, restWidth, variableTabStops?.let(memory::floats) ?: 0,
            variableTabStops?.size ?: 0, defaultTabStop, indentsOffset).toLong().also { check(it != 0L) }
    }

    fun nGetLineCount(ptr: Long): Int = at_line_count(ptr.toInt())

    fun nGetLineBreakOffset(ptr: Long, idx: Int): Int = at_line_offset(ptr.toInt(), idx)

    fun nGetLineWidth(ptr: Long, idx: Int): Float = at_line_width(ptr.toInt(), idx)

    fun nGetLineAscent(ptr: Long, idx: Int): Float = at_line_ascent(ptr.toInt(), idx)

    fun nGetLineDescent(ptr: Long, idx: Int): Float = at_line_descent(ptr.toInt(), idx)

    fun nGetLineFlag(ptr: Long, idx: Int): Int = at_line_flag(ptr.toInt(), idx)

    private val resultFinalizer = NativeAllocationRegistry.finalizer { at_line_result_free(it.toInt()) }

    fun nGetReleaseResultFunc(): Long = resultFinalizer
}
