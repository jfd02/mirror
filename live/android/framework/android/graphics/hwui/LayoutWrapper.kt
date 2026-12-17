// Translated from frameworks/base/libs/hwui/jni/text/TextShaper.cpp (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2020 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.graphics.hwui

import minikin.Font
import minikin.Layout

class LayoutWrapper {
    constructor(layout: Layout, ascent: Float, descent: Float) { TODO("T2") }

    constructor(
        layout: Layout, ascent: Float, descent: Float, fonts: MutableList<Font>, fontIds: IntArray,
    ) { TODO("T2") }

    var layout: Layout
        get() = TODO("T2")
        set(value) { TODO("T2") }
    var ascent: Float
        get() = TODO("T2")
        set(value) { TODO("T2") }
    var descent: Float
        get() = TODO("T2")
        set(value) { TODO("T2") }
    var fonts: MutableList<Font>
        get() = TODO("T2")
        set(value) { TODO("T2") }

    // One font index per glyph.
    var fontIds: IntArray
        get() = TODO("T2")
        set(value) { TODO("T2") }
}
