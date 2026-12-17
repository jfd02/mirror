// Translated from frameworks/base/graphics/java/android/graphics/fonts/FontFamily.java
// (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2018 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.graphics.natives

import android.graphics.natives.wasm.*

object FontFamilyNatives {
    fun nGetFontSize(family: Long): Int = at_family_count(family.toInt())

    fun nGetFont(family: Long, i: Int): Long = at_family_font(family.toInt(), i).toLong()

    fun nGetLangTags(family: Long): String = readNativeUtf8(at_family_locales(family.toInt())).orEmpty()

    fun nGetVariant(family: Long): Int = at_family_variant(family.toInt())
}
