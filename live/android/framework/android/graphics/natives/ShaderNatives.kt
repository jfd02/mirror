// Based on frameworks/base/libs/hwui/jni/Shader.cpp (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// SPDX-License-Identifier: Apache-2.0
package android.graphics.natives

import libcore.util.NativeAllocationRegistry

object ShaderNatives {
    fun nativeGetFinalizer(): Long = NativeAllocationRegistry.refCountedFinalizer
}
