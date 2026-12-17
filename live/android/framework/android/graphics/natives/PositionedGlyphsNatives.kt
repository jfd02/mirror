// Translated from frameworks/base/graphics/java/android/graphics/text/PositionedGlyphs.java
// (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2020 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.graphics.natives

import libcore.util.NativeAllocationRegistry
import android.graphics.natives.wasm.*

object PositionedGlyphsNatives {
    fun nGetGlyphCount(minikinLayout: Long): Int = at_positioned_count(minikinLayout.toInt())

    fun nGetTotalAdvance(minikinLayout: Long): Float = at_positioned_advance(minikinLayout.toInt())

    fun nGetAscent(minikinLayout: Long): Float = at_positioned_ascent(minikinLayout.toInt())

    fun nGetDescent(minikinLayout: Long): Float = at_positioned_descent(minikinLayout.toInt())

    fun nGetGlyphId(minikinLayout: Long, i: Int): Int = at_positioned_glyph(minikinLayout.toInt(), i)

    fun nGetX(minikinLayout: Long, i: Int): Float = at_positioned_x(minikinLayout.toInt(), i)

    fun nGetY(minikinLayout: Long, i: Int): Float = at_positioned_y(minikinLayout.toInt(), i)

    fun nGetFont(minikinLayout: Long, i: Int): Long =
        at_positioned_font_ref(minikinLayout.toInt(), at_positioned_font_index(minikinLayout.toInt(), i)).toLong()

    private val finalizer = NativeAllocationRegistry.finalizer(::release)

    fun nReleaseFunc(): Long = finalizer

    internal fun release(minikinLayout: Long) = at_positioned_free(minikinLayout.toInt())

    fun nGetFakeBold(minikinLayout: Long, i: Int): Boolean = at_positioned_bold(minikinLayout.toInt(), i) != 0

    fun nGetFakeItalic(minikinLayout: Long, i: Int): Boolean = at_positioned_italic(minikinLayout.toInt(), i) != 0

    fun nGetWeightOverride(minikinLayout: Long, i: Int): Float =
        at_positioned_axis(minikinLayout.toInt(), i, 0x77676874)

    fun nGetItalicOverride(minikinLayout: Long, i: Int): Float =
        at_positioned_axis(minikinLayout.toInt(), i, 0x6974616c)

    fun nGetFontCount(minikinLayout: Long): Int = at_positioned_font_count(minikinLayout.toInt())

    fun nGetFontRef(minikinLayout: Long, fontId: Int): Long =
        at_positioned_font_ref(minikinLayout.toInt(), fontId).toLong()

    fun nGetFontId(minikinLayout: Long, glyphIndex: Int): Int =
        at_positioned_font_index(minikinLayout.toInt(), glyphIndex)
}
