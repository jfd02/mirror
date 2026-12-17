/*
 * Copyright (c) 1995, 2023, Oracle and/or its affiliates. All rights reserved.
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

import java.nio.charset.Charset

object URLEncoder {
    fun encode(s: String): String = encode(s, Charset.defaultCharset())
    fun encode(s: String, enc: String?): String = encode(s, formCharset(enc ?: throw NullPointerException("charsetName")))

    fun encode(s: String, charset: Charset?): String {
        val encoding = charset ?: throw NullPointerException("charset")
        if (s.all { it.formSafe() && it != ' ' }) return s
        return buildString {
            var index = 0
            while (index < s.length) {
                val next = s[index]
                if (next.formSafe()) {
                    append(if (next == ' ') '+' else next)
                    index++
                } else {
                    val start = index++
                    while (index < s.length && !s[index].formSafe()) index++
                    for (byte in encodeFormBytes(s.substring(start, index), encoding)) {
                        append('%').append(hex[byte.toInt() ushr 4 and 15]).append(hex[byte.toInt() and 15])
                    }
                }
            }
        }
    }

    private val hex = "0123456789ABCDEF"
    private fun Char.formSafe() = this in 'a'..'z' || this in 'A'..'Z' || this in '0'..'9' || this in " -_.*"
}
