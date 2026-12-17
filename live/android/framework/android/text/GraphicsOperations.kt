// Translated from frameworks/base/core/java/android/text/GraphicsOperations.java
// (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2008 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.text

import android.graphics.BaseCanvas
import android.graphics.Paint

interface GraphicsOperations : CharSequence {
    fun drawText(c: BaseCanvas, start: Int, end: Int, x: Float, y: Float, p: Paint)

    fun drawTextRun(
        c: BaseCanvas,
        start: Int,
        end: Int,
        contextStart: Int,
        contextEnd: Int,
        x: Float,
        y: Float,
        isRtl: Boolean,
        p: Paint,
    )

    fun measureText(start: Int, end: Int, p: Paint): Float

    fun getTextWidths(start: Int, end: Int, widths: FloatArray, p: Paint): Int

    fun getTextRunAdvances(
        start: Int,
        end: Int,
        contextStart: Int,
        contextEnd: Int,
        isRtl: Boolean,
        advances: FloatArray?,
        advancesIndex: Int,
        paint: Paint,
    ): Float

    fun getTextRunCursor(
        contextStart: Int,
        contextEnd: Int,
        isRtl: Boolean,
        offset: Int,
        cursorOpt: Int,
        p: Paint,
    ): Int
}
