// Translated from frameworks/base/libs/hwui/hwui/BlurDrawLooper.h (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2021 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.graphics.hwui

import minikin.*

class BlurDrawLooper {
    fun <DrawProc> apply(paint: Paint, proc: DrawProc) { TODO("T2") }

    private val mColor: org.jetbrains.skia.Color4f
        get() = TODO("T2")

    private val mBlurSigma: Float
        get() = TODO("T2")

    private val mOffset: org.jetbrains.skia.Point
        get() = TODO("T2")

    private fun apply(paint: Paint): org.jetbrains.skia.Point = TODO("T2")

    private constructor(
        arg0: org.jetbrains.skia.Color4f,
        arg1: Float,
        arg2: org.jetbrains.skia.Point,
    ) { TODO("T2") }

    companion object {
        fun Make(
            arg0: org.jetbrains.skia.Color4f,
            arg1: org.jetbrains.skia.ColorSpace,
            blurSigma: Float,
            offset: org.jetbrains.skia.Point,
        ): BlurDrawLooper = TODO("T2")
    }
}
