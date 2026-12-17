package java.util

internal const val MILLIS_PER_DAY = 86_400_000L
private const val GREGORIAN_START = -141_427L // 1582-10-15 Gregorian follows 1582-10-04 Julian.

internal data class LegacyDateFields(
    val year: Int, val month: Int, val day: Int, val epochDay: Long, val millisOfDay: Int,
) {
    val dayOfWeek: Int get() = legacyDayOfWeek(epochDay)
    val dayOfYear: Int get() = (epochDay - legacyEpochDay(year, 1, 1)).toInt() + 1
    val hour: Int get() = millisOfDay / 3_600_000
    val minute: Int get() = millisOfDay / 60_000 % 60
    val second: Int get() = millisOfDay / 1_000 % 60
    val millis: Int get() = millisOfDay % 1_000
}

internal fun legacyFields(instant: Long, offset: Int): LegacyDateFields {
    val localMillis = instant.mod(MILLIS_PER_DAY) + offset
    val epochDay = floorDivide(instant, MILLIS_PER_DAY) + floorDivide(localMillis, MILLIS_PER_DAY)
    val gregorian = epochDay >= GREGORIAN_START
    // Estimate the year with whole 400-year Gregorian or 4-year Julian cycles.
    val year = if (gregorian) floorDivide(400 * (epochDay + 719_528), 146_097)
        else floorDivide(4 * (epochDay + 719_530), 1_461)
    var actualYear = year.toInt()
    if (epochDay < epochDay(actualYear, 1, gregorian)) actualYear--
    if (epochDay >= epochDay(actualYear + 1, 1, gregorian)) actualYear++
    var month = 12
    while (epochDay < epochDay(actualYear, month, gregorian)) month--
    val day = (epochDay - epochDay(actualYear, month, gregorian)).toInt() + 1
    return LegacyDateFields(actualYear, month, day, epochDay, localMillis.mod(MILLIS_PER_DAY).toInt())
}

internal fun legacyEpochDay(year: Int, month: Int, day: Int): Long {
    val monthZero = month.toLong() - 1
    val normalizedYear = (year + floorDivide(monthZero, 12)).toInt()
    val normalizedMonth = monthZero.mod(12) + 1
    val gregorian = epochDay(normalizedYear, normalizedMonth, true) + day - 1
    return if (gregorian >= GREGORIAN_START) gregorian else epochDay(normalizedYear, normalizedMonth, false) + day - 1
}

private fun epochDay(year: Int, month: Int, gregorian: Boolean): Long {
    val previous = year.toLong() - 1
    val leapDays = floorDivide(previous, 4) -
        if (gregorian) floorDivide(previous, 100) - floorDivide(previous, 400) else 0
    val leap = year % 4 == 0 && (!gregorian || year % 100 != 0 || year % 400 == 0)
    val daysBeforeMonth = (367 * month - 362) / 12 - if (month <= 2) 0 else if (leap) 1 else 2
    return previous * 365 + leapDays + daysBeforeMonth - if (gregorian) 719_162 else 719_164
}

internal fun legacyDayOfWeek(epochDay: Long): Int = (epochDay + 4).mod(7) + 1

internal fun floorDivide(value: Long, divisor: Long): Long =
    value / divisor - if (value < 0 && value % divisor != 0L) 1 else 0

internal fun legacyToInstant(epochDay: Long, millisOfDay: Long, zone: TimeZone): Long {
    val local = epochDay * MILLIS_PER_DAY + millisOfDay
    val standard = local - zone.rawOffset
    // Test the offset after the wall time as well. A fold uses standard time and a gap is carried forward.
    val offsetAfter = zone.getOffset(standard + MILLIS_PER_DAY)
    val candidate = local - offsetAfter
    return if (zone.getOffset(candidate) == offsetAfter) candidate else local - zone.getOffset(standard - MILLIS_PER_DAY)
}

internal fun currentDateMillis(): Long = browserMillis().toLong()
private fun browserMillis(): Double = js("Date.now()")
