// Translated from frameworks/base/libs/hwui/hwui/DrawTextFunctor.h (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2023 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.graphics.hwui

import minikin.*

const val kHighContrastTextBorderWidth: Float = 4.00f

const val kHighContrastTextBorderWidthFactor: Float = 0.02f

fun drawStroke(
    left: Float,
    right: Float,
    top: Float,
    thickness: Float,
    paint: Paint,
    canvas: Canvas,
) { TODO("T2") }

fun simplifyPaint(color: org.jetbrains.skia.Color4f, paint: Paint) { TODO("T2") }

fun shouldDarkenTextForHighContrast(lab: Lab): Boolean = TODO("T2")

fun adjustHighContrastInnerTextColor(lab: Lab) { TODO("T2") }

class DrawTextFunctor {
    constructor(
        layout: Layout,
        canvas: Canvas,
        paint: Paint,
        x: Float,
        y: Float,
        totalAdvance: Float,
    ) { TODO("T2") }

    fun invoke(start: Int, end: Int) { TODO("T2") }

    fun getUnderlinePosition(): Float = TODO("T2")

    fun getUnderlineThickness(): Float = TODO("T2")

    private val layout: Layout
        get() = TODO("T2")

    private var canvas: Canvas
        get() = TODO("T2")
        set(value) { TODO("T2") }

    private val paint: Paint
        get() = TODO("T2")

    private var x: Float
        get() = TODO("T2")
        set(value) { TODO("T2") }

    private var y: Float
        get() = TODO("T2")
        set(value) { TODO("T2") }

    private var totalAdvance: Float
        get() = TODO("T2")
        set(value) { TODO("T2") }

    private var underlinePosition: Float
        get() = TODO("T2")
        set(value) { TODO("T2") }

    private var underlineThickness: Float
        get() = TODO("T2")
        set(value) { TODO("T2") }
}
