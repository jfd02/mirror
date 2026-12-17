// Translated from frameworks/base/graphics/java/android/graphics/text/MeasuredText.java
// (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2010 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.graphics.natives

import android.graphics.natives.wasm.*

object MeasuredTextBuilderNatives {
    fun nInitBuilder(): Long = at_measured_builder_new().toLong()

    fun nAddStyleRun(
        nativeBuilderPtr: Long,
        paintPtr: Long,
        lineBreakStyle: Int,
        lineBreakWordStyle: Int,
        hyphenation: Boolean,
        start: Int,
        end: Int,
        isRtl: Boolean,
    ): Unit =
        at_measured_add_paint(nativeBuilderPtr.toInt(), paintPtr.toInt(), lineBreakStyle, lineBreakWordStyle, hyphenation.native(), start, end, isRtl.native())

    fun nAddReplacementRun(
        nativeBuilderPtr: Long,
        paintPtr: Long,
        start: Int,
        end: Int,
        width: Float,
    ): Unit = at_measured_add_replacement_paint(nativeBuilderPtr.toInt(), paintPtr.toInt(), start, end, width)

    fun nBuildMeasuredText(
        nativeBuilderPtr: Long,
        hintMtPtr: Long,
        text: CharArray,
        computeHyphenation: Boolean,
        computeLayout: Boolean,
        computeBounds: Boolean,
        fastHyphenationMode: Boolean,
    ): Long = NativeMemory().use { memory ->
        at_measured_build(nativeBuilderPtr.toInt(), hintMtPtr.toInt(), memory.utf16(text.concatToString()), text.size,
            computeHyphenation.native(), computeLayout.native(), computeBounds.native(), fastHyphenationMode.native()).toLong()
    }

    fun nFreeBuilder(nativeBuilderPtr: Long): Unit = at_measured_builder_free(nativeBuilderPtr.toInt())
}
