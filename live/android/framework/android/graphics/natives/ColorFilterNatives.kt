// Based on frameworks/base/libs/hwui/jni/ColorFilter.cpp (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright 2006, The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.graphics.natives

import libcore.util.NativeAllocationRegistry

object ColorFilterNatives {
    fun nativeGetFinalizer(): Long = NativeAllocationRegistry.refCountedFinalizer
}
