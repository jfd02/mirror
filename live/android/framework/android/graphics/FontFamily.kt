// Translated from frameworks/base/graphics/java/android/graphics/FontFamily.java
// (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2014 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.graphics

import libcore.util.NativeAllocationRegistry
import android.graphics.fonts.Font
import android.graphics.fonts.FontVariationAxis
import android.graphics.natives.LegacyFontFamilyNatives
import java.io.IOException
import java.nio.ByteBuffer

open class FontFamily {
    private val releaseBuilder: () -> Unit
    var mNativePtr: Long = 0L
    private var mBuilderPtr: Long

    constructor() {
        mBuilderPtr = nInitBuilder(null, 0)
        releaseBuilder = NativeAllocationRegistry.register(this, mBuilderPtr, nGetBuilderReleaseFunc())
    }

    constructor(langs: Array<String>?, variant: Int) {
        val langsString =
            when {
                langs.isNullOrEmpty() -> null
                langs.size == 1 -> langs[0]
                else -> langs.joinToString(",")
            }
        mBuilderPtr = nInitBuilder(langsString, variant)
        releaseBuilder = NativeAllocationRegistry.register(this, mBuilderPtr, nGetBuilderReleaseFunc())
    }

    open fun freeze(): Boolean {
        check(mBuilderPtr != 0L) { "This FontFamily is already frozen" }
        mNativePtr = nCreateFamily(mBuilderPtr)
        releaseBuilder()
        mBuilderPtr = 0L
        NativeAllocationRegistry.register(this, mNativePtr, nGetFamilyReleaseFunc())
        return mNativePtr != 0L
    }

    open fun abortCreation() {
        check(mBuilderPtr != 0L) { "This FontFamily is already frozen or abandoned" }
        releaseBuilder()
        mBuilderPtr = 0L
    }

    open fun addFont(
        path: String,
        ttcIndex: Int,
        axes: Array<FontVariationAxis>?,
        weight: Int,
        italic: Int,
    ): Boolean {
        check(mBuilderPtr != 0L) { "Unable to call addFont after freezing." }
        try {
            // Divergence: the browser reads preloaded buffers through VirtualFiles.
            val fontBuffer = Font.readBuffer(path)
            for (axis in axes.orEmpty()) {
                nAddAxisValue(mBuilderPtr, axis.openTypeTagValue, axis.styleValue)
            }
            return nAddFont(mBuilderPtr, fontBuffer, ttcIndex, weight, italic)
        } catch (e: IOException) {
            return false
        }
    }

    open fun addFontFromBuffer(
        font: ByteBuffer,
        ttcIndex: Int,
        axes: Array<FontVariationAxis>?,
        weight: Int,
        italic: Int,
    ): Boolean {
        check(mBuilderPtr != 0L) { "Unable to call addFontWeightStyle after freezing." }
        for (axis in axes.orEmpty()) {
            nAddAxisValue(mBuilderPtr, axis.openTypeTagValue, axis.styleValue)
        }
        return nAddFontWeightStyle(mBuilderPtr, font, ttcIndex, weight, italic)
    }

    companion object {
        private fun nInitBuilder(langs: String?, variant: Int): Long =
            LegacyFontFamilyNatives.nInitBuilder(langs, variant)

        private fun nCreateFamily(mBuilderPtr: Long): Long =
            LegacyFontFamilyNatives.nCreateFamily(mBuilderPtr)

        private fun nGetBuilderReleaseFunc(): Long =
            LegacyFontFamilyNatives.nGetBuilderReleaseFunc()

        private fun nGetFamilyReleaseFunc(): Long = LegacyFontFamilyNatives.nGetFamilyReleaseFunc()

        private fun nAddFont(
            builderPtr: Long,
            font: ByteBuffer,
            ttcIndex: Int,
            weight: Int,
            isItalic: Int,
        ): Boolean = LegacyFontFamilyNatives.nAddFont(builderPtr, font, ttcIndex, weight, isItalic)

        private fun nAddFontWeightStyle(
            builderPtr: Long,
            font: ByteBuffer,
            ttcIndex: Int,
            weight: Int,
            isItalic: Int,
        ): Boolean =
            LegacyFontFamilyNatives.nAddFontWeightStyle(
                builderPtr,
                font,
                ttcIndex,
                weight,
                isItalic,
            )

        private fun nAddAxisValue(builderPtr: Long, tag: Int, value: Float) =
            LegacyFontFamilyNatives.nAddAxisValue(builderPtr, tag, value)

        private var TAG: String = "FontFamily"
    }
}
