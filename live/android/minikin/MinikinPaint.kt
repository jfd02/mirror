// Translated from frameworks/minikin/include/minikin/MinikinPaint.h (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2013 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package minikin

enum class MinikinFontFlags(val value: Int) {
    Embolden_Shift(0),
    LinearMetrics_Shift(1),
    Subpixel_Shift(2),
    EmbeddedBitmaps_Shift(3),
    ForceAutoHinting_Shift(4),
    Embolden_Flag(1),
    LinearMetrics_Flag(2),
    Subpixel_Flag(4),
    EmbeddedBitmaps_Flag(8),
    ForceAutoHinting_Flag(16),
}

class MinikinPaint {
    constructor(font: FontCollection) { TODO("T1") }

    var size: Float
        get() = TODO("T1")
        set(value) { TODO("T1") }

    var scaleX: Float
        get() = TODO("T1")
        set(value) { TODO("T1") }

    var skewX: Float
        get() = TODO("T1")
        set(value) { TODO("T1") }

    var letterSpacing: Float
        get() = TODO("T1")
        set(value) { TODO("T1") }

    var wordSpacing: Float
        get() = TODO("T1")
        set(value) { TODO("T1") }

    var fontFlags: Int
        get() = TODO("T1")
        set(value) { TODO("T1") }

    var localeListId: Int
        get() = TODO("T1")
        set(value) { TODO("T1") }

    var fontStyle: FontStyle
        get() = TODO("T1")
        set(value) { TODO("T1") }

    var familyVariant: FamilyVariant
        get() = TODO("T1")
        set(value) { TODO("T1") }

    var verticalText: Boolean
        get() = TODO("T1")
        set(value) { TODO("T1") }

    var fontFeatureSettings: MutableList<FontFeature>
        get() = TODO("T1")
        set(value) { TODO("T1") }

    var font: FontCollection
        get() = TODO("T1")
        set(value) { TODO("T1") }

    var fontVariationSettings: VariationSettings
        get() = TODO("T1")
        set(value) { TODO("T1") }

    fun copyFrom(paint: MinikinPaint) { TODO("T1") }

    constructor(arg0: MinikinPaint) { TODO("T1") }

    fun assign(arg0: MinikinPaint): MinikinPaint = TODO("T1")

    fun getLetterSpacingInPx(): Float = TODO("T1")

    override fun equals(other: Any?): Boolean = TODO("T1")

    fun hash(): Int = TODO("T1")
}
