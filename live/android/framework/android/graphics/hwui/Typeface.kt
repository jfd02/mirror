// Translated from frameworks/base/libs/hwui/hwui/Typeface.h (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2013 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.graphics.hwui

import minikin.*

const val RESOLVE_BY_FONT_TABLE: Int = -1

class Typeface {
    enum class Style(val value: Int) {
        kNormal(0),
        kBold(1),
        kItalic(2),
        kBoldItalic(3),
    }

    constructor(
        fc: FontCollection,
        style: FontStyle,
        apiStyle: Style,
        baseWeight: Int,
        isVariationInstance: Boolean,
    ) { TODO("T2") }

    fun getFontCollection(): FontCollection = TODO("T2")

    fun getFontStyle(): FontStyle = TODO("T2")

    fun getAPIStyle(): Style = TODO("T2")

    fun getBaseWeight(): Int = TODO("T2")

    fun isVariationInstance(): Boolean = TODO("T2")

    private var fFontCollection: FontCollection
        get() = TODO("T2")
        set(value) { TODO("T2") }

    private var fStyle: FontStyle
        get() = TODO("T2")
        set(value) { TODO("T2") }

    private var fAPIStyle: Style
        get() = TODO("T2")
        set(value) { TODO("T2") }

    private var fBaseWeight: Int
        get() = TODO("T2")
        set(value) { TODO("T2") }

    private var fIsVariationInstance: Boolean
        get() = TODO("T2")
        set(value) { TODO("T2") }

    companion object {
        fun resolveDefault(src: Typeface): Typeface = TODO("T2")

        fun createWithDifferentBaseWeight(src: Typeface, baseweight: Int): Typeface = TODO("T2")

        fun createRelative(src: Typeface, desiredStyle: Style): Typeface = TODO("T2")

        fun createAbsolute(base: Typeface, weight: Int, italic: Boolean): Typeface = TODO("T2")

        fun createFromTypefaceWithVariation(src: Typeface, variations: VariationSettings): Typeface = TODO("T2")

        fun createFromFamilies(
            families: MutableList<FontFamily>,
            weight: Int,
            italic: Int,
            fallback: Typeface,
        ): Typeface = TODO("T2")

        fun setDefault(face: Typeface) { TODO("T2") }

        fun setRobotoTypefaceForTest() { TODO("T2") }
    }
}
