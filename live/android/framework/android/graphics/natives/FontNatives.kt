// Translated from frameworks/base/graphics/java/android/graphics/fonts/Font.java
// (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2018 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.graphics.natives

import libcore.util.NativeAllocationRegistry
import android.graphics.natives.wasm.*
import android.graphics.Paint
import android.graphics.RectF
import java.nio.ByteBuffer

object FontNatives {
    fun nGetMinikinFontPtr(font: Long): Long = at_font_identity(font.toInt()).toLong()

    fun nCloneFont(font: Long): Long = at_font_clone_handle(font.toInt()).toLong()

    fun nNewByteBuffer(font: Long): ByteBuffer = FrameworkFonts.fontBuffer(font)

    fun nGetBufferAddress(font: Long): Long = at_font_data(font.toInt()).toLong()

    fun nGetSourceId(font: Long): Int = at_font_source(font.toInt())

    private val finalizer = NativeAllocationRegistry.finalizer { at_font_release(it.toInt()) }

    fun nGetReleaseNativeFont(): Long = finalizer

    fun nGetGlyphBounds(font: Long, glyphId: Int, paint: Long, rect: RectF?): Float = NativeMemory().use { memory ->
        val result = memory.optionalFloats(4, rect != null)
        at_font_glyph_bounds(font.toInt(), glyphId, paint.toInt(), result).also {
            if (rect != null) readNativeRect(result, rect)
        }
    }

    fun nGetFontMetrics(font: Long, paint: Long, metrics: Paint.FontMetrics?): Float = NativeMemory().use { memory ->
        val result = memory.optionalFloats(5, metrics != null)
        at_font_metrics(font.toInt(), paint.toInt(), result).also {
            if (metrics != null) readNativeMetrics(result, metrics)
        }
    }

    fun nGetFontPath(fontPtr: Long): String? = readNativeUtf8(at_font_path(fontPtr.toInt()))

    fun nGetLocaleList(familyPtr: Long): String = readNativeUtf8(at_font_locales(familyPtr.toInt())).orEmpty()

    fun nGetPackedStyle(fontPtr: Long): Int = at_font_packed_style(fontPtr.toInt())

    fun nGetIndex(fontPtr: Long): Int = at_font_index(fontPtr.toInt())

    fun nGetAxisCount(fontPtr: Long): Int = at_font_axis_count(fontPtr.toInt())

    fun nGetAxisInfo(fontPtr: Long, i: Int): Long =
        nativeAxisInfo(at_font_axis_tag(fontPtr.toInt(), i), at_font_axis_value(fontPtr.toInt(), i))

    fun nGetAvailableFontSet(): LongArray = NativeMemory().use { memory ->
        val count = at_font_available(0, 0)
        val output = memory.alloc(count * 4)
        at_font_available(output, count)
        LongArray(count) { skia_memGetInt(output + it * 4).toLong() }
    }
}
