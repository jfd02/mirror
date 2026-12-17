// Based on frameworks/base/graphics/java/android/graphics/drawable/ColorDrawable.java (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2008 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.graphics.drawable

import android.graphics.Canvas
import android.graphics.Paint

class ColorDrawable(color: Int = 0) : Drawable() {
    private val paint = Paint().apply { this.color = color }

    var color: Int
        get() = paint.color
        set(value) { paint.color = value }

    override fun draw(canvas: Canvas) {
        canvas.drawRect(bounds.left.toFloat(), bounds.top.toFloat(), bounds.right.toFloat(), bounds.bottom.toFloat(), paint)
    }
}
