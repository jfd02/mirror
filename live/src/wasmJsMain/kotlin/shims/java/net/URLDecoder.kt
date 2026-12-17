/*
 * Copyright (c) 1998, 2023, Oracle and/or its affiliates. All rights reserved.
 * DO NOT ALTER OR REMOVE COPYRIGHT NOTICES OR THIS FILE HEADER.
 *
 * This code is free software; you can redistribute it and/or modify it
 * under the terms of the GNU General Public License version 2 only, as
 * published by the Free Software Foundation.  Oracle designates this
 * particular file as subject to the "Classpath" exception as provided
 * by Oracle in the LICENSE file that accompanied this code.
 *
 * This code is distributed in the hope that it will be useful, but WITHOUT
 * ANY WARRANTY; without even the implied warranty of MERCHANTABILITY or
 * FITNESS FOR A PARTICULAR PURPOSE.  See the GNU General Public License
 * version 2 for more details (a copy is included in the LICENSE file that
 * accompanied this code).
 *
 * You should have received a copy of the GNU General Public License version
 * 2 along with this work; if not, write to the Free Software Foundation,
 * Inc., 51 Franklin St, Fifth Floor, Boston, MA 02110-1301 USA.
 *
 * Please contact Oracle, 500 Oracle Parkway, Redwood Shores, CA 94065 USA
 * or visit www.oracle.com if you need additional information or have any
 * questions.
 */

package java.net

import java.io.UnsupportedEncodingException
import java.nio.charset.Charset

object URLDecoder {
    fun decode(s: String): String = decode(s, Charset.defaultCharset())

    fun decode(s: String, enc: String?): String {
        if ((enc ?: throw NullPointerException()).isEmpty()) {
            throw UnsupportedEncodingException("URLDecoder: empty string enc parameter")
        }
        return decode(s, formCharset(enc))
    }

    fun decode(s: String, charset: Charset?): String {
        val encoding = charset ?: throw NullPointerException("Charset")
        if ('%' !in s && '+' !in s) return s
        return buildString {
            var index = 0
            var escapes: ByteArray? = null
            while (index < s.length) {
                when (val char = s[index]) {
                    '+' -> {
                        append(' ')
                        index++
                    }
                    '%' -> {
                        val bytes = escapes ?: ByteArray((s.length - index) / 3).also { escapes = it }
                        var size = 0
                        while (s.getOrNull(index) == '%') {
                            if (s.length - index < 3) {
                                throw IllegalArgumentException("URLDecoder: Incomplete trailing escape (%) pattern")
                            }
                            val first = s[index + 1]
                            val high = if (first == '+' || first == '-') 0 else first.digitToIntOrNull(16)
                                ?: invalidEscape(s, index, 0)
                            val low = s[index + 2].digitToIntOrNull(16) ?: invalidEscape(s, index, 1)
                            if (first == '-' && low != 0) {
                                throw IllegalArgumentException("URLDecoder: Illegal hex characters in escape (%) pattern - negative value")
                            }
                            bytes[size++] = (high * 16 + low).toByte()
                            index += 3
                        }
                        append(decodeFormBytes(bytes, size, encoding))
                    }
                    else -> {
                        append(char)
                        index++
                    }
                }
            }
        }
    }

    private fun invalidEscape(value: String, offset: Int, digit: Int): Nothing = throw IllegalArgumentException(
        "URLDecoder: Illegal hex characters in escape (%) pattern - Error at index $digit in: \"${value.substring(offset + 1, offset + 3)}\"",
    )
}
