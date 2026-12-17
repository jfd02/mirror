/*
 * Copyright (c) 1996, 2022, Oracle and/or its affiliates. All rights reserved.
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
 * (C) Copyright IBM Corp. 1996-1998 - All Rights Reserved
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
import java.util.gmtOffset
import java.util.legacyDayOfWeek
import java.util.legacyEpochDay
import java.util.legacyFields
import java.util.legacyToInstant

class SimpleDateFormat(pattern: String, private val locale: Locale) : DateFormat() {
    constructor(pattern: String) : this(pattern, Locale.getDefault(Locale.Category.FORMAT))
    constructor(pattern: String, symbols: DateFormatSymbols) : this(pattern) { dateFormatSymbols = symbols }
    constructor() : this(Locale.getDefault(Locale.Category.FORMAT))
    private constructor(locale: Locale) : this(localeRow(legacyPatterns, locale)[23], locale)

    private var pattern = pattern
    private var tokens = compilePattern(pattern)
    private var symbols = DateFormatSymbols(locale)
    private var explicitSymbols = false
    private val zeroDigit = symbols.zeroDigit
    private var centuryStart = calendar.fields().let { fields ->
        val year = fields.year - 80
        val day = if (fields.month == 2 && fields.day == 29 && year % 4 != 0) 28 else fields.day
        Date(legacyToInstant(legacyEpochDay(year, fields.month, day), fields.millisOfDay.toLong(), timeZone))
    }

    init {
        calendar.firstDayOfWeek = symbols.firstDayOfWeek
        calendar.minimalDaysInFirstWeek = symbols.minimalDays
    }

    var dateFormatSymbols: DateFormatSymbols
        get() = symbols.clone()
        set(value) {
            symbols = value.clone()
            explicitSymbols = true
        }

    fun get2DigitYearStart(): Date = centuryStart.clone()
    fun set2DigitYearStart(startDate: Date) { centuryStart = startDate.clone() }
    fun toPattern(): String = pattern
    fun toLocalizedPattern(): String = pattern
    fun applyPattern(pattern: String) {
        tokens = compilePattern(pattern)
        this.pattern = pattern
    }
    fun applyLocalizedPattern(pattern: String) = applyPattern(pattern)

    override fun format(date: Date): String = buildString {
        calendar.time = date
        val fields = calendar.fields()
        val offset = timeZone.getOffset(date.time)
        val standalone = tokens.count { it.field != null } == 1 && !explicitSymbols
        for (token in tokens) {
            val width = token.width
            when (token.field) {
                null -> append(token.literal)
                'G' -> append(symbols.eras[calendar.get(Calendar.ERA)])
                'y', 'Y' -> {
                    val year = if (token.field == 'Y') weekYear(fields.epochDay, fields.year) else calendar.get(Calendar.YEAR)
                    append(number(if (width == 2) year % 100 else year, width))
                }
                'M', 'L' -> {
                    val useStandalone = token.field == 'L' || standalone
                    val names = if (width >= 4) {
                        if (useStandalone) symbols.standaloneMonths else symbols.months
                    } else if (useStandalone) symbols.shortStandaloneMonths else symbols.shortMonths
                    if (width < 3) append(number(fields.month, width)) else append(names[fields.month - 1])
                }
                'w' -> append(number(weekOfYear(fields.epochDay, fields.year), width))
                'W' -> append(number(weekOfMonth(fields.epochDay, fields.year, fields.month), width))
                'D' -> append(number(fields.dayOfYear, width))
                'd' -> append(number(fields.day, width))
                'F' -> append(number((fields.day - 1) / 7 + 1, width))
                'E' -> append((if (width >= 4) symbols.weekdays else symbols.shortWeekdays)[fields.dayOfWeek])
                'u' -> append(number((fields.dayOfWeek + 5) % 7 + 1, width))
                'a' -> append(symbols.amPmStrings[fields.hour / 12])
                'H' -> append(number(fields.hour, width))
                'k' -> append(number(if (fields.hour == 0) 24 else fields.hour, width))
                'K' -> append(number(fields.hour % 12, width))
                'h' -> append(number((fields.hour + 11) % 12 + 1, width))
                'm' -> append(number(fields.minute, width))
                's' -> append(number(fields.second, width))
                'S' -> append(number(fields.millis, width))
                'z' -> append(timeZone.getDisplayName(timeZone.inDaylightTime(date), if (width >= 4) TimeZone.LONG else TimeZone.SHORT, locale))
                'Z' -> append(gmtOffset(offset).substring(3).replace(":", ""))
                'X' -> append(isoOffset(offset, width))
            }
        }
    }

    override fun parse(source: String, pos: ParsePosition): Date? {
        val cursor = DateCursor(source, pos.index)
        val fields = mutableMapOf<Char, Int>()
        var offset: Int? = null
        var parsedZone: TimeZone? = null
        var ambiguousYear = false
        try {
            for ((index, token) in tokens.withIndex()) {
                val field = token.field
                if (field == null) {
                    cursor.literal(token.literal)
                    continue
                }
                cursor.skipPadding()
                val start = cursor.index
                val width = token.width.takeIf { tokens.getOrNull(index + 1)?.isNumeric == true && token.isNumeric }
                val value = when (field) {
                    'G' -> cursor.text(symbols.eras)
                    'M', 'L' -> if (token.width >= 3) {
                        val standalone = field == 'L'
                        1 + cursor.text(
                            if (standalone) symbols.standaloneMonths else symbols.months,
                            if (standalone) symbols.shortStandaloneMonths else symbols.shortMonths,
                        )
                    } else cursor.number(width)
                    'E' -> cursor.text(symbols.weekdays, symbols.shortWeekdays)
                    'a' -> cursor.text(symbols.amPmStrings)
                    'X' -> {
                        offset = cursor.isoZone(token.width)
                        continue
                    }
                    'z', 'Z' -> {
                        val value = cursor.generalZone(timeZone, locale)
                        offset = value.first
                        parsedZone = value.second ?: parsedZone
                        continue
                    }
                    else -> cursor.number(width)
                }
                val key = if (field == 'L') 'M' else field
                fields[key] = value
                if (field in "yY" && token.width <= 2 && cursor.index - start == 2 &&
                    source[start].isDigit() && source[start + 1].isDigit()
                ) {
                    val pivot = legacyFields(centuryStart.time, timeZone.getOffset(centuryStart.time)).year
                    val pivotYear = pivot.mod(100)
                    fields[key] = pivot - pivotYear + value + if (value < pivotYear) 100 else 0
                    ambiguousYear = value == pivotYear
                }
            }

            val destination = parsedZone ?: timeZone
            var date = resolve(fields, destination, offset)
            if (ambiguousYear && date.before(centuryStart)) {
                val key = if ('Y' in fields) 'Y' else 'y'
                fields[key] = fields.getValue(key) + 100
                date = resolve(fields, destination, offset)
            }
            if (parsedZone != null) timeZone = parsedZone
            calendar.time = date
            pos.index = cursor.index
            return date
        } catch (failure: DateParseFailure) {
            pos.errorIndex = failure.index
            return null
        } catch (_: IllegalArgumentException) {
            pos.errorIndex = cursor.index
            return null
        }
    }

    private fun resolve(values: Map<Char, Int>, zone: TimeZone, explicitOffset: Int?): Date {
        fun field(letter: Char, fallback: Int): Int = values[letter] ?: fallback
        val displayYear = field('y', field('Y', 1970))
        val year = if (field('G', 1) == 0) 1 - displayYear else displayYear
        val month = field('M', 1)
        val day = field('d', 1)
        val dow = field('E', if ('u' in values) field('u', 1).mod(7) + 1 else calendar.firstDayOfWeek)
        val era = field('G', 1)
        val weekYear = field('Y', year)
        val epochDay = when {
            'Y' in values || 'w' in values && 'M' !in values && 'd' !in values -> firstWeek(legacyEpochDay(weekYear, 1, 1)) +
                (field('w', 1) - 1L) * 7 + (dow - calendar.firstDayOfWeek).mod(7)
            'W' in values && 'd' !in values -> firstWeek(legacyEpochDay(year, month, 1)) +
                (field('W', 1) - 1L) * 7 + (dow - calendar.firstDayOfWeek).mod(7)
            ('F' in values || 'E' in values || 'u' in values) && 'd' !in values && 'D' !in values -> {
                val beginning = legacyEpochDay(year, month, 1)
                val ordinal = field('F', 1)
                if (ordinal >= 0) beginning + (dow - legacyDayOfWeek(beginning)).mod(7) + (ordinal - 1L) * 7
                else {
                    val last = legacyEpochDay(year, month + 1, 1) - 1
                    last - (legacyDayOfWeek(last) - dow).mod(7) + (ordinal + 1L) * 7
                }
            }
            'D' in values && 'M' !in values && 'd' !in values -> legacyEpochDay(year, 1, 1) + field('D', 1) - 1
            else -> legacyEpochDay(year, month, day)
        }
        val hour = when {
            'H' in values -> field('H', 0)
            'k' in values -> field('k', 0).let { if (it == 24) 0 else it }
            else -> field('K', field('h', 0).let { if (it == 12) 0 else it }) + field('a', 0) * 12
        }
        val minute = field('m', 0)
        val second = field('s', 0)
        val millisecond = field('S', 0)
        val millisOfDay = (hour * 3_600L + minute * 60L + second) * 1_000 + millisecond
        val time = if (explicitOffset == null) legacyToInstant(epochDay, millisOfDay, zone)
            else epochDay * 86_400_000 + millisOfDay - explicitOffset
        if (!isLenient) {
            val resolved = legacyFields(time, explicitOffset ?: zone.getOffset(time))
            require(era in 0..1 && displayYear > 0 && hour in 0..23 && minute in 0..59 && second in 0..59 && millisecond in 0..999)
            require(field('h', 1) in 1..12 && field('k', 1) in 1..24 && field('K', 0) in 0..11)
            if ('M' in values) require(resolved.month == month)
            if ('d' in values) require(resolved.day == day)
            if ('D' in values) require(resolved.dayOfYear == field('D', 1) && resolved.year == year)
            if ('E' in values || 'u' in values) require(resolved.dayOfWeek == dow)
            if ('w' in values) require(weekOfYear(resolved.epochDay, resolved.year) == field('w', 1))
            require(resolved.millisOfDay.toLong() == millisOfDay)
        }
        return Date(time)
    }

    private fun number(value: Int, width: Int): String {
        val text = kotlin.math.abs(value.toLong()).toString().padStart(width, '0')
        val digits = if (zeroDigit == '0') text else text.map { zeroDigit + (it - '0') }.joinToString("")
        return if (value < 0) "-$digits" else digits
    }

    private fun firstWeek(epochDay: Long): Long {
        val days = (legacyDayOfWeek(epochDay) - calendar.firstDayOfWeek).mod(7)
        return epochDay - days + if (7 - days < calendar.minimalDaysInFirstWeek) 7 else 0
    }

    private fun weekYear(epochDay: Long, year: Int): Int = when {
        epochDay < firstWeek(legacyEpochDay(year, 1, 1)) -> year - 1
        epochDay >= firstWeek(legacyEpochDay(year + 1, 1, 1)) -> year + 1
        else -> year
    }

    private fun weekOfYear(epochDay: Long, year: Int): Int =
        ((epochDay - firstWeek(legacyEpochDay(weekYear(epochDay, year), 1, 1))) / 7).toInt() + 1

    private fun weekOfMonth(epochDay: Long, year: Int, month: Int): Int =
        ((epochDay - firstWeek(legacyEpochDay(year, month, 1))).let { it - it.mod(7) } / 7).toInt() + 1

    private fun isoOffset(offset: Int, width: Int): String {
        if (offset == 0) return "Z"
        val text = gmtOffset(offset).substring(3)
        return when (width) {
            1 -> text.substring(0, 3)
            2 -> text.replace(":", "")
            else -> text
        }
    }
}

private data class DateToken(val field: Char?, val width: Int, val literal: String = "") {
    val isNumeric: Boolean
        get() = when (this.field) {
            'M', 'L' -> width < 3
            'y', 'Y', 'w', 'W', 'D', 'd', 'F', 'u', 'H', 'k', 'K', 'h', 'm', 's', 'S' -> true
            else -> false
        }
}

private fun compilePattern(pattern: String): List<DateToken> = buildList {
    val literal = StringBuilder()
    var quoted = false
    var index = 0
    while (index < pattern.length) {
        val char = pattern[index++]
        when {
            char == '\'' && pattern.getOrNull(index) == '\'' -> {
                literal.append(char)
                index++
            }
            char == '\'' -> quoted = !quoted
            quoted || char !in 'A'..'Z' && char !in 'a'..'z' -> literal.append(char)
            else -> {
                require(char in "GyYMLwWDdFEuaHkKhmsSzZX") { "Illegal pattern character '$char'" }
                if (literal.isNotEmpty()) {
                    add(DateToken(null, 0, literal.toString()))
                    literal.clear()
                }
                val start = index - 1
                while (pattern.getOrNull(index) == char) index++
                val width = index - start
                require(char != 'X' || width <= 3) { "invalid ISO 8601 format: length=$width" }
                add(DateToken(char, width))
            }
        }
    }
    require(!quoted) { "Unterminated quote" }
    if (literal.isNotEmpty()) add(DateToken(null, 0, literal.toString()))
}

private class DateParseFailure(val index: Int) : RuntimeException()

private class DateCursor(private val source: String, var index: Int) {
    fun literal(value: String) {
        for (char in value) {
            if (source.getOrNull(index) != char) throw DateParseFailure(index)
            index++
        }
    }

    fun skipPadding() {
        while (source.getOrNull(index) == ' ' || source.getOrNull(index) == '\t') index++
    }

    fun number(width: Int? = null): Int {
        val start = index
        val negative = source.getOrNull(index) == '-'
        if (negative) index++
        val digitsStart = index
        var value = 0
        while (width == null || index - start < width) {
            val digit = source.getOrNull(index)?.digitToIntOrNull() ?: break
            value = value * 10 + digit
            index++
        }
        if (index == digitsStart) throw DateParseFailure(start)
        return if (negative) -value else value
    }

    fun text(vararg names: Array<String>): Int {
        var best = ""
        var result = -1
        for (set in names) for ((entry, name) in set.withIndex()) {
            if (name.length > best.length && source.startsWith(name, index, ignoreCase = true)) {
                best = name
                result = entry
            }
        }
        if (result < 0) throw DateParseFailure(index)
        index += best.length
        return result
    }

    fun isoZone(width: Int): Int {
        if (source.getOrNull(index) == 'Z') {
            index++
            return 0
        }
        return numericZone(width, false)
    }

    fun generalZone(current: TimeZone, locale: Locale): Pair<Int?, TimeZone?> {
        if (source.startsWith("GMT", index, ignoreCase = true)) {
            index += 3
            return (if (source.getOrNull(index) == '+' || source.getOrNull(index) == '-') numericZone(3, true) else 0) to null
        }
        if (source.getOrNull(index) == '+' || source.getOrNull(index) == '-') return numericZone(2, false) to null
        val candidates = sequenceOf(current.id, TimeZone.getDefault().id) + legacyZoneNames.keys.asSequence()
        val start = index
        for (zoneId in candidates) {
            val names = legacyNamesFor(zoneId, locale) ?: continue
            val match = names.indices.filter { names[it].isNotEmpty() && source.startsWith(names[it], start, ignoreCase = true) }
                .maxByOrNull { names[it].length } ?: continue
            index += names[match].length
            val zone = TimeZone.getTimeZone(zoneId)
            val daylight = match >= 2 && names[match] != names[match - 2]
            return (zone.rawOffset + if (daylight) zone.dstSavings else 0) to zone
        }
        throw DateParseFailure(start)
    }

    private fun numericZone(width: Int, shortHour: Boolean): Int {
        val sign = when (source.getOrNull(index)) {
            '+' -> 1
            '-' -> -1
            else -> throw DateParseFailure(index)
        }
        index++
        var hours = asciiDigit()
        if (!shortHour || source.getOrNull(index) != ':') hours = hours * 10 + asciiDigit()
        if (hours > 23) throw DateParseFailure(index)
        if (width == 3) literal(":")
        val minutes = if (width == 1) 0 else asciiDigit() * 10 + asciiDigit()
        if (minutes > 59) throw DateParseFailure(index)
        return sign * (hours * 60 + minutes) * 60_000
    }

    private fun asciiDigit(): Int {
        val char = source.getOrNull(index)
        if (char == null || char !in '0'..'9') throw DateParseFailure(index)
        index++
        return char - '0'
    }
}
