// Translated from frameworks/base/graphics/java/android/graphics/fonts/FontFamily.java
// (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2018 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.graphics.natives

import libcore.util.NativeAllocationRegistry
import android.graphics.natives.wasm.*

object FontFamilyBuilderNatives {
    fun nInitBuilder(): Long = FrameworkFonts.newFamilyBuilder()

    fun nAddFont(builderPtr: Long, fontPtr: Long): Unit = FrameworkFonts.addFamilyFont(builderPtr, fontPtr)

    fun nBuild(
        builderPtr: Long,
        langTags: String?,
        variant: Int,
        isCustomFallback: Boolean,
        isDefaultFallback: Boolean,
        variableFamilyType: Int,
    ): Long =
        FrameworkFonts.buildFamily(builderPtr, langTags, variant, isCustomFallback, isDefaultFallback, variableFamilyType)

    private val finalizer = NativeAllocationRegistry.finalizer { at_family_release(it.toInt()) }

    fun nGetReleaseNativeFamily(): Long = finalizer
}
