package java.time.format

import android.text.format.DateFormat
import java.time.chrono.IsoChronology
import java.util.Locale

object DateTimeFormatterBuilder {
    fun getLocalizedDateTimePattern(
        dateStyle: FormatStyle?,
        timeStyle: FormatStyle?,
        chronology: IsoChronology,
        locale: Locale,
    ): String {
        val date = when (dateStyle) {
            FormatStyle.FULL -> "EEEEyMMMMd"
            FormatStyle.LONG -> "yMMMMd"
            FormatStyle.MEDIUM -> "yMMMd"
            FormatStyle.SHORT -> "yyMd"
            null -> ""
        }
        val time = when (timeStyle) {
            FormatStyle.FULL, FormatStyle.LONG, FormatStyle.MEDIUM -> "jms"
            FormatStyle.SHORT -> "jm"
            null -> ""
        }
        require(date.isNotEmpty() || time.isNotEmpty())
        return DateFormat.getBestDateTimePattern(locale, date + time)
    }
}
