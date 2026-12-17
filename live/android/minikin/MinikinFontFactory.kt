// Translated from frameworks/minikin/include/minikin/MinikinFontFactory.h (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2022 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package minikin

abstract class MinikinFontFactory {
    constructor() { TODO("T1") }

    abstract fun create(reader: BufferReader): MinikinFont

    abstract fun skip(reader: BufferReader)

    abstract fun write(writer: BufferWriter, minikinFont: MinikinFont)

    companion object {
        fun getInstance(): MinikinFontFactory = TODO("T1")

        fun setInstance(factory: MinikinFontFactory) { TODO("T1") }
    }
}
