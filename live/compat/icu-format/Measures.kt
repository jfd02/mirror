package android.icu.util

import java.util.Locale

class Measure(val number: Number, val unit: MeasureUnit)

enum class MeasureUnit(internal val identifier: String) {
    HOUR("hour"), MINUTE("minute"), SECOND("second"),
}

class ULocale internal constructor(internal val locale: Locale) {
    companion object {
        fun forLocale(locale: Locale): ULocale = ULocale(locale)
    }
}

class DateInterval(val fromDate: Long, val toDate: Long)

class TimeZone private constructor(internal val id: String) {
    companion object {
        val GMT_ZONE = TimeZone("UTC")
    }
}
