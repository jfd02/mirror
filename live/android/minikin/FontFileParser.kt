// Translated from frameworks/minikin/include/minikin/FontFileParser.h (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2021 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package minikin

class FontFileParser {
    constructor(buffer: ByteArray, size: Int, index: Int) { TODO("T1") }

    constructor(face: HbFaceUniquePtr) { TODO("T1") }

    constructor(font: HbFontUniquePtr) { TODO("T1") }

    fun getFontRevision(): Int? = TODO("T1")

    fun getPostScriptName(): String? = TODO("T1")

    fun isPostScriptType1Font(): Boolean? = TODO("T1")

    private var mFace: HbFaceUniquePtr
        get() = TODO("T1")
        set(value) { TODO("T1") }

    companion object {
        protected fun analyzeFontRevision(
            head_data: ByteArray,
            head_size: Int,
            out: IntArray,
        ): Boolean = TODO("T1")

        protected fun checkPSName(psName: String): Boolean = TODO("T1")

        private fun makeHbFace(buffer: ByteArray, size: Int, index: Int): HbFaceUniquePtr = TODO("T1")
    }
}
