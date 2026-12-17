package java.time

import java.time.temporal.ChronoField
import java.time.temporal.ChronoUnit
import java.time.temporal.Temporal
import java.time.temporal.TemporalAccessor
import java.time.temporal.TemporalUnit
import java.time.temporal.UnsupportedTemporalTypeException

class Year private constructor(val value: Int) : Comparable<Year>, Temporal {
    fun atMonth(month: Month): YearMonth = YearMonth.of(value, month)
    fun atMonth(month: Int): YearMonth = YearMonth.of(value, month)
    fun atDay(dayOfYear: Int): LocalDate {
        if (dayOfYear !in 1..length()) throw DateTimeException("Invalid day of year: $dayOfYear")
        return LocalDate.of(value, 1, 1).plusDays(dayOfYear.toLong() - 1)
    }
    fun isLeap(): Boolean = isoLeapYear(value)
    fun length(): Int = if (isLeap()) 366 else 365
    fun plusYears(years: Long): Year = of(atMonth(1).plusYears(years).year)
    fun minusYears(years: Long): Year = of(atMonth(1).minusYears(years).year)
    fun isBefore(other: Year): Boolean = this < other
    fun isAfter(other: Year): Boolean = this > other

    override fun getLong(field: ChronoField): Long = when (field) {
        ChronoField.YEAR, ChronoField.YEAR_OF_ERA, ChronoField.ERA -> atMonth(1).getLong(field)
        else -> throw UnsupportedTemporalTypeException("Unsupported field: $field")
    }
    override fun with(field: ChronoField, newValue: Long): Year {
        getLong(field)
        return of(atMonth(1).with(field, newValue).year)
    }
    override fun isSupported(unit: TemporalUnit): Boolean =
        if (unit is ChronoUnit) unit in ChronoUnit.YEARS..ChronoUnit.ERAS else unit.isSupportedBy(this)
    override fun plus(amountToAdd: Long, unit: TemporalUnit): Year {
        if (unit !is ChronoUnit) return unit.addTo(this, amountToAdd)
        checkUnit(unit)
        return of(atMonth(1).plus(amountToAdd, unit).year)
    }
    override fun until(endExclusive: Temporal, unit: TemporalUnit): Long {
        val end = from(endExclusive)
        if (unit !is ChronoUnit) return unit.between(this, end)
        checkUnit(unit)
        return atMonth(1).until(end.atMonth(1), unit)
    }

    private fun checkUnit(unit: ChronoUnit) {
        if (!isSupported(unit)) throw UnsupportedTemporalTypeException("Unsupported unit: $unit")
    }

    override fun compareTo(other: Year): Int = value.compareTo(other.value)
    override fun equals(other: Any?): Boolean = other is Year && other.value == value
    override fun hashCode(): Int = value
    override fun toString(): String = value.toString()

    companion object {
        const val MIN_VALUE = -999_999_999
        const val MAX_VALUE = 999_999_999
        fun of(year: Int): Year = Year(checkedField(ChronoField.YEAR, year.toLong(), MIN_VALUE..MAX_VALUE))
        fun now(): Year = of(LocalDate.now().year)
        fun from(temporal: TemporalAccessor): Year = if (temporal is Year) temporal else of(temporal.get(ChronoField.YEAR))
    }
}
