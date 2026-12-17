// Translated from frameworks/base/graphics/java/android/graphics/BlendMode.java
// (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2018 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.graphics

enum class BlendMode(private val mode: Int) {
    CLEAR(0),
    SRC(1),
    DST(2),
    SRC_OVER(3),
    DST_OVER(4),
    SRC_IN(5),
    DST_IN(6),
    SRC_OUT(7),
    DST_OUT(8),
    SRC_ATOP(9),
    DST_ATOP(10),
    XOR(11),
    PLUS(12),
    MODULATE(13),
    SCREEN(14),
    OVERLAY(15),
    DARKEN(16),
    LIGHTEN(17),
    COLOR_DODGE(18),
    COLOR_BURN(19),
    HARD_LIGHT(20),
    SOFT_LIGHT(21),
    DIFFERENCE(22),
    EXCLUSION(23),
    MULTIPLY(24),
    HUE(25),
    SATURATION(26),
    COLOR(27),
    LUMINOSITY(28);

    private val mXfermode: PorterDuffXfermode =
        PorterDuffXfermode().also { it.porterDuffMode = mode }

    val xfermode: PorterDuffXfermode
        get() = mXfermode

    companion object {
        private val BLEND_MODES: Array<BlendMode> = entries.toTypedArray()

        fun fromValue(value: Int): BlendMode? = BLEND_MODES.getOrNull(value)

        fun toValue(mode: BlendMode): Int = mode.xfermode.porterDuffMode

        fun blendModeToPorterDuffMode(mode: BlendMode?): PorterDuff.Mode? =
            PorterDuff.Mode.entries.firstOrNull { it.nativeInt == mode?.mode }
    }
}
