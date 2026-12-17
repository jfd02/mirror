// Translated from frameworks/base/graphics/java/android/graphics/Matrix.java (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2006 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.graphics.natives

import libcore.util.NativeAllocationRegistry
import android.graphics.natives.wasm.at_matrix_free
import android.graphics.natives.wasm.at_matrix_new

object MatrixExtraNatives {
    fun nCreate(nSrc_or_zero: Long): Long = at_matrix_new(nSrc_or_zero.toInt()).toLong()

    private val finalizer = NativeAllocationRegistry.finalizer(::release)

    fun nGetNativeFinalizer(): Long = finalizer

    internal fun release(handle: Long) = at_matrix_free(handle.toInt())
}
