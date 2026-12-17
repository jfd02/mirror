/*
 * Copyright 2007 ZXing authors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.google.zxing.common

class BitMatrix(val width: Int, val height: Int = width) {
    init { require(width > 0 && height > 0) { "Both dimensions must be greater than 0" } }
    val rowSize = (width + 31) / 32
    private val bits = IntArray(rowSize * height)

    operator fun get(x: Int, y: Int): Boolean = (bits[y * rowSize + x / 32] and (1 shl (x and 31))) != 0

    fun set(x: Int, y: Int) {
        val offset = y * rowSize + x / 32
        bits[offset] = bits[offset] or (1 shl (x and 31))
    }

    fun unset(x: Int, y: Int) {
        val offset = y * rowSize + x / 32
        bits[offset] = bits[offset] and (1 shl (x and 31)).inv()
    }

    fun flip(x: Int, y: Int) {
        val offset = y * rowSize + x / 32
        bits[offset] = bits[offset] xor (1 shl (x and 31))
    }

    fun clear() { bits.fill(0) }

    fun setRegion(left: Int, top: Int, width: Int, height: Int) {
        require(top >= 0 && left >= 0) { "Left and top must be nonnegative" }
        require(height >= 1 && width >= 1) { "Height and width must be at least 1" }
        val right = left + width
        val bottom = top + height
        require(bottom <= this.height && right <= this.width) { "The region must fit inside the matrix" }
        for (y in top until bottom) for (x in left until right) set(x, y)
    }

    fun toString(setString: String, unsetString: String, lineSeparator: String = "\n"): String = buildString {
        for (y in 0 until height) {
            for (x in 0 until width) append(if (this@BitMatrix[x, y]) setString else unsetString)
            append(lineSeparator)
        }
    }

    override fun toString(): String = toString("X ", "  ")
    override fun equals(other: Any?): Boolean =
        other is BitMatrix && width == other.width && height == other.height && bits.contentEquals(other.bits)

    override fun hashCode(): Int = ((width * 31 + width) * 31 + height) * 31 * 31 +
        rowSize * 31 + bits.contentHashCode()
}
