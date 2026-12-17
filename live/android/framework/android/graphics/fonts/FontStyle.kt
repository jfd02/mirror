// Translated from frameworks/base/graphics/java/android/graphics/fonts/FontStyle.java
// (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2018 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.graphics.fonts

import com.android.internal.util.Preconditions

class FontStyle {
    private val mWeight: Int

    private val mSlant: Int

    constructor() {
        mWeight = FONT_WEIGHT_NORMAL
        mSlant = FONT_SLANT_UPRIGHT
    }

    constructor(weight: Int, slant: Int) {
        Preconditions.checkArgument(
            FONT_WEIGHT_MIN <= weight && weight <= FONT_WEIGHT_MAX,
            "weight value must be [" + FONT_WEIGHT_MIN + ", " + FONT_WEIGHT_MAX + "]",
        )
        Preconditions.checkArgument(
            slant == FONT_SLANT_UPRIGHT || slant == FONT_SLANT_ITALIC,
            "slant value must be FONT_SLANT_UPRIGHT or FONT_SLANT_UPRIGHT",
        )
        mWeight = weight
        mSlant = slant
    }

    val weight: Int
        get() = mWeight

    val slant: Int
        get() = mSlant

    fun getMatchScore(o: FontStyle): Int =
        kotlin.math.abs((weight - o.weight)) / 100 + ((if (slant == o.slant) 0 else 2))

    override fun equals(other: Any?): Boolean {
        if (other === this) {
            return true
        }
        if (other == null || !(other is FontStyle)) {
            return false
        }
        val fontStyle = (other as FontStyle)
        return fontStyle.mWeight == mWeight && fontStyle.mSlant == mSlant
    }

    override fun hashCode(): Int = intArrayOf(mWeight, mSlant).contentHashCode()

    override fun toString(): String = "FontStyle { weight=" + mWeight + ", slant=" + mSlant + "}"

    companion object {
        private const val TAG: String = "FontStyle"

        const val FONT_WEIGHT_UNSPECIFIED: Int = -1

        const val FONT_WEIGHT_MIN: Int = 1

        const val FONT_WEIGHT_THIN: Int = 100

        const val FONT_WEIGHT_EXTRA_LIGHT: Int = 200

        const val FONT_WEIGHT_LIGHT: Int = 300

        const val FONT_WEIGHT_NORMAL: Int = 400

        const val FONT_WEIGHT_MEDIUM: Int = 500

        const val FONT_WEIGHT_SEMI_BOLD: Int = 600

        const val FONT_WEIGHT_BOLD: Int = 700

        const val FONT_WEIGHT_EXTRA_BOLD: Int = 800

        const val FONT_WEIGHT_BLACK: Int = 900

        const val FONT_WEIGHT_MAX: Int = 1000

        const val FONT_SLANT_UPRIGHT: Int = 0

        const val FONT_SLANT_ITALIC: Int = 1
    }
}
