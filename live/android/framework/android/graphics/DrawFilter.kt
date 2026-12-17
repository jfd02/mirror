// Translated from frameworks/base/graphics/java/android/graphics/DrawFilter.java
// (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2008 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.graphics

import libcore.util.NativeAllocationRegistry
import android.graphics.natives.DrawFilterNatives

open class DrawFilter {
    private var releaseNative: (() -> Unit)? = null

    var mNativeInt: Long = 0L
        set(value) {
            if (field == value) return
            releaseNative?.invoke()
            field = value
            releaseNative = NativeAllocationRegistry.register(this, value, DrawFilterNatives::nativeDestructor)
        }

    companion object {
        private fun nativeDestructor(nativeDrawFilter: Long) =
            DrawFilterNatives.nativeDestructor(nativeDrawFilter)
    }
}
