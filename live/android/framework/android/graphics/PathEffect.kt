// Translated from frameworks/base/graphics/java/android/graphics/PathEffect.java
// (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2006 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.graphics

import libcore.util.NativeAllocationRegistry
import android.graphics.natives.PathEffectNatives

open class PathEffect {
    private var releaseNative: (() -> Unit)? = null

    var native_instance: Long = 0L
        set(value) {
            if (field == value) return
            releaseNative?.invoke()
            field = value
            releaseNative = NativeAllocationRegistry.register(this, value, PathEffectNatives::nativeDestructor)
        }

    companion object {
        private fun nativeDestructor(native_patheffect: Long) =
            PathEffectNatives.nativeDestructor(native_patheffect)
    }
}
