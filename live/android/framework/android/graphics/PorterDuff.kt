// Translated from frameworks/base/graphics/java/android/graphics/PorterDuff.java
// (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2006 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.graphics

open class PorterDuff {
    enum class Mode(val nativeInt: Int) {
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
        DARKEN(16),
        LIGHTEN(17),
        MULTIPLY(13),
        SCREEN(14),
        ADD(12),
        OVERLAY(15),
    }

    companion object {
        fun modeToInt(mode: Mode): Int = mode.nativeInt

        fun intToMode(`val`: Int): Mode =
            Mode.entries.firstOrNull { it.nativeInt == `val` } ?: Mode.CLEAR
    }
}
