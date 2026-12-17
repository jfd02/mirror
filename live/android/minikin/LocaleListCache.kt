// Translated from frameworks/minikin/libs/minikin/LocaleListCache.h (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2015 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package minikin

class LocaleListCache {
    private class LocaleVectorHash {
        fun invoke(locales: MutableList<Locale>): Int = TODO("T1")
    }

    private constructor() { TODO("T1") }

    private fun getIdInternal(locales: String): Int = TODO("T1")

    private fun getIdInternal(locales: MutableList<Locale>): Int = TODO("T1")

    private fun readFromInternal(reader: BufferReader): Int = TODO("T1")

    private fun writeToInternal(writer: BufferWriter, id: Int) { TODO("T1") }

    private fun getByIdInternal(id: Int): LocaleList = TODO("T1")

    private var mLocaleLists: MutableList<LocaleList>
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mLocaleListLookupTable: MutableMap<MutableList<Locale>, Int>
        get() = TODO("T1")
        set(value) { TODO("T1") }

    private var mLocaleListStringCache: MutableMap<String, Int>
        get() = TODO("T1")
        set(value) { TODO("T1") }

    companion object {
        const val kInvalidListId: Int = -1

        fun getId(locales: String): Int = TODO("T1")

        fun readFrom(reader: BufferReader): Int = TODO("T1")

        fun writeTo(writer: BufferWriter, id: Int) { TODO("T1") }

        fun getById(id: Int): LocaleList = TODO("T1")

        private fun getInstance(): LocaleListCache = TODO("T1")
    }
}
