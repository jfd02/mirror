// Translated from frameworks/minikin/libs/minikin/Hyphenator.cpp (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2015 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package minikin

internal class Header {
    var magic: Int
        get() = TODO("T1")
        set(value) { TODO("T1") }

    var version: Int
        get() = TODO("T1")
        set(value) { TODO("T1") }

    var alphabet_offset: Int
        get() = TODO("T1")
        set(value) { TODO("T1") }

    var trie_offset: Int
        get() = TODO("T1")
        set(value) { TODO("T1") }

    var pattern_offset: Int
        get() = TODO("T1")
        set(value) { TODO("T1") }

    var file_size: Int
        get() = TODO("T1")
        set(value) { TODO("T1") }

    fun bytes(): ByteArray = TODO("T1")

    fun alphabetVersion(): Int = TODO("T1")

    fun alphabetTable0(): AlphabetTable0 = TODO("T1")

    fun alphabetTable1(): AlphabetTable1 = TODO("T1")

    fun trieTable(): Trie = TODO("T1")

    fun patternTable(): Pattern = TODO("T1")
}
