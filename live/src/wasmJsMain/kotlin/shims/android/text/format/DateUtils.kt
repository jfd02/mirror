package android.text.format

import java.util.Locale

object DateUtils {
    const val SECOND_IN_MILLIS = 1000L
    const val MINUTE_IN_MILLIS = 60 * SECOND_IN_MILLIS
    const val HOUR_IN_MILLIS = 60 * MINUTE_IN_MILLIS
    const val DAY_IN_MILLIS = 24 * HOUR_IN_MILLIS
    const val WEEK_IN_MILLIS = 7 * DAY_IN_MILLIS

    const val FORMAT_SHOW_YEAR = 0x00004
    const val FORMAT_NO_YEAR = 0x00008
    const val FORMAT_SHOW_DATE = 0x00010
    const val FORMAT_ABBREV_MONTH = 0x10000
    const val FORMAT_NUMERIC_DATE = 0x20000
    const val FORMAT_ABBREV_RELATIVE = 0x40000
    const val FORMAT_ABBREV_ALL = 0x80000

    fun getRelativeTimeSpanString(time: Long): CharSequence =
        getRelativeTimeSpanString(time, wallTime().toLong(), MINUTE_IN_MILLIS)

    fun getRelativeTimeSpanString(
        time: Long,
        now: Long,
        minResolution: Long,
        flags: Int = FORMAT_SHOW_DATE or FORMAT_SHOW_YEAR or FORMAT_ABBREV_MONTH,
    ): CharSequence = relativeTime(
        time.toDouble(), now.toDouble(), minResolution.toDouble(), Locale.getDefault().toLanguageTag().ifEmpty { "en-US" }, flags,
    )
}

private fun wallTime(): Double = js("Date.now()")

private fun relativeTime(time: Double, now: Double, minResolution: Double, locale: String, flags: Int): String = js(
    """(() => {
        const delta = time - now, duration = Math.abs(delta);
        const second = 1000, minute = 60 * second, hour = 60 * minute, day = 24 * hour, week = 7 * day;
        const abbreviated = (flags & 0xc0000) !== 0;
        const relative = (value, unit, numeric = 'always') =>
            new Intl.RelativeTimeFormat(locale, { style: abbreviated ? 'short' : 'long', numeric }).format(value, unit);
        const count = unit => (delta > 0 ? 1 : -1) * Math.floor(duration / unit);
        if (duration < minute && minResolution < minute) return relative(count(second), 'second');
        if (duration < hour && minResolution < hour) return relative(count(minute), 'minute');
        if (duration < day && minResolution < day) return relative(count(hour), 'hour');
        const date = new Date(time), today = new Date(now);
        if (duration < week && minResolution < week) {
            const localDay = d => Math.floor((d.getTime() - d.getTimezoneOffset() * minute) / day);
            const days = localDay(date) - localDay(today);
            return relative(days, 'day', Math.abs(days) <= 2 ? 'auto' : 'always');
        }
        if (minResolution === week) return relative(count(week), 'week');
        const showYear = (flags & 4) || (!(flags & 8) && date.getFullYear() !== today.getFullYear());
        const month = (flags & 0x20000) ? 'numeric' : (flags & 0x90000) ? 'short' : 'long';
        return new Intl.DateTimeFormat(locale, { month, day: 'numeric', year: showYear ? 'numeric' : undefined }).format(date);
    })()""",
)
