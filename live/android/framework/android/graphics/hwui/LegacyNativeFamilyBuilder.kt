// Translated from frameworks/base/libs/hwui/jni/FontFamily.cpp (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2014 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.graphics.hwui

import minikin.FamilyVariant
import minikin.Font
import minikin.FontVariation

// Divergence: The legacy and current JNI builders both use NativeFamilyBuilder in separate C++ files.
class LegacyNativeFamilyBuilder {
    constructor(langId: Int, variant: Int) { TODO("T2") }

    val langId: Int
        get() = TODO("T2")
    val variant: FamilyVariant
        get() = TODO("T2")
    val fonts: MutableList<Font>
        get() = TODO("T2")
    val axes: MutableList<FontVariation>
        get() = TODO("T2")
}
