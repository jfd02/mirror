package java.text

import java.util.Locale

class DateFormatSymbols(locale: Locale = Locale.getDefault(Locale.Category.FORMAT)) {
    private val row = localeRow(legacySymbols, locale)
    private var values = row.take(8).map { it.split('|').toTypedArray() }.toMutableList()
    private val settings = row[8].split('|')
    internal val firstDayOfWeek = settings[0].toInt()
    internal val minimalDays = settings[1].toInt()
    internal val zeroDigit = settings[2].first()
    internal val standaloneMonths get() = values[6]
    internal val shortStandaloneMonths get() = values[7]

    var eras: Array<String>
        get() = values[0].copyOf()
        set(value) { values[0] = value.copyOf() }
    var months: Array<String>
        get() = values[1].copyOf()
        set(value) { values[1] = value.copyOf() }
    var shortMonths: Array<String>
        get() = values[2].copyOf()
        set(value) { values[2] = value.copyOf() }
    var weekdays: Array<String>
        get() = values[3].copyOf()
        set(value) { values[3] = value.copyOf() }
    var shortWeekdays: Array<String>
        get() = values[4].copyOf()
        set(value) { values[4] = value.copyOf() }
    var amPmStrings: Array<String>
        get() = values[5].copyOf()
        set(value) { values[5] = value.copyOf() }

    fun clone(): DateFormatSymbols = DateFormatSymbols().also { copy ->
        copy.values = values.map { it.copyOf() }.toMutableList()
    }

    companion object {
        fun getInstance(locale: Locale = Locale.getDefault(Locale.Category.FORMAT)): DateFormatSymbols =
            DateFormatSymbols(locale)
    }
}
