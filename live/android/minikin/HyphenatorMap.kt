// Translated from frameworks/minikin/libs/minikin/HyphenatorMap.h (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2017 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package minikin

class HyphenatorMap {
    protected constructor() { TODO("T1") }

    protected fun addInternal(localeStr: String, hyphenator: Hyphenator) { TODO("T1") }

    protected fun addAliasInternal(fromLocaleStr: String, toLocaleStr: String) { TODO("T1") }

    protected fun lookupInternal(locale: Locale): Hyphenator = TODO("T1")

    private fun clearInternal() { TODO("T1") }

    private fun lookupByIdentifier(id: Long): Hyphenator = TODO("T1")

    private fun lookupBySubtag(locale: Locale, bits: SubtagBits): Hyphenator = TODO("T1")

    private val mSoftHyphenOnlyHyphenator: Hyphenator
        get() = TODO("T1")

    companion object {
        fun add(localeStr: String, hyphenator: Hyphenator) { TODO("T1") }

        fun addAlias(fromLocaleStr: String, toLocaleStr: String) { TODO("T1") }

        fun clear() { TODO("T1") }

        fun lookup(locale: Locale): Hyphenator = TODO("T1")

        private fun getInstance(): HyphenatorMap = TODO("T1")
    }
}
