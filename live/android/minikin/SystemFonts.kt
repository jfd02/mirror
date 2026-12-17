// Translated from frameworks/minikin/include/minikin/SystemFonts.h (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2018 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package minikin

class SystemFonts {
    protected constructor() { TODO("T1") }

    protected fun findFontCollectionInternal(familyName: String): FontCollection = TODO("T1")

    protected fun registerFallbackInternal(familyName: String, fc: FontCollection) { TODO("T1") }

    protected fun registerDefaultInternal(fc: FontCollection) { TODO("T1") }

    protected fun addFontMapInternal(collections: FontCollection) { TODO("T1") }

    protected fun getFontSetInternal(func: (MutableList<Font>) -> Unit) { TODO("T1") }

    private fun buildFontSetLocked() { TODO("T1") }

    private var mSystemFallbacks: MutableMap<String, FontCollection>
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mDefaultFallback: FontCollection
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mCollections: MutableList<FontCollection>
        get() = TODO("T1")
        set(value) { TODO("T1") }

    companion object {
        fun findFontCollection(familyName: String): FontCollection = TODO("T1")

        fun registerFallback(familyName: String, fc: FontCollection) { TODO("T1") }

        fun registerDefault(fc: FontCollection) { TODO("T1") }

        fun addFontMap(collections: FontCollection) { TODO("T1") }

        fun getFontSet(func: (MutableList<Font>) -> Unit) { TODO("T1") }

        private fun getInstance(): SystemFonts = TODO("T1")
    }
}
