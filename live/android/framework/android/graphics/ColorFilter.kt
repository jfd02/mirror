// Translated from frameworks/base/graphics/java/android/graphics/ColorFilter.java
// (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2006 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.graphics

import libcore.util.NativeAllocationRegistry
import android.graphics.natives.ColorFilterNatives

open class ColorFilter {
    constructor()

    private var mNativeInstance: Long = 0L

    open fun createNativeInstance(): Long = 0L

    val nativeInstance: Long
        get() {
            if (mNativeInstance == 0L) {
                mNativeInstance = createNativeInstance()
                NativeAllocationRegistry.register(this, mNativeInstance, nativeGetFinalizer())
            }
            return mNativeInstance
        }

    companion object {
        private fun nativeGetFinalizer(): Long = ColorFilterNatives.nativeGetFinalizer()
    }
}
