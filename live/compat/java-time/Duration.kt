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

import java.time.temporal.addExact
import java.time.temporal.multiplyExact
import kotlin.time.Duration as KDuration
import kotlin.time.Duration.Companion.nanoseconds
import kotlin.time.Duration.Companion.seconds

data class Duration private constructor(val seconds: Long, val nano: Int) : Comparable<Duration> {
    internal val value: KDuration get() = seconds.seconds + nano.nanoseconds
    val isZero: Boolean get() = seconds == 0L && nano == 0
    val isNegative: Boolean get() = seconds < 0

    fun toSeconds(): Long = seconds
    fun toMinutes(): Long = seconds / 60
    fun toHours(): Long = seconds / 3_600
    fun toDays(): Long = seconds / 86_400
    fun toMillis(): Long = toScaled(1_000, 1_000_000)
    fun toNanos(): Long = toScaled(1_000_000_000, 1)

    private fun toScaled(unitsPerSecond: Long, nanosPerUnit: Int): Long {
        val whole = if (seconds < 0) seconds + 1 else seconds
        val fraction = if (seconds < 0) nano - 1_000_000_000 else nano
        return addExact(multiplyExact(whole, unitsPerSecond), (fraction / nanosPerUnit).toLong())
    }

    operator fun plus(other: Duration): Duration = ofSeconds(addExact(seconds, other.seconds), nano.toLong() + other.nano)
    operator fun minus(other: Duration): Duration =
        if (other.seconds == Long.MIN_VALUE) plus(ofSeconds(Long.MAX_VALUE, -other.nano.toLong())).plus(ofSeconds(1))
        else plus(ofSeconds(-other.seconds, -other.nano.toLong()))

    override fun compareTo(other: Duration): Int = compareValuesBy(this, other, Duration::seconds, Duration::nano)

    override fun toString(): String {
        if (isZero) return "PT0S"
        val effectiveSeconds = if (seconds < 0 && nano > 0) seconds + 1 else seconds
        val hours = effectiveSeconds / 3_600
        val minutes = effectiveSeconds % 3_600 / 60
        val remaining = effectiveSeconds % 60
        return buildString {
            append("PT")
            if (hours != 0L) append(hours).append('H')
            if (minutes != 0L) append(minutes).append('M')
            if (remaining != 0L || nano != 0 || length == 2) {
                if (seconds < 0 && remaining == 0L) append("-0") else append(remaining)
                if (nano != 0) {
                    val fraction = if (seconds < 0) 1_000_000_000 - nano else nano
                    append('.').append(fraction.toString().padStart(9, '0').trimEnd('0'))
                }
                append('S')
            }
        }
    }

    companion object {
        val ZERO = Duration(0, 0)
        fun ofMillis(millis: Long): Duration = ofSeconds(millis / 1_000, millis % 1_000 * 1_000_000)
        fun ofNanos(nanos: Long): Duration = ofSeconds(0, nanos)
        fun ofSeconds(seconds: Long): Duration = ofSeconds(seconds, 0)
        fun ofSeconds(seconds: Long, nanoAdjustment: Long): Duration {
            val nanos = nanoAdjustment.mod(1_000_000_000)
            val wholeSeconds = nanoAdjustment / 1_000_000_000 - if (nanoAdjustment < 0 && nanos != 0) 1 else 0
            val result = addExact(seconds, wholeSeconds)
            return if (result == 0L && nanos == 0) ZERO else Duration(result, nanos)
        }
        fun ofMinutes(minutes: Long): Duration = ofSeconds(multiplyExact(minutes, 60))
        fun ofHours(hours: Long): Duration = ofSeconds(multiplyExact(hours, 3_600))
        fun ofDays(days: Long): Duration = ofSeconds(multiplyExact(days, 86_400))
        fun between(start: LocalDateTime, end: LocalDateTime): Duration =
            between(start.toInstant(ZoneOffset.UTC), end.toInstant(ZoneOffset.UTC))
        fun between(start: Instant, end: Instant): Duration =
            ofSeconds(end.epochSecond - start.epochSecond, end.nano.toLong() - start.nano)
    }
}
