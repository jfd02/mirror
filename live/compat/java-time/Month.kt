package java.time

import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

enum class Month {
    JANUARY, FEBRUARY, MARCH, APRIL, MAY, JUNE, JULY, AUGUST, SEPTEMBER, OCTOBER, NOVEMBER, DECEMBER;

    val value: Int get() = ordinal + 1

    fun getDisplayName(style: TextStyle, locale: Locale): String {
        val pattern = when (style) {
            TextStyle.FULL -> "MMMM"
            TextStyle.FULL_STANDALONE -> "LLLL"
            TextStyle.SHORT -> "MMM"
            TextStyle.SHORT_STANDALONE -> "LLL"
            TextStyle.NARROW -> "MMMMM"
            TextStyle.NARROW_STANDALONE -> "LLLLL"
        }
        return LocalDate.of(2000, value, 1).format(DateTimeFormatter.ofPattern(pattern, locale))
    }

    companion object {
        fun of(month: Int): Month = entries.getOrNull(month - 1)
            ?: throw IllegalArgumentException("Invalid value for MonthOfYear: $month")
    }
}
