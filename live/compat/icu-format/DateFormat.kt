package android.icu.text

import android.icu.util.DateInterval
import android.icu.util.TimeZone
import java.text.FieldPosition
import java.util.Date
import java.util.Locale

class DateFormat private constructor(private val skeleton: String, private val locale: Locale) {
    var timeZone: TimeZone = TimeZone.GMT_ZONE

    fun format(date: Date): String = formatDates(
        locale.toLanguageTag().ifEmpty { "en-US" }, skeleton, timeZone.id, date.time.toDouble(), date.time.toDouble(),
    )

    companion object {
        fun getInstanceForSkeleton(skeleton: String, locale: Locale): DateFormat = DateFormat(skeleton, locale)
    }
}

class DateIntervalFormat private constructor(private val skeleton: String, private val locale: Locale) {
    var timeZone: TimeZone = TimeZone.GMT_ZONE

    fun format(interval: DateInterval, result: StringBuilder, fieldPosition: FieldPosition): StringBuilder =
        result.append(formatDates(
            locale.toLanguageTag().ifEmpty { "en-US" }, skeleton, timeZone.id,
            interval.fromDate.toDouble(), interval.toDate.toDouble(),
        ))

    companion object {
        fun getInstance(skeleton: String, locale: Locale): DateIntervalFormat = DateIntervalFormat(skeleton, locale)
    }
}

private fun formatDates(tag: String, skeleton: String, zone: String, first: Double, last: Double): String = js(
    """(() => {
        const options = { timeZone: zone };
        const month = /M+/.exec(skeleton)?.[0].length;
        if (month) options.month = ['numeric', '2-digit', 'short', 'long', 'narrow'][month - 1];
        if (skeleton.includes('y')) options.year = 'numeric';
        if (skeleton.includes('d')) options.day = 'numeric';
        if (skeleton.includes('H') || skeleton.includes('h')) {
            options.hour = 'numeric';
            options.hourCycle = skeleton.includes('H') ? 'h23' : 'h12';
        }
        if (skeleton.includes('m')) options.minute = '2-digit';
        const format = new Intl.DateTimeFormat(tag, options);
        return first === last ? format.format(first) : format.formatRange(first, last);
    })()""",
)
