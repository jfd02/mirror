// Translated from frameworks/base/graphics/java/android/graphics/Typeface.java (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2006 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.graphics.natives

import libcore.util.NativeAllocationRegistry
import android.graphics.natives.wasm.*
import android.graphics.Typeface
import android.graphics.fonts.FontVariationAxis
import java.nio.ByteBuffer

object TypefaceNatives {
    fun nativeCreateFromTypeface(native_instance: Long, style: Int): Long =
        at_typeface_relative(native_instance.toInt(), style).toLong()

    fun nativeCreateFromTypefaceWithExactStyle(
        native_instance: Long,
        weight: Int,
        italic: Boolean,
    ): Long = at_typeface_absolute(native_instance.toInt(), weight, italic.native()).toLong()

    fun nativeCreateFromTypefaceWithVariation(
        native_instance: Long,
        axes: List<FontVariationAxis>?,
    ): Long = FrameworkFonts.typefaceVariation(native_instance, axes)

    fun nativeCreateWeightAlias(native_instance: Long, weight: Int): Long =
        at_typeface_alias(native_instance.toInt(), weight).toLong()

    fun nativeCreateFromArray(
        familyArray: LongArray,
        fallbackTypeface: Long,
        weight: Int,
        italic: Int,
    ): Long = NativeMemory().use { memory ->
        at_typeface_families(memory.ints(IntArray(familyArray.size) { familyArray[it].toInt() }), familyArray.size,
            fallbackTypeface.toInt(), weight, italic).toLong().also { check(it != 0L) }
    }

    fun nativeGetSupportedAxes(native_instance: Long): IntArray? =
        IntArray(at_typeface_axis_count(native_instance.toInt())) { at_typeface_axis(native_instance.toInt(), it) }

    fun nativeSetDefault(nativePtr: Long): Unit = at_typeface_default(nativePtr.toInt())

    fun nativeGetStyle(nativePtr: Long): Int = at_typeface_style(nativePtr.toInt())

    fun nativeGetWeight(nativePtr: Long): Int = at_typeface_weight(nativePtr.toInt())

    private val finalizer = NativeAllocationRegistry.finalizer { at_typeface_free(it.toInt()) }

    fun nativeGetReleaseFunc(): Long = finalizer

    fun nativeRegisterGenericFamily(str: String, nativePtr: Long): Unit =
        NativeMemory().use { memory -> at_typeface_register(memory.utf8(str), nativePtr.toInt()) }

    fun nativeWriteTypefaces(buffer: ByteBuffer?, position: Int, nativePtrs: LongArray): Int =
        NativeMemory().use { memory ->
            val faces = memory.ints(IntArray(nativePtrs.size) { nativePtrs[it].toInt() })
            val output = buffer?.let { memory.alloc(it.capacity()) } ?: 0
            val size = at_typeface_write(output, buffer?.limit() ?: 0, position, faces, nativePtrs.size)
            if (buffer != null && size > 0) {
                buffer.duplicate().position(position).put(readNativeBytes(output + position, size - position))
            }
            size
        }

    fun nativeReadTypefaces(buffer: ByteBuffer, position: Int): LongArray? = NativeMemory().use { memory ->
        if (!buffer.isDirect) return null
        val count = memory.alloc(4)
        val limit = buffer.limit()
        val input = memory.buffer(buffer)
        val faces = at_typeface_read(input, limit, position, count)
        if (faces == 0) return null
        try {
            LongArray(skia_memGetInt(count)) { skia_memGetInt(faces + it * 4).toLong() }
        } finally {
            at_free(faces)
        }
    }

    fun nativeForceSetStaticFinalField(fieldName: String, typeface: Typeface): Unit { /* Typeface keeps the system constants as Kotlin references. */ }

    fun nativeAddFontCollections(nativePtr: Long): Unit = at_typeface_add_fonts(nativePtr.toInt())

    fun nativeWarmUpCache(fileName: String): Unit { /* SystemFiles preloads the file bytes before this call. */ }

    fun nativeRegisterLocaleList(locales: String): Unit =
        NativeMemory().use { memory -> at_register_locale(memory.utf8(locales)) }

    fun nativeSetFontRenderingBackend(type: Int): Boolean = type == 0 || type == 1
}
