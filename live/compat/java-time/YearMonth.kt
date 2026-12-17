/*
 * Copyright (c) 2012, 2023, Oracle and/or its affiliates. All rights reserved.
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
 * This file is available under and governed by the GNU General Public
 * License version 2 only, as published by the Free Software Foundation.
 * However, the following notice accompanied the original version of this
 * file:
 *
 * Copyright (c) 2007-2012, Stephen Colebourne & Michael Nascimento Santos
 *
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions are met:
 *
 *  * Redistributions of source code must retain the above copyright notice,
 *    this list of conditions and the following disclaimer.
 *
 *  * Redistributions in binary form must reproduce the above copyright notice,
 *    this list of conditions and the following disclaimer in the documentation
 *    and/or other materials provided with the distribution.
 *
 *  * Neither the name of JSR-310 nor the names of its contributors
 *    may be used to endorse or promote products derived from this software
 *    without specific prior written permission.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS
 * "AS IS" AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT
 * LIMITED TO, THE IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR
 * A PARTICULAR PURPOSE ARE DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT OWNER OR
 * CONTRIBUTORS BE LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL,
 * EXEMPLARY, OR CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT LIMITED TO,
 * PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES; LOSS OF USE, DATA, OR
 * PROFITS; OR BUSINESS INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF
 * LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING
 * NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE OF THIS
 * SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
 */
package java.time

import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.temporal.ChronoField
import java.time.temporal.Temporal
import java.time.temporal.TemporalAccessor
import java.time.temporal.TemporalAdjuster
import java.time.temporal.TemporalUnit
import java.time.temporal.UnsupportedTemporalTypeException

data class YearMonth private constructor(val year: Int, val monthValue: Int) :
    Comparable<YearMonth>, Temporal, TemporalAdjuster {
    val month: Month get() = Month.of(monthValue)
    internal val prolepticMonth: Long get() = year * 12L + monthValue - 1
    internal val era: Long get() = if (year >= 1) 1 else 0

    fun isLeapYear(): Boolean = isoLeapYear(year)
    fun isValidDay(dayOfMonth: Int): Boolean = dayOfMonth in 1..lengthOfMonth()
    fun lengthOfMonth(): Int = isoMonthLength(year, monthValue)
    fun lengthOfYear(): Int = if (isLeapYear()) 366 else 365
    fun atDay(dayOfMonth: Int): LocalDate = LocalDate.of(year, monthValue, dayOfMonth)
    fun atEndOfMonth(): LocalDate = atDay(lengthOfMonth())

    fun withYear(year: Int): YearMonth = of(year, monthValue)
    fun withMonth(month: Int): YearMonth = of(year, month)
    override fun with(adjuster: TemporalAdjuster): YearMonth = adjuster.adjustInto(this) as YearMonth
    override fun adjustInto(temporal: Temporal): Temporal = temporal.with(ChronoField.PROLEPTIC_MONTH, prolepticMonth)

    fun isSupported(field: ChronoField): Boolean = when (field) {
        ChronoField.MONTH_OF_YEAR, ChronoField.PROLEPTIC_MONTH, ChronoField.YEAR_OF_ERA,
        ChronoField.YEAR, ChronoField.ERA -> true
        else -> false
    }

    override fun getLong(field: ChronoField): Long = when (field) {
        ChronoField.MONTH_OF_YEAR -> monthValue.toLong()
        ChronoField.PROLEPTIC_MONTH -> prolepticMonth
        ChronoField.YEAR_OF_ERA -> if (year >= 1) year.toLong() else 1L - year
        ChronoField.YEAR -> year.toLong()
        ChronoField.ERA -> era
        else -> super.getLong(field)
    }

    override fun with(field: ChronoField, newValue: Long): YearMonth = when (field) {
        ChronoField.MONTH_OF_YEAR -> withMonth(checkedField(field, newValue, 1..12))
        ChronoField.PROLEPTIC_MONTH -> fromProlepticMonth(newValue)
        ChronoField.YEAR_OF_ERA -> {
            val yearOfEra = checkedField(field, newValue, 1..1_000_000_000)
            withYear(if (year >= 1) yearOfEra else 1 - yearOfEra)
        }
        ChronoField.YEAR -> withYear(checkedField(field, newValue, YEARS))
        ChronoField.ERA -> {
            checkedField(field, newValue, 0..1)
            if (era == newValue) this else withYear(1 - year)
        }
        else -> throw UnsupportedTemporalTypeException("Unsupported field: $field")
    }

    override fun plus(amountToAdd: Long, unit: TemporalUnit): YearMonth = super.plus(amountToAdd, unit) as YearMonth
    override fun minus(amountToSubtract: Long, unit: TemporalUnit): YearMonth = super.minus(amountToSubtract, unit) as YearMonth
    fun plusMonths(monthsToAdd: Long): YearMonth = fromProlepticMonth(prolepticMonth + monthsToAdd)
    fun plusYears(yearsToAdd: Long): YearMonth =
        withYear(checkedField(ChronoField.YEAR, year + yearsToAdd, YEARS))
    fun minusMonths(monthsToSubtract: Long): YearMonth =
        if (monthsToSubtract == Long.MIN_VALUE) plusMonths(Long.MAX_VALUE).plusMonths(1) else plusMonths(-monthsToSubtract)
    fun minusYears(yearsToSubtract: Long): YearMonth =
        if (yearsToSubtract == Long.MIN_VALUE) plusYears(Long.MAX_VALUE).plusYears(1) else plusYears(-yearsToSubtract)

    fun format(formatter: DateTimeFormatter): String = formatter.format(this)
    fun isBefore(other: YearMonth): Boolean = this < other
    fun isAfter(other: YearMonth): Boolean = this > other
    override fun compareTo(other: YearMonth): Int = compareValuesBy(this, other, YearMonth::year, YearMonth::monthValue)
    override fun toString(): String =
        (if (year < 0) "-" else "") +
            kotlin.math.abs(year).toString().padStart(4, '0') + "-" + monthValue.toString().padStart(2, '0')

    companion object {
        private val YEARS = -999_999_999..999_999_999
        private val ISO_YEAR_MONTH = Regex("""([+-]?)([0-9]{4,10})-([0-9]{2})""")
        private fun fromProlepticMonth(value: Long): YearMonth {
            val month = value.mod(12)
            val year = value / 12 - if (value < 0 && month != 0) 1 else 0
            return of(checkedField(ChronoField.YEAR, year, YEARS), month + 1)
        }

        fun now(): YearMonth = now(Clock.systemDefaultZone())
        fun now(zone: ZoneId): YearMonth = now(Clock.system(zone))
        fun now(clock: Clock): YearMonth = from(LocalDate.now(clock))
        fun of(year: Int, month: Int): YearMonth =
            YearMonth(checkedField(ChronoField.YEAR, year.toLong(), YEARS),
                checkedField(ChronoField.MONTH_OF_YEAR, month.toLong(), 1..12))
        fun of(year: Int, month: Month): YearMonth = of(year, month.value)

        fun from(temporal: TemporalAccessor): YearMonth = if (temporal is YearMonth) temporal else try {
            of(temporal[ChronoField.YEAR], temporal[ChronoField.MONTH_OF_YEAR])
        } catch (error: DateTimeException) {
            throw DateTimeException("Unable to obtain YearMonth from TemporalAccessor: $temporal", error)
        }

        fun parse(text: CharSequence): YearMonth {
            val match = ISO_YEAR_MONTH.matchEntire(text)
                ?: throw DateTimeParseException("Text '$text' could not be parsed", text, 0)
            val (sign, digits, month) = match.destructured
            if (sign == "-" && digits.all { it == '0' } || sign != "-" && (sign == "+") != (digits.length > 4)) {
                throw DateTimeParseException("Text '$text' could not be parsed at index 0", text, 0)
            }
            return try {
                of(checkedField(ChronoField.YEAR, (sign + digits).toLong(), YEARS), month.toInt())
            } catch (e: DateTimeException) {
                throw DateTimeParseException("Text '$text' could not be parsed: ${e.message}", text, 0, e)
            }
        }
        fun parse(text: CharSequence, formatter: DateTimeFormatter): YearMonth = formatter.parseYearMonth(text)
    }
}
