// Translated from frameworks/minikin/include/minikin/FontCollection.h (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2013 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package minikin

import android.util.LruCache

const val MAX_FAMILY_COUNT: Int = 254

class LocaleExtentKey {
    var localeId: Int
        get() = TODO("T1")
        set(value) { TODO("T1") }

    var textSize: Float
        get() = TODO("T1")
        set(value) { TODO("T1") }

    override fun equals(other: Any?): Boolean = TODO("T1")
}

fun hash_type(key: LocaleExtentKey): Int = TODO("T1")

open class FontCollection {
    class FamilyMatchResult {
        class Builder {
            constructor() { TODO("T1") }

            fun add(x: Int): Builder = TODO("T1")

            fun reset(): Builder = TODO("T1")

            fun size(): Int = TODO("T1")

            fun empty(): Boolean = TODO("T1")

            fun build(): FamilyMatchResult = TODO("T1")

            private var mSize: Int
                get() = TODO("T1")
                set(value) { TODO("T1") }

            private var mBits: Long
                get() = TODO("T1")
                set(value) { TODO("T1") }
        }

        class iterator {
            override fun equals(other: Any?): Boolean = TODO("T1")

            fun notEquals(o: iterator): Boolean = TODO("T1")

            fun value(): Int = TODO("T1")

            fun advance(): iterator = TODO("T1")

            private constructor(result: FamilyMatchResult, offset: Int) { TODO("T1") }

            private val mResult: FamilyMatchResult
                get() = TODO("T1")

            private var mOffset: Int
                get() = TODO("T1")
                set(value) { TODO("T1") }
        }

        constructor() { TODO("T1") }

        fun size(): Int = TODO("T1")

        fun `get`(pos: Int): Int = TODO("T1")

        fun empty(): Boolean = TODO("T1")

        override fun equals(other: Any?): Boolean = TODO("T1")

        fun begin(): iterator = TODO("T1")

        fun end(): iterator = TODO("T1")

        constructor(o: FamilyMatchResult) { TODO("T1") }

        fun assign(o: FamilyMatchResult): FamilyMatchResult = TODO("T1")

        private constructor(bits: Long) { TODO("T1") }

        private var mBits: Long
            get() = TODO("T1")
            set(value) { TODO("T1") }

        companion object {
            fun intersect(l: FamilyMatchResult, r: FamilyMatchResult): FamilyMatchResult = TODO("T1")
        }
    }

    open class Run {
        var familyMatch: FamilyMatchResult
            get() = TODO("T1")
            set(value) { TODO("T1") }

        var start: Int
            get() = TODO("T1")
            set(value) { TODO("T1") }

        var end: Int
            get() = TODO("T1")
            set(value) { TODO("T1") }
    }

    fun getBestFont(
        textBuf: U16StringPiece,
        run: Run,
        style: FontStyle,
        variationSettings: VariationSettings,
    ): FakedFont = TODO("T1")

    fun getBestFont(textBuf: U16StringPiece, run: Run, style: FontStyle): FakedFont = TODO("T1")

    fun itemize(
        text: U16StringPiece,
        style: FontStyle,
        localeListId: Int,
        familyVariant: FamilyVariant,
        runMax: Int,
    ): MutableList<Run> = TODO("T1")

    fun itemize(
        text: U16StringPiece,
        style: FontStyle,
        localeListId: Int,
        familyVariant: FamilyVariant,
    ): MutableList<Run> = TODO("T1")

    fun getReferenceExtentForLocale(paint: MinikinPaint): MinikinExtent = TODO("T1")

    fun hasVariationSelector(baseCodepoint: Int, variationSelector: Int): Boolean = TODO("T1")

    fun baseFontFaked(style: FontStyle): FakedFont = TODO("T1")

    fun createCollectionWithVariation(variations: VariationSettings): FontCollection = TODO("T1")

    fun createCollectionWithFamilies(families: MutableList<FontFamily>): FontCollection = TODO("T1")

    fun getSupportedAxesCount(): Int = TODO("T1")

    fun getSupportedAxisAt(index: Int): Int = TODO("T1")

    fun getId(): Int = TODO("T1")

    fun getFamilyCount(): Int = TODO("T1")

    fun getFamilyAt(index: Int): FontFamily = TODO("T1")

    private constructor(typefaces: MutableList<FontFamily>) { TODO("T1") }

    private constructor(reader: BufferReader, allFontFamilies: MutableList<FontFamily>) { TODO("T1") }

    private fun writeTo(writer: BufferWriter, fontFamilyToIndexMap: MutableMap<FontFamily, Int>) { TODO("T1") }

    private class Range {
        var start: Int
            get() = TODO("T1")
            set(value) { TODO("T1") }

        var end: Int
            get() = TODO("T1")
            set(value) { TODO("T1") }
    }

    private fun `init`(typefaces: MutableList<FontFamily>) { TODO("T1") }

    private fun getFamilyForChar(
        ch: Int,
        vs: Int,
        localeListId: Int,
        variant: FamilyVariant,
    ): FamilyMatchResult = TODO("T1")

    private fun calcFamilyScore(
        ch: Int,
        vs: Int,
        variant: FamilyVariant,
        localeListId: Int,
        fontFamily: FontFamily,
    ): Int = TODO("T1")

    private fun calcCoverageScore(ch: Int, vs: Int, localeListId: Int, fontFamily: FontFamily): Int = TODO("T1")

    private fun isPrimaryFamily(fontFamily: FontFamily): Boolean = TODO("T1")

    private fun filterFamilyByLocale(localeList: LocaleList, callback: (FontFamily) -> Boolean) { TODO("T1") }

    private var mId: Int
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mMaxChar: Int
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mMaybeSharedFamilies: MutableList<FontFamily>
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mFamilyCount: Int
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private val mFamilyIndices: IntArray
        get() = TODO("T1")

    private var mRangesCount: Int
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private val mRanges: Range
        get() = TODO("T1")

    private var mFamilyVecCount: Int
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private val mFamilyVec: ByteArray
        get() = TODO("T1")

    private var mVSFamilyVec: MutableList<FontFamily>
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mSupportedAxesCount: Int
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mSupportedAxes: IntArray
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mOwnedRanges: Array<Range>
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mOwnedFamilyVec: MutableList<Int>
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mExtentCacheForLocale: LruCache<LocaleExtentKey, MinikinExtent>
        get() = TODO("T1")
        set(value) { TODO("T1") }

    companion object {
        fun create(typefaces: MutableList<FontFamily>): FontCollection = TODO("T1")

        fun create(typeface: FontFamily): FontCollection = TODO("T1")

        fun readVector(reader: BufferReader): MutableList<FontCollection> = TODO("T1")

        fun writeVector(writer: BufferWriter, fontCollections: MutableList<FontCollection>) { TODO("T1") }

        private fun collectAllFontFamilies(
            fontCollections: MutableList<FontCollection>,
            outAllFontFamilies: MutableList<FontFamily>,
            outFontFamilyToIndexMap: MutableMap<FontFamily, Int>,
        ) { TODO("T1") }

        private const val kLogCharsPerPage: Int = 8

        private const val kPageMask: Int = (1 shl kLogCharsPerPage) - 1

        private fun calcLocaleMatchingScore(userLocaleListId: Int, fontFamily: FontFamily): Int = TODO("T1")

        private fun calcVariantMatchingScore(variant: FamilyVariant, fontFamily: FontFamily): Int = TODO("T1")
    }
}
