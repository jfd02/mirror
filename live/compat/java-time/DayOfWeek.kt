package java.time

import java.time.format.TextStyle
import java.util.Locale

enum class DayOfWeek {
    MONDAY, TUESDAY, WEDNESDAY, THURSDAY, FRIDAY, SATURDAY, SUNDAY;

    val value: Int get() = ordinal + 1

    fun plus(days: Long): DayOfWeek = entries[(ordinal + (days % 7).toInt() + 7) % 7]
    fun minus(days: Long): DayOfWeek = plus(-(days % 7))

    fun getDisplayName(style: TextStyle, locale: Locale): String = weekdayName(this, style, locale)

    companion object {
        fun of(dayOfWeek: Int): DayOfWeek {
            if (dayOfWeek !in 1..7) throw DateTimeException("Invalid value for DayOfWeek: $dayOfWeek")
            return entries[dayOfWeek - 1]
        }
    }
}
