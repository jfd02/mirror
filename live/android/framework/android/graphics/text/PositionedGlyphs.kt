// Translated from frameworks/base/graphics/java/android/graphics/text/PositionedGlyphs.java
// (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2020 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.graphics.text

import libcore.util.NativeAllocationRegistry
import android.graphics.fonts.Font
import android.graphics.natives.PositionedGlyphsNatives
import com.android.internal.util.Preconditions

class PositionedGlyphs {
    private val mLayoutPtr: Long

    private val mXOffset: Float

    private val mYOffset: Float

    private val mFonts: ArrayList<Font>

    val advance: Float
        get() = nGetTotalAdvance(mLayoutPtr)

    val ascent: Float
        get() = nGetAscent(mLayoutPtr)

    val descent: Float
        get() = nGetDescent(mLayoutPtr)

    val offsetX: Float
        get() = mXOffset

    val offsetY: Float
        get() = mYOffset

    fun glyphCount(): Int = nGetGlyphCount(mLayoutPtr)

    private val releaseNative: () -> Unit

    internal fun release() = releaseNative()

    fun getFont(index: Int): Font {
        Preconditions.checkArgumentInRange(index, 0, glyphCount() - 1, "index")
        return mFonts[nGetFontId(mLayoutPtr, index)]
    }

    fun getGlyphId(index: Int): Int {
        Preconditions.checkArgumentInRange(index, 0, glyphCount() - 1, "index")
        return nGetGlyphId(mLayoutPtr, index)
    }

    fun getGlyphX(index: Int): Float {
        Preconditions.checkArgumentInRange(index, 0, glyphCount() - 1, "index")
        return nGetX(mLayoutPtr, index) + mXOffset
    }

    fun getGlyphY(index: Int): Float {
        Preconditions.checkArgumentInRange(index, 0, glyphCount() - 1, "index")
        return nGetY(mLayoutPtr, index) + mYOffset
    }

    fun getFakeBold(index: Int): Boolean {
        Preconditions.checkArgumentInRange(index, 0, glyphCount() - 1, "index")
        return nGetFakeBold(mLayoutPtr, index)
    }

    fun getFakeItalic(index: Int): Boolean {
        Preconditions.checkArgumentInRange(index, 0, glyphCount() - 1, "index")
        return nGetFakeItalic(mLayoutPtr, index)
    }

    fun getWeightOverride(index: Int): Float {
        Preconditions.checkArgumentInRange(index, 0, glyphCount() - 1, "index")
        val value = nGetWeightOverride(mLayoutPtr, index)
        return if (value == -1f) NO_OVERRIDE else value
    }

    fun getItalicOverride(index: Int): Float {
        Preconditions.checkArgumentInRange(index, 0, glyphCount() - 1, "index")
        val value = nGetItalicOverride(mLayoutPtr, index)
        return if (value == -1f) NO_OVERRIDE else value
    }

    constructor(layoutPtr: Long, xOffset: Float, yOffset: Float) {
        mLayoutPtr = layoutPtr
        mXOffset = xOffset
        mYOffset = yOffset

        val fontCount = nGetFontCount(layoutPtr)
        mFonts = ArrayList(fontCount)
        for (i in 0 until fontCount) {
            mFonts.add(Font(nGetFontRef(layoutPtr, i)))
        }
        releaseNative = NativeAllocationRegistry.register(this, layoutPtr, PositionedGlyphsNatives.nReleaseFunc())
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is PositionedGlyphs) return false
        if (mXOffset != other.mXOffset || mYOffset != other.mYOffset) return false
        if (glyphCount() != other.glyphCount()) return false

        for (i in 0 until glyphCount()) {
            if (getGlyphId(i) != other.getGlyphId(i)) return false
            if (getGlyphX(i) != other.getGlyphX(i)) return false
            if (getGlyphY(i) != other.getGlyphY(i)) return false
            if (getFont(i) != other.getFont(i)) return false
        }
        return true
    }

    override fun hashCode(): Int {
        var hashCode = arrayOf(mXOffset, mYOffset).contentHashCode()
        for (i in 0 until glyphCount()) {
            hashCode =
                arrayOf(hashCode, getGlyphId(i), getGlyphX(i), getGlyphY(i), getFont(i))
                    .contentHashCode()
        }
        return hashCode
    }

    override fun toString(): String {
        val sb = StringBuilder("[")
        for (i in 0 until glyphCount()) {
            if (i != 0) sb.append(", ")
            sb.append(
                "[ ID = ${getGlyphId(i)}, pos = (${getGlyphX(i)},${getGlyphY(i)}) font = ${getFont(i)} ]"
            )
        }
        sb.append("]")
        return "PositionedGlyphs{glyphs = $sb, mXOffset=$mXOffset, mYOffset=$mYOffset}"
    }

    companion object {
        private fun nGetGlyphCount(minikinLayout: Long): Int =
            PositionedGlyphsNatives.nGetGlyphCount(minikinLayout)

        private fun nGetTotalAdvance(minikinLayout: Long): Float =
            PositionedGlyphsNatives.nGetTotalAdvance(minikinLayout)

        private fun nGetAscent(minikinLayout: Long): Float =
            PositionedGlyphsNatives.nGetAscent(minikinLayout)

        private fun nGetDescent(minikinLayout: Long): Float =
            PositionedGlyphsNatives.nGetDescent(minikinLayout)

        private fun nGetGlyphId(minikinLayout: Long, i: Int): Int =
            PositionedGlyphsNatives.nGetGlyphId(minikinLayout, i)

        private fun nGetX(minikinLayout: Long, i: Int): Float =
            PositionedGlyphsNatives.nGetX(minikinLayout, i)

        private fun nGetY(minikinLayout: Long, i: Int): Float =
            PositionedGlyphsNatives.nGetY(minikinLayout, i)

        private fun nGetFont(minikinLayout: Long, i: Int): Long =
            PositionedGlyphsNatives.nGetFont(minikinLayout, i)

        private fun nReleaseFunc(): Long = PositionedGlyphsNatives.nReleaseFunc()

        private fun nGetFakeBold(minikinLayout: Long, i: Int): Boolean =
            PositionedGlyphsNatives.nGetFakeBold(minikinLayout, i)

        private fun nGetFakeItalic(minikinLayout: Long, i: Int): Boolean =
            PositionedGlyphsNatives.nGetFakeItalic(minikinLayout, i)

        private fun nGetWeightOverride(minikinLayout: Long, i: Int): Float =
            PositionedGlyphsNatives.nGetWeightOverride(minikinLayout, i)

        private fun nGetItalicOverride(minikinLayout: Long, i: Int): Float =
            PositionedGlyphsNatives.nGetItalicOverride(minikinLayout, i)

        private fun nGetFontCount(minikinLayout: Long): Int =
            PositionedGlyphsNatives.nGetFontCount(minikinLayout)

        private fun nGetFontRef(minikinLayout: Long, fontId: Int): Long =
            PositionedGlyphsNatives.nGetFontRef(minikinLayout, fontId)

        private fun nGetFontId(minikinLayout: Long, glyphIndex: Int): Int =
            PositionedGlyphsNatives.nGetFontId(minikinLayout, glyphIndex)

        const val NO_OVERRIDE: Float = Float.MIN_VALUE
    }
}
