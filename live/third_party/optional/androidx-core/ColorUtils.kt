// Adapted from androidx.core.graphics.ColorUtils.XYZToColor.
// Copyright 2015 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package androidx.core.graphics

import kotlin.math.pow
import kotlin.math.roundToInt

object ColorUtils {
    fun XYZToColor(x: Double, y: Double, z: Double): Int {
        val red = (x * 3.2406 - y * 1.5372 - z * 0.4986) / 100.0
        val green = (-x * 0.9689 + y * 1.8758 + z * 0.0415) / 100.0
        val blue = (x * 0.0557 - y * 0.2040 + z * 1.0570) / 100.0
        return 0xFF000000.toInt() or (component(red) shl 16) or (component(green) shl 8) or component(blue)
    }

    private fun component(linear: Double): Int {
        val srgb = if (linear > 0.0031308) 1.055 * linear.pow(1.0 / 2.4) - 0.055 else 12.92 * linear
        return (255 * srgb).roundToInt().coerceIn(0, 255)
    }
}
