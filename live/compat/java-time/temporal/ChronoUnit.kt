/*
 * Copyright (c) 2012, 2013, Oracle and/or its affiliates. All rights reserved.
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
 * Copyright (c) 2012, Stephen Colebourne & Michael Nascimento Santos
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

import java.time.DateTimeException
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.OffsetDateTime
import java.time.YearMonth
import java.time.ZonedDateTime

enum class ChronoUnit(private val displayName: String, override val duration: Duration) : TemporalUnit {
    NANOS("Nanos", Duration.ofNanos(1)),
    MICROS("Micros", Duration.ofNanos(1_000)),
    MILLIS("Millis", Duration.ofMillis(1)),
    SECONDS("Seconds", Duration.ofSeconds(1)),
    MINUTES("Minutes", Duration.ofSeconds(60)),
    HOURS("Hours", Duration.ofSeconds(3_600)),
    HALF_DAYS("HalfDays", Duration.ofSeconds(43_200)),
    DAYS("Days", Duration.ofSeconds(86_400)),
    WEEKS("Weeks", Duration.ofSeconds(604_800)),
    MONTHS("Months", Duration.ofSeconds(2_629_746)),
    YEARS("Years", Duration.ofSeconds(31_556_952)),
    DECADES("Decades", Duration.ofSeconds(315_569_520)),
    CENTURIES("Centuries", Duration.ofSeconds(3_155_695_200)),
    MILLENNIA("Millennia", Duration.ofSeconds(31_556_952_000)),
    ERAS("Eras", Duration.ofSeconds(31_556_952_000_000_000)),
    FOREVER("Forever", Duration.ofSeconds(Long.MAX_VALUE, 999_999_999));

    override val isDurationEstimated: Boolean get() = this >= DAYS
    override val isDateBased: Boolean get() = this >= DAYS && this != FOREVER
    override val isTimeBased: Boolean get() = this < DAYS

    override fun isSupportedBy(temporal: Temporal): Boolean = temporal.isSupported(this)

    @Suppress("UNCHECKED_CAST")
    override fun <R : Temporal> addTo(temporal: R, amount: Long): R = temporal.plus(amount, this) as R

    override fun between(temporal1Inclusive: Temporal, temporal2Exclusive: Temporal): Long =
        temporal1Inclusive.until(temporal2Exclusive, this)

    override fun toString(): String = displayName

    internal fun supports(temporal: Temporal): Boolean = when (temporal) {
        is LocalDate -> isDateBased
        is LocalTime -> isTimeBased
        is LocalDateTime, is OffsetDateTime, is ZonedDateTime -> this != FOREVER
        is Instant -> this <= DAYS
        is YearMonth -> this in MONTHS..ERAS
        else -> false
    }

    internal fun add(temporal: Temporal, amount: Long): Temporal {
        if (!supports(temporal)) unsupported()
        return when (temporal) {
            is LocalDate -> addDate(temporal, amount)
            is LocalTime -> addTime(temporal, amount)
            is LocalDateTime -> addLocal(temporal, amount)
            is OffsetDateTime -> OffsetDateTime(addLocal(temporal.toLocalDateTime(), amount), temporal.offset)
            is ZonedDateTime -> temporal.addChronoUnit(this, amount)
            is Instant -> addInstant(temporal, amount)
            is YearMonth -> addMonth(temporal, amount)
            else -> unsupported()
        }
    }

    internal fun elapsed(start: Temporal, end: Temporal): Long {
        if (!supports(start)) unsupported()
        return when (start) {
            is LocalDate -> dateBetween(start, LocalDate.from(end))
            is LocalTime -> (localTime(end).nanoOfDay() - start.nanoOfDay()) / nanosPerUnit()
            is LocalDateTime -> localBetween(start, localDateTime(end))
            is OffsetDateTime -> offsetBetween(start, offsetDateTime(end))
            is ZonedDateTime -> {
                val zonedEnd = when (end) {
                    is ZonedDateTime -> end
                    is OffsetDateTime -> end.atZoneSameInstant(end.offset)
                    else -> cannotConvert(end, "ZonedDateTime")
                }
                if (isDateBased) {
                    val aligned = try {
                        start.toLocalDateTime() to zonedEnd.withZoneSameInstant(start.zone).toLocalDateTime()
                    } catch (_: DateTimeException) {
                        start.withZoneSameInstant(zonedEnd.zone).toLocalDateTime() to zonedEnd.toLocalDateTime()
                    }
                    localBetween(aligned.first, aligned.second)
                } else offsetBetween(start.toOffsetDateTime(), zonedEnd.toOffsetDateTime())
            }
            is Instant -> instantBetween(start, instant(end))
            is YearMonth -> {
                val endMonth = YearMonth.from(end)
                if (this == ERAS) endMonth.era - start.era
                else (endMonth.prolepticMonth - start.prolepticMonth) / monthsPerUnit()
            }
            else -> unsupported()
        }
    }

    private fun addDate(date: LocalDate, amount: Long): LocalDate = when (this) {
        DAYS -> date.plusDays(amount)
        WEEKS -> date.plusWeeks(amount)
        MONTHS -> date.plusMonths(amount)
        YEARS, DECADES, CENTURIES, MILLENNIA -> date.plusYears(multiplyExact(amount, monthsPerUnit() / 12))
        ERAS -> date.with(ChronoField.ERA, addExact(date.getLong(ChronoField.ERA), amount))
        else -> unsupported()
    }

    private fun addMonth(month: YearMonth, amount: Long): YearMonth = when (this) {
        MONTHS -> month.plusMonths(amount)
        YEARS, DECADES, CENTURIES, MILLENNIA -> month.plusYears(multiplyExact(amount, monthsPerUnit() / 12))
        ERAS -> month.with(ChronoField.ERA, addExact(month.era, amount))
        else -> unsupported()
    }

    private fun addTime(time: LocalTime, amount: Long): LocalTime {
        val nanos = nanosPerUnit()
        return LocalTime.fromNanoOfDay((time.nanoOfDay() + amount % (NANOS_PER_DAY / nanos) * nanos).mod(NANOS_PER_DAY))
    }

    internal fun addLocal(local: LocalDateTime, amount: Long): LocalDateTime {
        if (isDateBased) return addDate(local.toLocalDate(), amount).atTime(local.toLocalTime())
        // OpenJDK 21 splits large half-day additions at 256 in LocalDateTime.plus.
        if (this == HALF_DAYS) return HOURS.addLocal(local.plusDays(amount / 256), amount % 256 * 12)
        val nanos = nanosPerUnit()
        val unitsPerDay = NANOS_PER_DAY / nanos
        val time = local.toLocalTime().nanoOfDay() + amount % unitsPerDay * nanos
        return local.toLocalDate().plusDays(amount / unitsPerDay + (time - time.mod(NANOS_PER_DAY)) / NANOS_PER_DAY)
            .atTime(LocalTime.fromNanoOfDay(time.mod(NANOS_PER_DAY)))
    }

    private fun addInstant(instant: Instant, amount: Long): Instant {
        val nanos = nanosPerUnit()
        return if (nanos >= NANOS_PER_SECOND) {
            instant.plusExact(multiplyExact(amount, nanos / NANOS_PER_SECOND), 0)
        } else {
            val unitsPerSecond = NANOS_PER_SECOND / nanos
            instant.plusExact(amount / unitsPerSecond, amount % unitsPerSecond * nanos)
        }
    }

    private fun dateBetween(start: LocalDate, end: LocalDate): Long = when (this) {
        DAYS -> start.daysUntil(end)
        WEEKS -> start.daysUntil(end) / 7
        ERAS -> end.getLong(ChronoField.ERA) - start.getLong(ChronoField.ERA)
        else -> {
            // Packing the day with the proleptic month counts only complete months.
            val startPacked = start.getLong(ChronoField.PROLEPTIC_MONTH) * 32 + start.dayOfMonth
            val endPacked = end.getLong(ChronoField.PROLEPTIC_MONTH) * 32 + end.dayOfMonth
            (endPacked - startPacked) / 32 / monthsPerUnit()
        }
    }

    private fun localBetween(start: LocalDateTime, end: LocalDateTime): Long {
        val startDate = start.toLocalDate()
        var endDate = end.toLocalDate()
        val time = end.toLocalTime().nanoOfDay() - start.toLocalTime().nanoOfDay()
        val days = startDate.daysUntil(endDate)
        if (isTimeBased) {
            val unit = nanosPerUnit()
            if (days == 0L) return time / unit
            val sign = if (days > 0) 1 else -1
            return addExact(multiplyExact(days - sign, NANOS_PER_DAY / unit), (time + sign * NANOS_PER_DAY) / unit)
        }
        if (days > 0 && time < 0) endDate = endDate.minusDays(1)
        if (days < 0 && time > 0) endDate = endDate.plusDays(1)
        return dateBetween(startDate, endDate)
    }

    private fun offsetBetween(start: OffsetDateTime, end: OffsetDateTime): Long {
        val aligned = try {
            start.toLocalDateTime() to end.toInstant().atOffset(start.offset).toLocalDateTime()
        } catch (_: DateTimeException) {
            start.toInstant().atOffset(end.offset).toLocalDateTime() to end.toLocalDateTime()
        }
        return localBetween(aligned.first, aligned.second)
    }

    private fun instantBetween(start: Instant, end: Instant): Long {
        val seconds = end.epochSecond - start.epochSecond
        val nano = end.nano - start.nano
        if (this == NANOS) return addExact(multiplyExact(seconds, NANOS_PER_SECOND), nano.toLong())
        val adjustedSeconds = when {
            seconds > 0 && nano < 0 -> seconds - 1
            seconds < 0 && nano > 0 -> seconds + 1
            else -> seconds
        }
        if (this >= SECONDS) return adjustedSeconds / (nanosPerUnit() / NANOS_PER_SECOND)
        val nanos = nanosPerUnit()
        val scaled = multiplyExact(seconds, NANOS_PER_SECOND / nanos)
        val adjustment = (seconds - adjustedSeconds) * NANOS_PER_SECOND + nano
        return if (seconds == adjustedSeconds) addExact(scaled, adjustment / nanos)
        else scaled - (seconds - adjustedSeconds) * (NANOS_PER_SECOND / nanos) + adjustment / nanos
    }

    private fun nanosPerUnit(): Long = duration.seconds * NANOS_PER_SECOND + duration.nano
    private fun monthsPerUnit(): Long = when (this) {
        MONTHS -> 1
        YEARS -> 12
        DECADES -> 120
        CENTURIES -> 1_200
        MILLENNIA -> 12_000
        else -> unsupported()
    }

    private fun unsupported(): Nothing = throw UnsupportedTemporalTypeException("Unsupported unit: $this")
}

private const val NANOS_PER_SECOND = 1_000_000_000L
private const val NANOS_PER_DAY = 86_400 * NANOS_PER_SECOND

internal fun LocalTime.nanoOfDay(): Long = toSecondOfDay() * NANOS_PER_SECOND + nano

private fun localTime(temporal: Temporal): LocalTime = when (temporal) {
    is LocalTime -> temporal
    is LocalDateTime -> temporal.toLocalTime()
    is OffsetDateTime -> temporal.toLocalTime()
    is ZonedDateTime -> temporal.toLocalTime()
    else -> cannotConvert(temporal, "LocalTime")
}

private fun localDateTime(temporal: Temporal): LocalDateTime = when (temporal) {
    is LocalDateTime -> temporal
    is OffsetDateTime -> temporal.toLocalDateTime()
    is ZonedDateTime -> temporal.toLocalDateTime()
    else -> cannotConvert(temporal, "LocalDateTime")
}

private fun offsetDateTime(temporal: Temporal): OffsetDateTime = when (temporal) {
    is OffsetDateTime -> temporal
    is ZonedDateTime -> temporal.toOffsetDateTime()
    else -> cannotConvert(temporal, "OffsetDateTime")
}

private fun instant(temporal: Temporal): Instant = when (temporal) {
    is Instant -> temporal
    is OffsetDateTime -> temporal.toInstant()
    is ZonedDateTime -> temporal.toInstant()
    else -> cannotConvert(temporal, "Instant")
}

private fun cannotConvert(temporal: Temporal, name: String): Nothing =
    throw DateTimeException("Unable to obtain $name from TemporalAccessor: $temporal")
