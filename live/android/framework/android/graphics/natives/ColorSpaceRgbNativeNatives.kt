// Translated from frameworks/base/libs/hwui/jni/android_graphics_ColorSpace.cpp (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2019 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
@file:Suppress("INVISIBLE_REFERENCE", "INVISIBLE_MEMBER")

package android.graphics.natives

import android.graphics.natives.wasm.*
import libcore.util.NativeAllocationRegistry
import org.jetbrains.skia.ColorSpace

object ColorSpaceRgbNativeNatives {
    private val finalizer = NativeAllocationRegistry.finalizer { at_colorspace_free(it.toInt()) }

    fun nativeGetNativeFinalizer(): Long = finalizer

    fun nativeCreate(
        a: Float, b: Float, c: Float, d: Float, e: Float, f: Float, g: Float, xyz: FloatArray,
    ): Long = NativeMemory().use { memory ->
        at_colorspace_new(a, b, c, d, e, f, g, memory.floats(xyz)).toLong()
    }

    internal inline fun <T> withSkiaColorSpace(handle: Long, block: (ColorSpace?) -> T): T =
        block(if (handle == 0L) null else ColorSpace(handle.toInt(), false))
}
