// Translated from frameworks/base/core/java/android/text/TextPaint.java (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2006 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.text

import android.graphics.Paint

open class TextPaint : Paint {
    var bgColor: Int = 0

    var baselineShift: Int = 0

    var linkColor: Int = 0

    var drawableState: IntArray? = null

    var density: Float = 1.0f

    var underlineColor: Int = 0

    private var mUnderlineThickness = 0f

    override var underlineThickness: Float
        get() = if (underlineColor != 0) mUnderlineThickness else super.underlineThickness
        set(value) {
            mUnderlineThickness = value
        }

    constructor() : super()

    constructor(flags: Int) : super(flags)

    constructor(p: Paint) : super(p)

    open fun `set`(tp: TextPaint) {
        super.set(tp)
        bgColor = tp.bgColor
        baselineShift = tp.baselineShift
        linkColor = tp.linkColor
        drawableState = tp.drawableState
        density = tp.density
        underlineColor = tp.underlineColor
        mUnderlineThickness = tp.mUnderlineThickness
    }

    open fun setUnderlineText(color: Int, thickness: Float) {
        underlineColor = color
        underlineThickness = thickness
    }
}
