// Translated from frameworks/minikin/libs/minikin/Hyphenator.cpp (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2015 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package minikin

internal class HyphenatorRust : Hyphenator {
    constructor(patternData: ByteArray, dataSize: Int, minPrefix: Int, minSuffix: Int, locale: String) : super() {
        TODO("T1")
    }

    constructor(path: String, minPrefix: Int, minSuffix: Int, locale: String) : super() { TODO("T1") }

    override fun hyphenate(word: U16StringPiece, out: Array<HyphenationType>) { TODO("T1") }

    override fun ensure_initialized(): Boolean = TODO("T1")

    // Divergence: The Rust algorithm is translated within the Kotlin/Wasm module.
    private val mHyphenator: RustHyphenator
        get() = TODO("T1")
}
