// Translated from frameworks/base/graphics/java/android/graphics/text/TextRunShaper.java
// (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2020 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.graphics.natives

import android.graphics.natives.wasm.*

object TextRunShaperNatives {
    fun nativeShapeTextRun(
        text: CharArray,
        start: Int,
        count: Int,
        contextStart: Int,
        contextCount: Int,
        isRtl: Boolean,
        nativePaint: Long,
    ): Long = NativeMemory().use { memory ->
        val context = text.concatToString().substring(contextStart, contextStart + contextCount)
        at_positioned_shape(nativePaint.toInt(), memory.utf16(context), contextCount, start - contextStart,
            start - contextStart + count, isRtl.native()).toLong().also { check(it != 0L) }
    }

    fun nativeShapeTextRun(
        text: String,
        start: Int,
        count: Int,
        contextStart: Int,
        contextCount: Int,
        isRtl: Boolean,
        nativePaint: Long,
    ): Long = NativeMemory().use { memory ->
        val context = text.substring(contextStart, contextStart + contextCount)
        at_positioned_shape(nativePaint.toInt(), memory.utf16(context), contextCount, start - contextStart,
            start - contextStart + count, isRtl.native()).toLong().also { check(it != 0L) }
    }
}
