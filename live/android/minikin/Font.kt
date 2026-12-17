// Translated from frameworks/minikin/include/minikin/Font.h (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2018 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package minikin

import android.util.LruCache

const val VARIATION_LRU_CACHE_SIZE: Int = 32

class Font {
    class Builder {
        constructor(typeface: MinikinFont) { TODO("T1") }

        fun setStyle(style: FontStyle): Builder = TODO("T1")

        fun setWeight(weight: Int): Builder = TODO("T1")

        fun setSlant(slant: FontStyle.Slant): Builder = TODO("T1")

        fun setLocaleListId(id: Int): Builder = TODO("T1")

        fun build(): Font = TODO("T1")

        private var mTypeface: MinikinFont
            get() = TODO("T1")
            set(value) { TODO("T1") }

        private var mWeight: Int
            get() = TODO("T1")
            set(value) { TODO("T1") }

        private var mSlant: FontStyle.Slant
            get() = TODO("T1")
            set(value) { TODO("T1") }

        private var mLocaleListId: Int
            get() = TODO("T1")
            set(value) { TODO("T1") }

        private var mIsWeightSet: Boolean
            get() = TODO("T1")
            set(value) { TODO("T1") }

        private var mIsSlantSet: Boolean
            get() = TODO("T1")
            set(value) { TODO("T1") }
    }

    constructor(reader: BufferReader) { TODO("T1") }

    fun writeTo(writer: BufferWriter) { TODO("T1") }

    constructor(parent: Font, axes: VariationSettings) { TODO("T1") }

    constructor(o: Font) { TODO("T1") }

    fun assign(o: Font): Font = TODO("T1")

    fun getLocaleListId(): Int = TODO("T1")

    fun style(): FontStyle = TODO("T1")

    fun baseFont(): HbFontUniquePtr = TODO("T1")

    fun baseTypeface(): MinikinFont = TODO("T1")

    fun getAdjustedFont(wght: Int, ital: Int): HbFontUniquePtr = TODO("T1")

    fun getAdjustedTypeface(wght: Int, ital: Int): MinikinFont = TODO("T1")

    fun getAdjustedFont(varSettings: VariationSettings): HbFontUniquePtr = TODO("T1")

    fun getAdjustedTypeface(varSettings: VariationSettings): MinikinFont = TODO("T1")

    fun typefaceMetadataReader(): BufferReader = TODO("T1")

    fun getSupportedAxesCount(): Int = TODO("T1")

    fun getSupportedAxes(): Int = TODO("T1")

    fun isAxisSupported(tag: Int): Boolean = TODO("T1")

    fun getFVarTable(): FVarTable = TODO("T1")

    private class ExternalRefs {
        constructor(typeface: MinikinFont, baseFont: HbFontUniquePtr) { TODO("T1") }

        var mTypeface: MinikinFont
            get() = TODO("T1")
            set(value) { TODO("T1") }

        var mBaseFont: HbFontUniquePtr
            get() = TODO("T1")
            set(value) { TODO("T1") }

        fun getAdjustedTypeface(wght: Int, ital: Int): MinikinFont = TODO("T1")

        fun getAdjustedFont(wght: Int, ital: Int): HbFontUniquePtr = TODO("T1")

        var mVarTypefaceCache: MutableMap<Int, MinikinFont>
            get() = TODO("T1")
            set(value) { TODO("T1") }

        var mVarFontCache: MutableMap<Int, HbFontUniquePtr>
            get() = TODO("T1")
            set(value) { TODO("T1") }

        fun getAdjustedTypeface(varSettings: VariationSettings, fvarTable: FVarTable): MinikinFont = TODO("T1")

        fun getAdjustedFont(varSettings: VariationSettings, fvarTable: FVarTable): HbFontUniquePtr = TODO("T1")

        var mVarTypefaceCache2: LruCache<VariationSettings, MinikinFont>
            get() = TODO("T1")
            set(value) { TODO("T1") }

        var mVarFontCache2: LruCache<VariationSettings, org.jetbrains.skia.Typeface>
            get() = TODO("T1")
            set(value) { TODO("T1") }
    }

    private constructor(
        typeface: MinikinFont,
        style: FontStyle,
        baseFont: HbFontUniquePtr,
        localeListId: Int,
    ) { TODO("T1") }

    private fun resetExternalRefs(refs: ExternalRefs) { TODO("T1") }

    private fun getExternalRefs(): ExternalRefs = TODO("T1")

    private fun getAdjustedVariations(wght: Int, ital: Int): MutableList<FontVariation> = TODO("T1")

    private var mExternalRefsHolder: ExternalRefs
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mExternalRefsBuilder: () -> ExternalRefs
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mStyle: FontStyle
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mLocaleListId: Int
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mSupportedAxes: IntArray
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mSupportedAxesCount: Int
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private fun calculateSupportedAxes() { TODO("T1") }

    private var mFVarTableHolder: FVarTable
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mTypefaceMetadataReader: BufferReader
        get() = TODO("T1")
        set(value) { TODO("T1") }

    companion object {
        private fun prepareFont(typeface: MinikinFont): HbFontUniquePtr = TODO("T1")

        private fun analyzeStyle(font: HbFontUniquePtr): FontStyle = TODO("T1")
    }
}

class FakedFont {
    override fun equals(other: Any?): Boolean = TODO("T1")

    fun notEquals(o: FakedFont): Boolean = TODO("T1")

    fun hbFont(): HbFontUniquePtr = TODO("T1")

    fun typeface(): MinikinFont = TODO("T1")

    val font: Font
        get() = TODO("T1")

    var fakery: FontFakery
        get() = TODO("T1")
        set(value) { TODO("T1") }
}
