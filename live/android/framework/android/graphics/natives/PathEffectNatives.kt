// Based on frameworks/base/libs/hwui/jni/PathEffect.cpp (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// SPDX-License-Identifier: Apache-2.0
package android.graphics.natives

import android.graphics.natives.wasm.at_graphics_unref

object PathEffectNatives {
    fun nativeDestructor(handle: Long) = at_graphics_unref(handle.toInt())
}
