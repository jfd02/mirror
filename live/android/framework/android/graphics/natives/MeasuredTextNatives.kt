// Translated from frameworks/base/graphics/java/android/graphics/text/MeasuredText.java
// (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2010 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.graphics.natives

import libcore.util.NativeAllocationRegistry
import android.graphics.natives.wasm.*
import android.graphics.Rect

object MeasuredTextNatives {
    fun nGetWidth(nativePtr: Long, start: Int, end: Int): Float = at_measured_width(nativePtr.toInt(), start, end)

    private val finalizer = NativeAllocationRegistry.finalizer { at_measured_free(it.toInt()) }

    fun nGetReleaseFunc(): Long = finalizer

    fun nGetMemoryUsage(nativePtr: Long): Int = at_measured_memory(nativePtr.toInt())

    fun nGetBounds(nativePtr: Long, buf: CharArray, start: Int, end: Int, rect: Rect): Unit =
        NativeMemory().use { memory ->
        val result = memory.alloc(16)
        at_measured_bounds(nativePtr.toInt(), memory.utf16(buf.concatToString()), buf.size, start, end, result)
        readNativeRect(result, rect)
    }

    fun nGetCharWidthAt(nativePtr: Long, offset: Int): Float = at_measured_char_width(nativePtr.toInt(), offset)

    fun nGetExtent(nativePtr: Long, buf: CharArray, start: Int, end: Int): Long = NativeMemory().use { memory ->
        val result = memory.alloc(8)
        at_measured_extent(nativePtr.toInt(), memory.utf16(buf.concatToString()), buf.size, start, end, result)
        (skia_memGetInt(result).toLong() shl 32) or (skia_memGetInt(result + 4).toLong() and 0xffff_ffffL)
    }
}
