package java.util

class Date(var time: Long = currentDateMillis()) : Comparable<Date> {
    fun before(whenDate: Date): Boolean = time < whenDate.time
    fun after(whenDate: Date): Boolean = time > whenDate.time
    override fun compareTo(other: Date): Int = time.compareTo(other.time)
    override fun equals(other: Any?): Boolean = other is Date && time == other.time
    override fun hashCode(): Int = time.hashCode()
    fun clone(): Date = Date(time)

    override fun toString(): String {
        val zone = TimeZone.getDefault()
        val fields = legacyFields(time, zone.getOffset(time))
        val weekday = weekdays[fields.dayOfWeek - 1]
        val month = months[fields.month - 1]
        val day = twoDigits(fields.day)
        val clock = "${twoDigits(fields.hour)}:${twoDigits(fields.minute)}:${twoDigits(fields.second)}"
        val name = zone.getDisplayName(zone.inDaylightTime(this), TimeZone.SHORT, Locale.ENGLISH)
        return "$weekday $month $day $clock $name ${fields.year}"
    }

    private fun twoDigits(number: Int): String = number.toString().padStart(2, '0')

    private companion object {
        val weekdays = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
        val months = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
    }
}
