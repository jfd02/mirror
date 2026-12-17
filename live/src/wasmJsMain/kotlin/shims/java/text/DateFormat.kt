/*
 * Copyright (c) 1996, 2023, Oracle and/or its affiliates. All rights reserved.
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

/*
 * (C) Copyright Taligent, Inc. 1996 - All Rights Reserved
 * (C) Copyright IBM Corp. 1996 - All Rights Reserved
 *
 *   The original version of this source code and documentation is copyrighted
 * and owned by Taligent, Inc., a wholly-owned subsidiary of IBM. These
 * materials are provided under terms of a License Agreement between Taligent
 * and Sun. This technology is protected by multiple US and International
 * patents. This notice and attribution to Taligent may not be removed.
 *   Taligent is a registered trademark of Taligent, Inc.
 *
 */

package java.text

import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

abstract class DateFormat {
    open var calendar: Calendar = Calendar.getInstance()
    var timeZone: TimeZone
        get() = calendar.timeZone
        set(zone) { calendar.timeZone = zone }
    var isLenient: Boolean
        get() = calendar.isLenient
        set(value) { calendar.isLenient = value }

    abstract fun format(date: Date): String
    fun format(millis: Long): String = format(Date(millis))
    fun format(value: Any): String = when (value) {
        is Date -> format(value)
        is Number -> format(value.toLong())
        else -> throw IllegalArgumentException("Cannot format given Object as a Date")
    }

    abstract fun parse(source: String, pos: ParsePosition): Date?
    fun parse(source: String): Date {
        val position = ParsePosition(0)
        return parse(source, position) ?: throw ParseException("Unparseable date: \"$source\"", position.errorIndex)
    }

    companion object {
        const val FULL = 0
        const val LONG = 1
        const val MEDIUM = 2
        const val SHORT = 3
        const val DEFAULT = MEDIUM

        private fun style(value: Int): Int {
            require(value in FULL..SHORT) { "Illegal style: $value" }
            return value
        }

        fun getInstance(): DateFormat = getDateTimeInstance(SHORT, SHORT)
        fun getDateInstance(style: Int = DEFAULT, locale: Locale = Locale.getDefault(Locale.Category.FORMAT)): DateFormat =
            SimpleDateFormat(localeRow(legacyPatterns, locale)[style(style)], locale)
        fun getTimeInstance(style: Int = DEFAULT, locale: Locale = Locale.getDefault(Locale.Category.FORMAT)): DateFormat =
            SimpleDateFormat(localeRow(legacyPatterns, locale)[4 + style(style)], locale)
        fun getDateTimeInstance(
            dateStyle: Int = DEFAULT,
            timeStyle: Int = DEFAULT,
            locale: Locale = Locale.getDefault(Locale.Category.FORMAT),
        ): DateFormat = SimpleDateFormat(localeRow(legacyPatterns, locale)[8 + style(dateStyle) * 4 + style(timeStyle)], locale)
    }
}

class ParsePosition(var index: Int) {
    var errorIndex: Int = -1
    override fun equals(other: Any?): Boolean = other is ParsePosition && index == other.index && errorIndex == other.errorIndex
    override fun hashCode(): Int = (errorIndex shl 16) or index
}

internal fun localeRow(rows: Map<String, List<String>>, locale: Locale): List<String> {
    var tag = locale.toLanguageTag().ifEmpty { "und" }
    while (tag.isNotEmpty()) {
        rows[tag]?.let { return it }
        tag = tag.substringBeforeLast('-', "")
    }
    return rows.getValue("und")
}

internal fun legacyNamesFor(id: String, locale: Locale): List<String>? {
    var tag = locale.toLanguageTag()
    while (tag.isNotEmpty()) {
        legacyZoneOverrides["$tag/$id"]?.let { return it }
        tag = tag.substringBeforeLast('-', "")
    }
    return legacyZoneNames[id]
}
