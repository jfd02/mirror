// Translated from frameworks/minikin/include/minikin/LineBreakStyle.h (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2022 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package minikin

enum class LineBreakStyle(val value: Int) {
    None(0),
    Loose(1),
    Normal(2),
    Strict(3),
    NoBreak(4),
    Auto(5),
}

enum class LineBreakWordStyle(val value: Int) {
    None(0),
    Phrase(1),
    Auto(2),
}
