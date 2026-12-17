// Translated from frameworks/minikin/libs/minikin/LayoutContext.h (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2025 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package minikin

typealias ScriptExtentCache = MutableMap<Int, MinikinExtent>

class LayoutContext {
    var scriptExtentCache: MutableMap<MinikinFont, ScriptExtentCache>
        get() = TODO("T1")
        set(value) { TODO("T1") }

    var extentCache: MutableMap<MinikinFont, MinikinExtent>
        get() = TODO("T1")
        set(value) { TODO("T1") }
}
