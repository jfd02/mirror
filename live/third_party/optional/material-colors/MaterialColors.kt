// Adapted from Material Components for Android 1.14.0, MaterialColors.java and ColorRoles.java.
// Copyright (C) 2018 The Android Open Source Project
// Copyright (C) 2021 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package com.google.android.material.color

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.materialkolor.blend.Blend
import com.materialkolor.hct.Hct

class ColorRoles internal constructor(
    val accent: Int,
    val onAccent: Int,
    val accentContainer: Int,
    val onAccentContainer: Int,
)

object MaterialColors {
    fun isColorLight(color: Int): Boolean = color != 0 && Color(color).luminance() > 0.5f

    fun harmonize(colorToHarmonize: Int, colorToHarmonizeWith: Int): Int =
        Blend.harmonize(colorToHarmonize, colorToHarmonizeWith)

    fun getColorRoles(context: Context, color: Int): ColorRoles =
        getColorRoles(color, context.theme.booleanAttribute("isLightTheme") ?: true)

    fun getColorRoles(color: Int, isLightTheme: Boolean): ColorRoles {
        val hct = Hct.fromInt(color)
        fun role(tone: Double): Int = Hct.from(hct.hue, hct.chroma, tone).toInt()
        return if (isLightTheme) {
            ColorRoles(role(40.0), role(100.0), role(90.0), role(10.0))
        } else {
            ColorRoles(role(80.0), role(20.0), role(30.0), role(90.0))
        }
    }
}

object DynamicColors {
    // Material 1.14.0 supports all devices from T. Our API 37 host never needs
    // the device-specific Android 12 manufacturer allowlist.
    fun isDynamicColorAvailable(): Boolean = android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU
}
