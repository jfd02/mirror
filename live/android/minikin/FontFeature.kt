// Translated from frameworks/minikin/include/minikin/FontFeature.h (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2021 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package minikin

class FontFeature {
    var tag: Int
        get() = TODO("T1")
        set(value) { TODO("T1") }

    var value: Int
        get() = TODO("T1")
        set(value) { TODO("T1") }

    companion object {
        fun parse(fontFeatureString: String): MutableList<FontFeature> = TODO("T1")
    }
}

fun cleanAndAddDefaultFontFeatures(features: MinikinPaint): MutableList<FontFeature> = TODO("T1")

fun equals(l: FontFeature, r: FontFeature): Boolean = TODO("T1")

fun notEquals(l: FontFeature, r: FontFeature): Boolean = TODO("T1")
