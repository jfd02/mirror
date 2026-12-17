package java.util

open class Calendar protected constructor(var timeInMillis: Long, var timeZone: TimeZone = TimeZone.getDefault()) {
    var time: Date
        get() = Date(timeInMillis)
        set(value) { timeInMillis = value.time }
    var isLenient: Boolean = true
    var firstDayOfWeek: Int = SUNDAY
    var minimalDaysInFirstWeek: Int = 1

    internal fun fields(): LegacyDateFields = legacyFields(timeInMillis, timeZone.getOffset(timeInMillis))

    fun get(field: Int): Int {
        val fields = fields()
        return when (field) {
            ERA -> if (fields.year < 1) 0 else 1
            YEAR -> if (fields.year < 1) 1 - fields.year else fields.year
            MONTH -> fields.month - 1
            DAY_OF_MONTH -> fields.day
            DAY_OF_YEAR -> fields.dayOfYear
            DAY_OF_WEEK -> fields.dayOfWeek
            DAY_OF_WEEK_IN_MONTH -> (fields.day - 1) / 7 + 1
            AM_PM -> fields.hour / 12
            HOUR -> fields.hour % 12
            HOUR_OF_DAY -> fields.hour
            MINUTE -> fields.minute
            SECOND -> fields.second
            MILLISECOND -> fields.millis
            ZONE_OFFSET -> timeZone.rawOffset
            DST_OFFSET -> timeZone.getOffset(timeInMillis) - timeZone.rawOffset
            else -> throw IllegalArgumentException("Unsupported Calendar field: $field")
        }
    }

    fun clear() { timeInMillis = legacyToInstant(0, 0, timeZone) }
    fun set(year: Int, month: Int, date: Int, hourOfDay: Int = 0, minute: Int = 0, second: Int = 0) {
        timeInMillis = legacyToInstant(legacyEpochDay(year, month + 1, date),
            (hourOfDay * 3_600L + minute * 60L + second) * 1_000 + get(MILLISECOND), timeZone)
    }

    companion object {
        const val ERA = 0
        const val YEAR = 1
        const val MONTH = 2
        const val WEEK_OF_YEAR = 3
        const val WEEK_OF_MONTH = 4
        const val DATE = 5
        const val DAY_OF_MONTH = DATE
        const val DAY_OF_YEAR = 6
        const val DAY_OF_WEEK = 7
        const val DAY_OF_WEEK_IN_MONTH = 8
        const val AM_PM = 9
        const val HOUR = 10
        const val HOUR_OF_DAY = 11
        const val MINUTE = 12
        const val SECOND = 13
        const val MILLISECOND = 14
        const val ZONE_OFFSET = 15
        const val DST_OFFSET = 16
        const val SUNDAY = 1
        const val MONDAY = 2
        const val SATURDAY = 7
        const val JANUARY = 0
        const val FEBRUARY = 1
        const val DECEMBER = 11

        fun getInstance(): Calendar = getInstance(TimeZone.getDefault(), Locale.getDefault(Locale.Category.FORMAT))
        fun getInstance(zone: TimeZone): Calendar = getInstance(zone, Locale.getDefault(Locale.Category.FORMAT))
        fun getInstance(locale: Locale): Calendar = getInstance(TimeZone.getDefault(), locale)
        fun getInstance(zone: TimeZone, locale: Locale): Calendar = GregorianCalendar(zone, locale)
    }
}

class GregorianCalendar(zone: TimeZone = TimeZone.getDefault(), locale: Locale = Locale.getDefault(Locale.Category.FORMAT)) :
    Calendar(currentDateMillis(), zone) {
    init {
        if (locale.country in setOf("GB", "DE", "FR")) {
            firstDayOfWeek = MONDAY
            minimalDaysInFirstWeek = 4
        }
    }
}
