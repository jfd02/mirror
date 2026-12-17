// Translated from frameworks/base/graphics/java/android/graphics/text/GraphemeBreak.java
// (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2023 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.graphics.natives

import android.graphics.natives.wasm.*

object GraphemeBreakNatives {
    fun nIsGraphemeBreak(
        advances: FloatArray,
        text: CharArray,
        start: Int,
        end: Int,
        isGraphemeBreak: BooleanArray,
    ): Unit {
        require(start in 0..end && end <= text.size && end <= advances.size && end - start <= isGraphemeBreak.size)
        NativeMemory().use { memory ->
            val result = memory.alloc(end - start)
            at_grapheme_breaks(memory.floats(advances), memory.utf16(text.concatToString()), start, end, result)
            repeat(end - start) { isGraphemeBreak[it] = skia_memGetByte(result + it) != 0 }
        }
    }
}
