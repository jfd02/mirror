// Adapted from frameworks/base/core/java/android/text/format/DateFormat.java (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2006 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.text.format

import android.content.Context
import java.time.Clock
import java.time.Instant
import java.time.format.DateTimeFormatter
import java.util.Calendar
import java.util.Locale

object DateFormat {
    // Divergence: obtain the locale pattern from the browser's CLDR data.
    fun getBestDateTimePattern(locale: Locale?, skeleton: String): String =
        bestPattern((locale ?: Locale.getDefault()).toLanguageTag().ifEmpty { "en-US" }, skeleton)

    fun is24HourFormat(context: Context): Boolean =
        uses24HourClock(context.resources.configuration.locale.toLanguageTag().ifEmpty { "en-US" })

    fun getTimeFormat(context: Context): java.text.DateFormat =
        java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT, context.resources.configuration.locale)

    fun format(pattern: CharSequence, calendar: Calendar): CharSequence =
        Instant.ofEpochMilli(calendar.timeInMillis).atZone(Clock.systemDefaultZone().zone).toLocalTime()
            .format(DateTimeFormatter.ofPattern(pattern.toString()))
}

private fun uses24HourClock(locale: String): Boolean =
    js("!new Intl.DateTimeFormat(locale, { hour: 'numeric' }).resolvedOptions().hour12")

private fun bestPattern(locale: String, skeleton: String): String = js(
    """(() => {
        const options = { calendar: 'gregory', timeZone: 'UTC' };
        if (/y/i.test(skeleton)) options.year = /y{2}(?!y)/i.test(skeleton) && !/y{3}/i.test(skeleton) ? '2-digit' : 'numeric';
        const month = /[ML]+/.exec(skeleton)?.[0].length;
        if (month) options.month = ['numeric', '2-digit', 'short', 'long', 'narrow'][month - 1];
        if (/d/.test(skeleton)) options.day = /dd/.test(skeleton) ? '2-digit' : 'numeric';
        if (/E/.test(skeleton)) options.weekday = /EEEE/.test(skeleton) ? 'long' : 'short';
        if (/[hHj]/.test(skeleton)) options.hour = /hh|HH/.test(skeleton) ? '2-digit' : 'numeric';
        if (/H/.test(skeleton)) options.hourCycle = 'h23';
        if (/h/.test(skeleton)) options.hourCycle = 'h12';
        if (/m/.test(skeleton)) options.minute = '2-digit';
        if (/s/.test(skeleton)) options.second = '2-digit';
        const format = new Intl.DateTimeFormat(locale, options);
        const hour = format.resolvedOptions().hour12 ? 'h' : 'H';
        const fields = {
            year: options.year === '2-digit' ? 'yy' : 'y',
            month: month ? 'M'.repeat(month) : '',
            day: options.day === '2-digit' ? 'dd' : 'd',
            weekday: options.weekday === 'long' ? 'EEEE' : 'EEE',
            hour: options.hour === '2-digit' ? hour + hour : hour,
            minute: 'mm',
            second: 'ss',
            dayPeriod: 'a'
        };
        return format.formatToParts(Date.UTC(2025, 10, 23, 17, 45, 30)).map(part => {
            if (part.type !== 'literal') return fields[part.type] || '';
            const literal = part.value.replace(/\u202f/g, ' ');
            return /[a-z']/i.test(literal) ? "'" + literal.replace(/'/g, "''") + "'" : literal;
        }).join('');
    })()""",
)
