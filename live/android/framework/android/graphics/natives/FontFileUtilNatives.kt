// Translated from frameworks/base/graphics/java/android/graphics/fonts/FontFileUtil.java
// (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright 2018 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.graphics.natives

import android.graphics.natives.wasm.*
import java.nio.ByteBuffer

object FontFileUtilNatives {
    fun nGetFontRevision(buffer: ByteBuffer, index: Int): Long = NativeMemory().use { memory ->
        val output = memory.alloc(4)
        if (at_font_file_revision(memory.buffer(buffer), buffer.capacity(), index, output) == 0) -1L
        else skia_memGetInt(output).toLong() and 0xffff_ffffL
    }

    fun nGetFontPostScriptName(buffer: ByteBuffer, index: Int): String? = NativeMemory().use { memory ->
        readNativeUtf8(at_font_file_postscript(memory.buffer(buffer), buffer.capacity(), index))
    }

    fun nIsPostScriptType1Font(buffer: ByteBuffer, index: Int): Int = NativeMemory().use { memory ->
        at_font_file_type1(memory.buffer(buffer), buffer.capacity(), index)
    }
}
