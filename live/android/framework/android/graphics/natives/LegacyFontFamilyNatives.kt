// Translated from frameworks/base/graphics/java/android/graphics/FontFamily.java
// (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2014 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.graphics.natives

import libcore.util.NativeAllocationRegistry
import android.graphics.natives.wasm.*
import java.nio.ByteBuffer

object LegacyFontFamilyNatives {
    fun nInitBuilder(langs: String?, variant: Int): Long = FrameworkFonts.newLegacyFamily(langs, variant)

    fun nCreateFamily(mBuilderPtr: Long): Long = FrameworkFonts.buildLegacyFamily(mBuilderPtr)

    private val builderFinalizer = NativeAllocationRegistry.finalizer(FrameworkFonts::releaseLegacyFamilyBuilder)

    fun nGetBuilderReleaseFunc(): Long = builderFinalizer

    fun nGetFamilyReleaseFunc(): Long = FontFamilyBuilderNatives.nGetReleaseNativeFamily()

    fun nAddFont(
        builderPtr: Long,
        font: ByteBuffer,
        ttcIndex: Int,
        weight: Int,
        isItalic: Int,
    ): Boolean = FrameworkFonts.addLegacyFont(builderPtr, font, ttcIndex, weight, isItalic)

    fun nAddFontWeightStyle(
        builderPtr: Long,
        font: ByteBuffer,
        ttcIndex: Int,
        weight: Int,
        isItalic: Int,
    ): Boolean = FrameworkFonts.addLegacyFont(builderPtr, font, ttcIndex, weight, isItalic)

    fun nAddAxisValue(builderPtr: Long, tag: Int, value: Float): Unit =
        FrameworkFonts.addLegacyAxis(builderPtr, tag, value)
}
