// Translated from frameworks/base/graphics/java/android/graphics/fonts/Font.java
// (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2018 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.graphics.natives

import android.graphics.natives.wasm.*
import java.nio.ByteBuffer

object FontBuilderNatives {
    fun nInitBuilder(): Long = FrameworkFonts.newFontBuilder()

    fun nAddAxis(builderPtr: Long, tag: Int, value: Float): Unit = FrameworkFonts.addFontAxis(builderPtr, tag, value)

    fun nBuild(
        builderPtr: Long,
        buffer: ByteBuffer,
        filePath: String?,
        localeList: String?,
        weight: Int,
        italic: Boolean,
        ttcIndex: Int,
    ): Long = FrameworkFonts.buildFont(builderPtr, buffer, filePath, localeList, weight, italic, ttcIndex)

    fun nClone(fontPtr: Long, builderPtr: Long, weight: Int, italic: Boolean, ttcIndex: Int): Long =
        FrameworkFonts.cloneFont(fontPtr, builderPtr, weight, italic, ttcIndex)
}
