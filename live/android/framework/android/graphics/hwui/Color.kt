// Translated from frameworks/base/libs/hwui/utils/Color.h (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2015 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.graphics.hwui

import org.jetbrains.skia.Color4f

class Lab {
    var L: Float
        get() = TODO("T2")
        set(value) { TODO("T2") }
    var a: Float
        get() = TODO("T2")
        set(value) { TODO("T2") }
    var b: Float
        get() = TODO("T2")
        set(value) { TODO("T2") }
}

fun sRGBToLab(color: Color4f): Lab = TODO("T2")
fun LabToSRGB(lab: Lab, alpha: Float): Color4f = TODO("T2")
