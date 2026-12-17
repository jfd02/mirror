// Translated from frameworks/base/graphics/java/android/graphics/fonts/FontFamily.java
// (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2018 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.graphics.fonts

import libcore.util.NativeAllocationRegistry
import android.graphics.natives.FontFamilyBuilderNatives
import android.graphics.natives.FontFamilyNatives
import android.text.FontConfig
import android.util.SparseIntArray

class FontFamily {
    class Builder {
        private val mFonts: ArrayList<Font> = ArrayList()

        private val mStyles: SparseIntArray = SparseIntArray(4)

        constructor(font: Font) {
            mStyles.append(makeStyleIdentifier(font), 0)
            mFonts.add(font)
        }

        fun addFont(font: Font): Builder {
            val key = makeStyleIdentifier(font)
            if (mStyles.indexOfKey(key) >= 0) {
                throw IllegalArgumentException("$font has already been added")
            }
            mStyles.append(key, 0)
            mFonts.add(font)
            return this
        }

        fun buildVariableFamily(): FontFamily? {
            val variableFamilyType = analyzeAndResolveVariableType(mFonts)
            if (variableFamilyType == VARIABLE_FONT_FAMILY_TYPE_UNKNOWN) {
                return null
            }
            return build(
                "",
                FontConfig.FontFamily.VARIANT_DEFAULT,
                true /* isCustomFallback */,
                false /* isDefaultFallback */,
                variableFamilyType,
            )
        }

        fun build(): FontFamily {
            return build(
                "",
                FontConfig.FontFamily.VARIANT_DEFAULT,
                true /* isCustomFallback */,
                false /* isDefaultFallback */,
                VARIABLE_FONT_FAMILY_TYPE_NONE,
            )
        }

        fun build(
            langTags: String,
            variant: Int,
            isCustomFallback: Boolean,
            isDefaultFallback: Boolean,
            variableFamilyType: Int,
        ): FontFamily {

            val builderPtr = nInitBuilder()
            for (i in 0 until mFonts.size) {
                nAddFont(builderPtr, mFonts[i].nativePtr)
            }
            val ptr =
                nBuild(
                    builderPtr,
                    langTags,
                    variant,
                    isCustomFallback,
                    isDefaultFallback,
                    variableFamilyType,
                )
            return FontFamily(ptr)
        }

        companion object {
            private fun nInitBuilder(): Long = FontFamilyBuilderNatives.nInitBuilder()

            private fun nAddFont(builderPtr: Long, fontPtr: Long) =
                FontFamilyBuilderNatives.nAddFont(builderPtr, fontPtr)

            private fun nBuild(
                builderPtr: Long,
                langTags: String,
                variant: Int,
                isCustomFallback: Boolean,
                isDefaultFallback: Boolean,
                variableFamilyType: Int,
            ): Long =
                FontFamilyBuilderNatives.nBuild(
                    builderPtr,
                    langTags,
                    variant,
                    isCustomFallback,
                    isDefaultFallback,
                    variableFamilyType,
                )

            private fun nGetReleaseNativeFamily(): Long =
                FontFamilyBuilderNatives.nGetReleaseNativeFamily()

            const val VARIABLE_FONT_FAMILY_TYPE_UNKNOWN: Int = -1

            const val VARIABLE_FONT_FAMILY_TYPE_NONE: Int = 0

            const val VARIABLE_FONT_FAMILY_TYPE_SINGLE_FONT_WGHT_ONLY: Int = 1

            const val VARIABLE_FONT_FAMILY_TYPE_SINGLE_FONT_WGHT_ITAL: Int = 2

            const val VARIABLE_FONT_FAMILY_TYPE_TWO_FONTS_WGHT: Int = 3

            private fun makeStyleIdentifier(font: Font): Int =
                font.style.weight or (font.style.slant shl 16)

            private const val TAG_ital: Int = 1769234796

            private const val TAG_wght: Int = 2003265652

            fun analyzeAndResolveVariableType(fonts: ArrayList<Font>): Int {
                if (fonts.size > 2) {
                    return VARIABLE_FONT_FAMILY_TYPE_UNKNOWN
                }

                if (fonts.size == 1) {
                    val font = fonts[0]
                    val supportedAxes = FontFileUtil.getSupportedAxes(font.buffer, font.ttcIndex)
                    if (supportedAxes.contains(TAG_wght)) {
                        if (supportedAxes.contains(TAG_ital)) {
                            return VARIABLE_FONT_FAMILY_TYPE_SINGLE_FONT_WGHT_ITAL
                        } else {
                            return VARIABLE_FONT_FAMILY_TYPE_SINGLE_FONT_WGHT_ONLY
                        }
                    } else {
                        return VARIABLE_FONT_FAMILY_TYPE_UNKNOWN
                    }
                } else {
                    for (i in 0 until fonts.size) {
                        val font = fonts[i]
                        val supportedAxes =
                            FontFileUtil.getSupportedAxes(font.buffer, font.ttcIndex)
                        if (!supportedAxes.contains(TAG_wght)) {
                            return VARIABLE_FONT_FAMILY_TYPE_UNKNOWN
                        }
                    }
                    val italic1 = fonts[0].style.slant == FontStyle.FONT_SLANT_ITALIC
                    val italic2 = fonts[1].style.slant == FontStyle.FONT_SLANT_ITALIC

                    if (italic1 == italic2) {
                        return VARIABLE_FONT_FAMILY_TYPE_UNKNOWN
                    } else {
                        if (italic1) {
                            // Swap fonts to make the first font upright, second font italic.
                            val firstFont = fonts[0]
                            fonts[0] = fonts[1]
                            fonts[1] = firstFont
                        }
                        return VARIABLE_FONT_FAMILY_TYPE_TWO_FONTS_WGHT
                    }
                }
            }
        }
    }

    private val mNativePtr: Long

    constructor(ptr: Long) {
        mNativePtr = ptr
        NativeAllocationRegistry.register(this, ptr, FontFamilyBuilderNatives.nGetReleaseNativeFamily())
    }

    val langTags: String?
        get() = nGetLangTags(mNativePtr)

    val variant: Int
        get() = nGetVariant(mNativePtr)

    fun getFont(index: Int): Font {
        if (index < 0 || size <= index) {
            throw IndexOutOfBoundsException()
        }
        return Font(nGetFont(mNativePtr, index))
    }

    val size: Int
        get() = nGetFontSize(mNativePtr)

    val nativePtr: Long
        get() = mNativePtr

    companion object {
        private fun nGetFontSize(family: Long): Int = FontFamilyNatives.nGetFontSize(family)

        private fun nGetFont(family: Long, i: Int): Long = FontFamilyNatives.nGetFont(family, i)

        private fun nGetLangTags(family: Long): String = FontFamilyNatives.nGetLangTags(family)

        private fun nGetVariant(family: Long): Int = FontFamilyNatives.nGetVariant(family)

        private const val TAG: String = "FontFamily"
    }
}
