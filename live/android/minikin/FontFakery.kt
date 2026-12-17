// Translated from frameworks/minikin/include/minikin/FontFakery.h (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2024 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package minikin

class FontFakery {
    constructor() { TODO("T1") }

    constructor(fakeBold: Boolean, fakeItalic: Boolean) { TODO("T1") }

    constructor(fakeBold: Boolean, fakeItalic: Boolean, wghtAdjustment: Short, italAdjustment: Byte) { TODO("T1") }

    constructor(fakeBold: Boolean, fakeItalic: Boolean, variationSettings: VariationSettings) { TODO("T1") }

    constructor(
        fakeBold: Boolean,
        fakeItalic: Boolean,
        wghtAdjustment: Short,
        italAdjustment: Byte,
        variationSettings: VariationSettings,
    ) { TODO("T1") }

    fun isFakeBold(): Boolean = TODO("T1")

    fun isFakeItalic(): Boolean = TODO("T1")

    fun hasAdjustment(): Boolean = TODO("T1")

    fun hasWghtAdjustment(): Boolean = TODO("T1")

    fun hasItalAdjustment(): Boolean = TODO("T1")

    fun wghtAdjustment(): Short = TODO("T1")

    fun italAdjustment(): Byte = TODO("T1")

    fun bits(): Int = TODO("T1")

    fun variationSettings(): VariationSettings = TODO("T1")

    override fun equals(other: Any?): Boolean = TODO("T1")

    fun notEquals(o: FontFakery): Boolean = TODO("T1")

    private fun pack(
        isFakeBold: Boolean,
        isFakeItalic: Boolean,
        wghtAdjustment: Short,
        italAdjustment: Byte,
    ): Int = TODO("T1")

    private val mBits: Int
        get() = TODO("T1")

    private val mVariationSettings: VariationSettings
        get() = TODO("T1")

    companion object {
        private const val MASK_FAKE_BOLD: Int = 1

        private const val MASK_FAKE_ITALIC: Int = 1 shl 1

        private const val MASK_HAS_WGHT_ADJUSTMENT: Int = 1 shl 2

        private const val MASK_HAS_ITAL_ADJUSTMENT: Int = 1 shl 3

        private const val MASK_ITAL_ADJUSTMENT: Int = 1 shl 4

        private const val MASK_WGHT_ADJUSTMENT: Int = 0b1111111111 shl 5

        private const val WGHT_ADJUSTMENT_SHIFT: Int = 5
    }
}

fun merge(
    fvar: FVarTable,
    baseVS: VariationSettings,
    targetVS: VariationSettings,
    baseStyle: FontStyle,
    targetStyle: FontStyle,
): FontFakery = TODO("T1")
