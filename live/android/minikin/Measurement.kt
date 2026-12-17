// Translated from frameworks/minikin/include/minikin/Measurement.h (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2015 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package minikin

fun getRunAdvance(advances: FloatArray?, buf: CharArray, start: Int, count: Int, offset: Int): Float = TODO("T1")

fun distributeAdvances(advances: FloatArray, buf: CharArray, start: Int, count: Int) { TODO("T1") }

fun getOffsetForAdvance(
    advances: FloatArray,
    buf: CharArray,
    start: Int,
    count: Int,
    advance: Float,
): Int = TODO("T1")

fun getBounds(
    str: U16StringPiece,
    range: Range,
    bidiFlags: Bidi,
    paint: MinikinPaint,
    startHyphen: StartHyphenEdit,
    endHyphen: EndHyphenEdit,
    out: MinikinRect,
) { TODO("T1") }

fun getFontExtent(
    str: U16StringPiece,
    range: Range,
    bidiFlags: Bidi,
    paint: MinikinPaint,
): MinikinExtent = TODO("T1")
