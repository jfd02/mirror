package java.time.temporal

import java.time.DayOfWeek
import java.util.Calendar
import java.util.Locale

data class WeekFields private constructor(val firstDayOfWeek: DayOfWeek, val minimalDaysInFirstWeek: Int) {
    companion object {
        val ISO = of(DayOfWeek.MONDAY, 4)
        val SUNDAY_START = of(DayOfWeek.SUNDAY, 1)

        fun of(firstDayOfWeek: DayOfWeek, minimalDaysInFirstWeek: Int): WeekFields {
            require(minimalDaysInFirstWeek in 1..7) { "Minimal number of days is invalid" }
            return WeekFields(firstDayOfWeek, minimalDaysInFirstWeek)
        }

        fun of(locale: Locale): WeekFields {
            val region = locale.country
            val data = browserWeekInfo(if (region.isEmpty()) "und" else "und-$region")
            if (data != 0) return of(DayOfWeek.of(data / 8), data % 8)
            val calendar = Calendar.getInstance(locale)
            return of(DayOfWeek.of((calendar.firstDayOfWeek + 5) % 7 + 1), calendar.minimalDaysInFirstWeek)
        }
    }
}

private fun browserWeekInfo(tag: String): Int = js("""{
    try {
        const locale = new Intl.Locale(tag);
        const info = locale.getWeekInfo?.() ?? locale.weekInfo;
        return info ? info.firstDay * 8 + info.minimalDays : 0;
    } catch (_) { return 0; }
}""")
