// Translated from frameworks/base/core/java/android/text/AndroidCharacter.java (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2006 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.text

import android.graphics.natives.wasm.at_character_directionality
import android.graphics.natives.wasm.at_character_east_asian_width
import android.graphics.natives.wasm.at_character_mirror

open class AndroidCharacter {
    companion object {
        const val EAST_ASIAN_WIDTH_NEUTRAL: Int = 0

        const val EAST_ASIAN_WIDTH_AMBIGUOUS: Int = 1

        const val EAST_ASIAN_WIDTH_HALF_WIDTH: Int = 2

        const val EAST_ASIAN_WIDTH_FULL_WIDTH: Int = 3

        const val EAST_ASIAN_WIDTH_NARROW: Int = 4

        const val EAST_ASIAN_WIDTH_WIDE: Int = 5

        fun getDirectionalities(src: CharArray, dest: ByteArray, count: Int) {
            if (count > src.size || count > dest.size) throw IndexOutOfBoundsException()
            if (count > 0) fillProperties(src, 0, count, dest, ::at_character_directionality)
        }

        fun getEastAsianWidth(input: Char): Int = at_character_east_asian_width(input.code)

        fun getEastAsianWidths(src: CharArray, start: Int, count: Int, dest: ByteArray) {
            checkSlice(src, start, count)
            if (count > dest.size) throw IndexOutOfBoundsException()
            fillProperties(src, start, count, dest, ::at_character_east_asian_width)
        }

        fun mirror(text: CharArray, start: Int, count: Int): Boolean {
            checkSlice(text, start, count)
            var changed = false
            for (i in start until start + count) {
                val old = text[i]
                val mirrored = getMirror(old)
                if (old != mirrored) {
                    text[i] = mirrored
                    changed = true
                }
            }
            return changed
        }

        fun getMirror(ch: Char): Char = at_character_mirror(ch.code).toChar()

        private fun checkSlice(src: CharArray, start: Int, count: Int) {
            if (start < 0 || count < 0 || start > src.size - count) throw IndexOutOfBoundsException()
        }

        private inline fun fillProperties(
            src: CharArray,
            start: Int,
            count: Int,
            dest: ByteArray,
            property: (Int) -> Int,
        ) {
            var i = 0
            while (i < count) {
                val high = src[start + i]
                val low = if (i + 1 < count) src[start + i + 1] else '\u0000'
                if (high.isHighSurrogate() && low.isLowSurrogate()) {
                    val codePoint = 0x10000 + ((high.code - 0xd800) shl 10) + (low.code - 0xdc00)
                    val value = property(codePoint).toByte()
                    dest[i++] = value
                    dest[i++] = value
                } else {
                    dest[i++] = property(high.code).toByte()
                }
            }
        }
    }
}
