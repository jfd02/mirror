/*
 * Copyright (c) 2012, 2022, Oracle and/or its affiliates. All rights reserved.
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
 * Copyright (c) 2012-2013, Stephen Colebourne & Michael Nascimento Santos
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
package java.time.temporal

import java.time.DayOfWeek
import java.time.LocalDate

fun interface TemporalAdjuster {
    fun adjustInto(temporal: Temporal): Temporal
}

object TemporalAdjusters {
    fun ofDateAdjuster(dateBasedAdjuster: (LocalDate) -> LocalDate): TemporalAdjuster =
        TemporalAdjuster { temporal ->
            val original = LocalDate.from(temporal)
            val date = dateBasedAdjuster(original)
            if (date == original) temporal else temporal.with(ChronoField.EPOCH_DAY, date.toEpochDay())
        }

    fun firstDayOfMonth(): TemporalAdjuster = ofDateAdjuster { it.withDayOfMonth(1) }
    fun lastDayOfMonth(): TemporalAdjuster = ofDateAdjuster { it.withDayOfMonth(it.lengthOfMonth()) }
    fun firstDayOfNextMonth(): TemporalAdjuster = ofDateAdjuster { it.withDayOfMonth(1).plusMonths(1) }
    fun firstDayOfYear(): TemporalAdjuster = ofDateAdjuster { it.withDayOfYear(1) }
    fun lastDayOfYear(): TemporalAdjuster = ofDateAdjuster { it.withDayOfYear(it.lengthOfYear()) }
    fun firstDayOfNextYear(): TemporalAdjuster = ofDateAdjuster { it.withDayOfYear(1).plusYears(1) }
    fun firstInMonth(dayOfWeek: DayOfWeek): TemporalAdjuster = dayOfWeekInMonth(1, dayOfWeek)
    fun lastInMonth(dayOfWeek: DayOfWeek): TemporalAdjuster = dayOfWeekInMonth(-1, dayOfWeek)

    fun dayOfWeekInMonth(ordinal: Int, dayOfWeek: DayOfWeek): TemporalAdjuster = ofDateAdjuster { date ->
        if (ordinal >= 0) {
            val first = date.withDayOfMonth(1)
            val days = (dayOfWeek.value - first.dayOfWeek.value).mod(7)
            first.plusDays((days + (ordinal - 1) * 7).toLong())
        } else {
            val last = date.withDayOfMonth(date.lengthOfMonth())
            val days = (last.dayOfWeek.value - dayOfWeek.value).mod(7)
            last.plusDays((-days - (-ordinal - 1) * 7).toLong())
        }
    }

    fun next(dayOfWeek: DayOfWeek): TemporalAdjuster = relative(dayOfWeek, 1, false)
    fun nextOrSame(dayOfWeek: DayOfWeek): TemporalAdjuster = relative(dayOfWeek, 1, true)
    fun previous(dayOfWeek: DayOfWeek): TemporalAdjuster = relative(dayOfWeek, -1, false)
    fun previousOrSame(dayOfWeek: DayOfWeek): TemporalAdjuster = relative(dayOfWeek, -1, true)

    private fun relative(dayOfWeek: DayOfWeek, direction: Int, orSame: Boolean): TemporalAdjuster =
        TemporalAdjuster { temporal ->
            val days = ((dayOfWeek.value - temporal[ChronoField.DAY_OF_WEEK]) * direction).mod(7)
            if (days == 0 && orSame) temporal
            else temporal.plus(direction * (if (days == 0) 7L else days.toLong()), ChronoUnit.DAYS)
        }
}
