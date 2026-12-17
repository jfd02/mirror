// Translated from frameworks/minikin/include/minikin/FontFamily.h (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2013 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package minikin

enum class VariationFamilyType(val value: Int) {
    None(0),
    SingleFont_wghtOnly(1),
    SingleFont_wght_ital(2),
    TwoFont_wght(3),
}

class FontFamily {
    constructor(arg0: FontFamily) { TODO("T1") }

    fun assign(arg0: FontFamily): FontFamily = TODO("T1")

    fun getClosestMatch(style: FontStyle, axes: VariationSettings): FakedFont = TODO("T1")

    fun getClosestMatch(style: FontStyle): FakedFont = TODO("T1")

    fun getVariationFamilyAdjustment(style: FontStyle): FakedFont = TODO("T1")

    fun localeListId(): Int = TODO("T1")

    fun variant(): FamilyVariant = TODO("T1")

    fun getNumFonts(): Int = TODO("T1")

    fun getFont(index: Int): Font = TODO("T1")

    fun getFontRef(index: Int): Font = TODO("T1")

    fun getStyle(index: Int): FontStyle = TODO("T1")

    fun isColorEmojiFamily(): Boolean = TODO("T1")

    fun getSupportedAxesCount(): Int = TODO("T1")

    fun getSupportedAxisAt(index: Int): Int = TODO("T1")

    fun isCustomFallback(): Boolean = TODO("T1")

    fun isDefaultFallback(): Boolean = TODO("T1")

    fun getCoverage(): SparseBitSet = TODO("T1")

    fun getCmap14Coverage(vsIndex: Int): SparseBitSet = TODO("T1")

    fun getParent(): FontFamily = TODO("T1")

    fun hasGlyph(codepoint: Int, variationSelector: Int): Boolean = TODO("T1")

    fun hasVSTable(): Boolean = TODO("T1")

    fun createFamilyWithVariation(variations: VariationSettings): FontFamily = TODO("T1")

    private constructor(
        localeListId: Int,
        variant: FamilyVariant,
        fonts: MutableList<Font>,
        isCustomFallback: Boolean,
        isDefaultFallback: Boolean,
        varFamilyType: VariationFamilyType,
    ) { TODO("T1") }

    private constructor(parent: FontFamily, axesOverride: VariationSettings) { TODO("T1") }

    private constructor(reader: BufferReader, fonts: MutableList<Font>) { TODO("T1") }

    private fun writeTo(writer: BufferWriter, fontIndex: IntArray) { TODO("T1") }

    private fun computeCoverage() { TODO("T1") }

    private var mFonts: Array<Font>
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mSupportedAxes: IntArray
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mCoverage: SparseBitSet
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mCmapFmt14Coverage: Array<SparseBitSet>
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mParent: FontFamily
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mVarOverride: VariationSettings
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mLocaleListId: Int
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mFontsCount: Int
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mSupportedAxesCount: Int
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mCmapFmt14CoverageCount: Int
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mVariant: FamilyVariant
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mIsColorEmoji: Boolean
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mIsCustomFallback: Boolean
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mIsDefaultFallback: Boolean
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mVarFamilyType: VariationFamilyType
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mIsVariationFamily: Boolean
        get() = TODO("T1")
        set(value) { TODO("T1") }

    companion object {
        fun create(fonts: MutableList<Font>): FontFamily = TODO("T1")

        fun create(variant: FamilyVariant, fonts: MutableList<Font>): FontFamily = TODO("T1")

        fun create(
            localeListId: Int,
            variant: FamilyVariant,
            fonts: MutableList<Font>,
            isCustomFallback: Boolean,
            isDefaultFallback: Boolean,
            varFamilyType: VariationFamilyType,
        ): FontFamily = TODO("T1")

        fun create(parent: FontFamily, axesOverride: VariationSettings): FontFamily = TODO("T1")

        fun readVector(reader: BufferReader): MutableList<FontFamily> = TODO("T1")

        fun writeVector(writer: BufferWriter, families: MutableList<FontFamily>) { TODO("T1") }
    }
}
