package java.time

import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoField
import java.time.temporal.Temporal
import java.time.temporal.TemporalUnit
import java.time.temporal.UnsupportedTemporalTypeException
import java.time.temporal.addExact
import java.time.temporal.TemporalAdjuster
import java.time.temporal.TemporalAccessor
import kotlinx.datetime.DateTimeArithmeticException
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlinx.datetime.LocalDate as KDate
import kotlinx.datetime.LocalDateTime as KDateTime
import kotlinx.datetime.LocalTime as KTime
import kotlinx.datetime.UtcOffset
import kotlin.time.Clock as KClock
import kotlin.time.Instant as KInstant

open class DateTimeException(message: String, cause: Throwable? = null) : RuntimeException(message, cause)

data class LocalDate internal constructor(internal val value: KDate) : Comparable<LocalDate>, Temporal {
    override fun plus(amountToAdd: Long, unit: TemporalUnit): LocalDate = super.plus(amountToAdd, unit) as LocalDate
    override fun minus(amountToSubtract: Long, unit: TemporalUnit): LocalDate = super.minus(amountToSubtract, unit) as LocalDate
    override fun with(adjuster: TemporalAdjuster): LocalDate = adjuster.adjustInto(this) as LocalDate

    val year: Int get() = value.year
    val monthValue: Int get() = value.month.ordinal + 1
    val month: Month get() = Month.of(monthValue)
    val dayOfMonth: Int get() = value.day
    val dayOfYear: Int get() = value.dayOfYear
    val dayOfWeek: DayOfWeek get() = DayOfWeek.of(value.dayOfWeek.ordinal + 1)

    fun plusDays(days: Long): LocalDate {
        val epochDay = value.toEpochDays()
        val result = epochDay + days
        if (days > 0 && result < epochDay || days < 0 && result > epochDay) throw ArithmeticException("long overflow")
        if (result !in MIN.value.toEpochDays()..MAX.value.toEpochDays()) {
            throw DateTimeException("Invalid value for EpochDay: $result")
        }
        return LocalDate(KDate.fromEpochDays(result))
    }
    fun minusDays(days: Long): LocalDate =
        if (days == Long.MIN_VALUE) plusDays(Long.MAX_VALUE).plusDays(1) else plusDays(-days)
    fun plusWeeks(weeks: Long): LocalDate {
        if (weeks !in Long.MIN_VALUE / 7..Long.MAX_VALUE / 7) throw ArithmeticException("long overflow")
        return plusDays(weeks * 7)
    }
    fun minusWeeks(weeks: Long): LocalDate =
        if (weeks == Long.MIN_VALUE) plusWeeks(Long.MAX_VALUE).plusWeeks(1) else plusWeeks(-weeks)
    fun plusMonths(months: Long): LocalDate = with(ChronoField.PROLEPTIC_MONTH, prolepticMonth + months)
    fun minusMonths(months: Long): LocalDate =
        if (months == Long.MIN_VALUE) plusMonths(Long.MAX_VALUE).plusMonths(1) else plusMonths(-months)
    fun plusYears(years: Long): LocalDate = with(ChronoField.YEAR, year + years)
    fun minusYears(years: Long): LocalDate =
        if (years == Long.MIN_VALUE) plusYears(Long.MAX_VALUE).plusYears(1) else plusYears(-years)

    private val prolepticMonth: Long get() = year * 12L + monthValue - 1
    fun toEpochDay(): Long = value.toEpochDays()
    fun isLeapYear(): Boolean = isoLeapYear(year)
    fun lengthOfYear(): Int = if (isLeapYear()) 366 else 365

    override fun getLong(field: ChronoField): Long = when (field) {
        ChronoField.DAY_OF_WEEK -> dayOfWeek.value.toLong()
        ChronoField.DAY_OF_MONTH -> dayOfMonth.toLong()
        ChronoField.DAY_OF_YEAR -> dayOfYear.toLong()
        ChronoField.EPOCH_DAY -> toEpochDay()
        ChronoField.MONTH_OF_YEAR -> monthValue.toLong()
        ChronoField.PROLEPTIC_MONTH -> prolepticMonth
        ChronoField.YEAR -> year.toLong()
        ChronoField.YEAR_OF_ERA -> if (year >= 1) year.toLong() else 1L - year
        ChronoField.ERA -> if (year >= 1) 1 else 0
        else -> super.getLong(field)
    }

    override fun with(field: ChronoField, newValue: Long): LocalDate = when (field) {
        ChronoField.DAY_OF_WEEK -> plusDays(checkedField(field, newValue, 1..7) - dayOfWeek.value.toLong())
        ChronoField.DAY_OF_MONTH -> withDayOfMonth(checkedField(field, newValue, 1..31))
        ChronoField.DAY_OF_YEAR -> withDayOfYear(checkedField(field, newValue, 1..lengthOfYear()))
        ChronoField.EPOCH_DAY -> plusDays(addExact(newValue, -toEpochDay()))
        ChronoField.MONTH_OF_YEAR -> withMonth(checkedField(field, newValue, 1..12))
        ChronoField.PROLEPTIC_MONTH -> {
            val month = newValue.mod(12)
            val year = newValue / 12 - if (newValue < 0 && month != 0) 1 else 0
            resolveDate(year, month + 1, dayOfMonth)
        }
        ChronoField.YEAR -> resolveDate(newValue, monthValue, dayOfMonth)
        ChronoField.YEAR_OF_ERA -> {
            val yearOfEra = checkedField(field, newValue, 1..1_000_000_000).toLong()
            resolveDate(if (year >= 1) yearOfEra else 1 - yearOfEra, monthValue, dayOfMonth)
        }
        ChronoField.ERA -> {
            checkedField(field, newValue, 0..1)
            if (newValue == getLong(field)) this else withYear(1 - year)
        }
        else -> throw UnsupportedTemporalTypeException("Unsupported field: $field")
    }
    fun withDayOfMonth(day: Int): LocalDate = of(year, monthValue, day)
    fun withMonth(month: Int): LocalDate {
        checkedField(ChronoField.MONTH_OF_YEAR, month.toLong(), 1..12)
        return resolveDate(year.toLong(), month, dayOfMonth)
    }
    fun withYear(year: Int): LocalDate = plusYears(year.toLong() - this.year)
    fun withDayOfYear(day: Int): LocalDate {
        val first = of(year, 1, 1)
        val date = first.plusDays(day.toLong() - 1)
        if (date.year != year) throw DateTimeException("Invalid day of year: $day")
        return date
    }
    fun daysUntil(other: LocalDate): Long = other.value.toEpochDays() - value.toEpochDays()
    fun isBefore(other: LocalDate): Boolean = this < other
    fun isAfter(other: LocalDate): Boolean = this > other
    fun lengthOfMonth(): Int = isoMonthLength(year, monthValue)
    fun atTime(time: LocalTime): LocalDateTime = LocalDateTime(KDateTime(value, time.value))
    fun atTime(hour: Int, minute: Int, second: Int = 0, nano: Int = 0): LocalDateTime = atTime(LocalTime.of(hour, minute, second, nano))
    fun atStartOfDay(): LocalDateTime = LocalDateTime(KDateTime(value, KTime(0, 0)))
    fun atStartOfDay(zone: ZoneId): ZonedDateTime = ZonedDateTime.ofInstant(Instant(value.atStartOfDayIn(zone.timeZone)), zone)
    fun format(formatter: DateTimeFormatter): String = formatter.format(this)
    override fun compareTo(other: LocalDate): Int = value.compareTo(other.value)
    override fun toString(): String = value.toString()

    companion object {
        val MIN = of(-999_999_999, 1, 1)
        val MAX = of(999_999_999, 12, 31)
        fun of(year: Int, month: Int, day: Int): LocalDate = try {
            LocalDate(KDate(year, month, day))
        } catch (error: IllegalArgumentException) {
            throw DateTimeException(error.message.orEmpty(), error)
        }
        fun of(year: Int, month: Month, dayOfMonth: Int): LocalDate = of(year, month.value, dayOfMonth)
        fun from(temporal: TemporalAccessor): LocalDate = when (temporal) {
            is LocalDate -> temporal
            is LocalDateTime -> temporal.toLocalDate()
            is OffsetDateTime -> temporal.toLocalDate()
            is ZonedDateTime -> temporal.toLocalDate()
            else -> try {
                ofEpochDay(temporal.getLong(ChronoField.EPOCH_DAY))
            } catch (error: DateTimeException) {
                throw DateTimeException("Unable to obtain LocalDate from TemporalAccessor: $temporal", error)
            }
        }
        fun ofEpochDay(epochDay: Long): LocalDate = of(1970, 1, 1).plusDays(epochDay)
        fun parse(value: String): LocalDate = LocalDate(KDate.parse(value))
        fun parse(value: CharSequence, formatter: DateTimeFormatter): LocalDate = formatter.parseLocalDate(value)
        fun now(): LocalDate = now(Clock.systemDefaultZone())
        fun now(zone: ZoneId): LocalDate = now(Clock.system(zone))
        fun now(clock: Clock): LocalDate = clock.localDateTime().toLocalDate()
    }
}

data class LocalTime internal constructor(internal val value: KTime) : Comparable<LocalTime>, Temporal {
    override fun plus(amountToAdd: Long, unit: TemporalUnit): LocalTime = super.plus(amountToAdd, unit) as LocalTime
    override fun minus(amountToSubtract: Long, unit: TemporalUnit): LocalTime = super.minus(amountToSubtract, unit) as LocalTime
    override fun with(adjuster: TemporalAdjuster): LocalTime = adjuster.adjustInto(this) as LocalTime

    val hour: Int get() = value.hour
    val minute: Int get() = value.minute
    val second: Int get() = value.second
    val nano: Int get() = value.nanosecond

    fun toSecondOfDay(): Int = value.toSecondOfDay()
    fun format(formatter: DateTimeFormatter): String = formatter.format(this)
    fun withSecond(second: Int): LocalTime = of(hour, minute, second, nano)
    fun withNano(nano: Int): LocalTime = of(hour, minute, second, nano)
    fun plusSeconds(seconds: Long): LocalTime {
        val daySeconds = 86_400
        val secondOfDay = (toSecondOfDay() + seconds.mod(daySeconds)).mod(daySeconds)
        return of(secondOfDay / 3600, secondOfDay / 60 % 60, secondOfDay % 60, nano)
    }
    fun minusSeconds(seconds: Long): LocalTime = plusSeconds(-(seconds % 86_400))
    override fun getLong(field: ChronoField): Long = when (field) {
        ChronoField.CLOCK_HOUR_OF_AMPM -> ((hour + 11) % 12 + 1).toLong()
        ChronoField.AMPM_OF_DAY -> (hour / 12).toLong()
        else -> super.getLong(field)
    }
    override fun with(field: ChronoField, newValue: Long): LocalTime {
        val newHour = when (field) {
            ChronoField.CLOCK_HOUR_OF_AMPM -> {
                require(newValue in 1..12)
                (hour / 12) * 12 + newValue.toInt() % 12
            }
            ChronoField.AMPM_OF_DAY -> {
                require(newValue in 0..1)
                hour % 12 + newValue.toInt() * 12
            }
            else -> throw UnsupportedTemporalTypeException("Unsupported field: $field")
        }
        return of(newHour, minute, second, nano)
    }
    fun isBefore(other: LocalTime): Boolean = this < other
    fun isAfter(other: LocalTime): Boolean = this > other
    override fun compareTo(other: LocalTime): Int = value.compareTo(other.value)
    override fun toString(): String = value.toString()

    companion object {
        val MAX = of(23, 59, 59, 999_999_999)
        internal fun fromNanoOfDay(nanos: Long): LocalTime = LocalTime(KTime.fromNanosecondOfDay(nanos))
        fun of(hour: Int, minute: Int, second: Int = 0, nano: Int = 0): LocalTime =
            LocalTime(KTime(hour, minute, second, nano))
        fun parse(value: String): LocalTime = LocalTime(KTime.parse(value))
        fun now(): LocalTime = now(Clock.systemDefaultZone())
        fun now(zone: ZoneId): LocalTime = now(Clock.system(zone))
        fun now(clock: Clock): LocalTime = clock.localDateTime().toLocalTime()
    }
}

data class LocalDateTime internal constructor(internal val value: KDateTime) : Comparable<LocalDateTime>, Temporal {
    override fun plus(amountToAdd: Long, unit: TemporalUnit): LocalDateTime = super.plus(amountToAdd, unit) as LocalDateTime
    override fun minus(amountToSubtract: Long, unit: TemporalUnit): LocalDateTime = super.minus(amountToSubtract, unit) as LocalDateTime
    override fun with(adjuster: TemporalAdjuster): LocalDateTime = adjuster.adjustInto(this) as LocalDateTime

    override fun getLong(field: ChronoField): Long =
        if (field.isClockField) toLocalTime().getLong(field) else toLocalDate().getLong(field)
    override fun with(field: ChronoField, newValue: Long): LocalDateTime =
        if (field.isClockField) {
            val time = toLocalTime().with(field, newValue)
            toLocalDate().atTime(time)
        } else {
            val date = toLocalDate().with(field, newValue)
            date.atTime(toLocalTime())
        }

    val year: Int get() = value.year
    val month: Month get() = toLocalDate().month
    val hour: Int get() = value.hour
    val minute: Int get() = value.minute
    val second: Int get() = value.second
    val nano: Int get() = value.nanosecond
    val dayOfWeek: DayOfWeek get() = toLocalDate().dayOfWeek

    fun toLocalDate(): LocalDate = LocalDate(value.date)
    fun toLocalTime(): LocalTime = LocalTime(value.time)
    fun plusDays(days: Long): LocalDateTime = toLocalDate().plusDays(days).atTime(toLocalTime())
    fun minusDays(days: Long): LocalDateTime = toLocalDate().minusDays(days).atTime(toLocalTime())
    fun plusMonths(months: Long): LocalDateTime = toLocalDate().plusMonths(months).atTime(toLocalTime())
    fun minusMonths(months: Long): LocalDateTime = toLocalDate().minusMonths(months).atTime(toLocalTime())
    fun plusYears(years: Long): LocalDateTime = toLocalDate().plusYears(years).atTime(toLocalTime())
    fun minusYears(years: Long): LocalDateTime = LocalDateTime(KDateTime(value.date.minus(years, DateTimeUnit.YEAR), value.time))
    fun isBefore(other: LocalDateTime): Boolean = this < other
    fun isAfter(other: LocalDateTime): Boolean = this > other
    // Local arithmetic crosses calendar days without applying a system time zone or daylight saving shift.
    fun plusSeconds(seconds: Long): LocalDateTime =
        LocalDateTime(value.toInstant(UtcOffset.ZERO).plus(seconds, DateTimeUnit.SECOND).toLocalDateTime(TimeZone.UTC))
    fun minusSeconds(seconds: Long): LocalDateTime =
        LocalDateTime(value.toInstant(UtcOffset.ZERO).minus(seconds, DateTimeUnit.SECOND).toLocalDateTime(TimeZone.UTC))
    fun minusNanos(nanos: Long): LocalDateTime =
        LocalDateTime(value.toInstant(UtcOffset.ZERO).minus(nanos, DateTimeUnit.NANOSECOND).toLocalDateTime(TimeZone.UTC))
    fun withHour(hour: Int): LocalDateTime = LocalDateTime(KDateTime(value.date, KTime(hour, minute, second, nano)))
    fun withMinute(minute: Int): LocalDateTime = LocalDateTime(KDateTime(value.date, KTime(hour, minute, second, nano)))
    fun withSecond(second: Int): LocalDateTime = toLocalDate().atTime(toLocalTime().withSecond(second))
    fun withNano(nano: Int): LocalDateTime = toLocalDate().atTime(toLocalTime().withNano(nano))
    fun toInstant(offset: ZoneOffset): Instant = Instant(value.toInstant(offset.value))
    fun toEpochSecond(offset: ZoneOffset): Long = value.toInstant(offset.value).epochSeconds
    fun format(formatter: DateTimeFormatter): String = formatter.format(this)
    fun atZone(zone: ZoneId): ZonedDateTime = ZonedDateTime.of(this, zone)
    override fun compareTo(other: LocalDateTime): Int = value.compareTo(other.value)
    override fun toString(): String = value.toString()

    companion object {
        fun of(year: Int, month: Int, day: Int, hour: Int, minute: Int, second: Int = 0, nano: Int = 0): LocalDateTime =
            LocalDateTime(KDateTime(year, month, day, hour, minute, second, nano))
        fun now(): LocalDateTime = now(Clock.systemDefaultZone())
        fun now(zone: ZoneId): LocalDateTime = now(Clock.system(zone))
        fun now(clock: Clock): LocalDateTime = clock.localDateTime()
        fun ofInstant(instant: Instant, zone: ZoneId): LocalDateTime = LocalDateTime(instant.value.toLocalDateTime(zone.timeZone))
        fun ofEpochSecond(epochSecond: Long, nanoOfSecond: Int, offset: ZoneOffset): LocalDateTime {
            require(nanoOfSecond in 0..999_999_999)
            return ofInstant(Instant(KInstant.fromEpochSeconds(epochSecond, nanoOfSecond)), offset)
        }
        fun parse(value: String): LocalDateTime = LocalDateTime(KDateTime.parse(value))
        fun parse(value: CharSequence, formatter: DateTimeFormatter): LocalDateTime = formatter.parseLocalDateTime(value)
    }
}

data class OffsetDateTime internal constructor(private val dateTime: LocalDateTime, val offset: ZoneOffset) :
    Comparable<OffsetDateTime>, Temporal {
    override fun plus(amountToAdd: Long, unit: TemporalUnit): OffsetDateTime = super.plus(amountToAdd, unit) as OffsetDateTime
    override fun minus(amountToSubtract: Long, unit: TemporalUnit): OffsetDateTime = super.minus(amountToSubtract, unit) as OffsetDateTime
    override fun with(adjuster: TemporalAdjuster): OffsetDateTime = adjuster.adjustInto(this) as OffsetDateTime

    override fun getLong(field: ChronoField): Long =
        if (field.isClockField) toLocalTime().getLong(field) else toLocalDate().getLong(field)
    override fun with(field: ChronoField, newValue: Long): OffsetDateTime =
        if (field.isClockField) {
            val time = toLocalTime().with(field, newValue)
            OffsetDateTime(toLocalDate().atTime(time), offset)
        } else {
            val date = toLocalDate().with(field, newValue)
            OffsetDateTime(date.atTime(toLocalTime()), offset)
        }

    val year: Int get() = dateTime.value.year
    val monthValue: Int get() = dateTime.value.month.ordinal + 1
    val dayOfMonth: Int get() = dateTime.value.day
    fun toLocalDate(): LocalDate = dateTime.toLocalDate()
    fun toLocalDateTime(): LocalDateTime = dateTime
    fun toLocalTime(): LocalTime = dateTime.toLocalTime()
    fun toInstant(): Instant = dateTime.toInstant(offset)
    fun toEpochSecond(): Long = toInstant().epochSecond
    fun atZoneSameInstant(zone: ZoneId): ZonedDateTime = ZonedDateTime.ofInstant(toInstant(), zone)
    fun plusMonths(months: Long): OffsetDateTime = OffsetDateTime(dateTime.plusMonths(months), offset)
    fun plusYears(years: Long): OffsetDateTime = OffsetDateTime(dateTime.plusYears(years), offset)
    fun format(formatter: DateTimeFormatter): String = formatter.format(this)
    override fun compareTo(other: OffsetDateTime): Int =
        toInstant().compareTo(other.toInstant()).takeIf { it != 0 } ?: dateTime.compareTo(other.dateTime)
    override fun toString(): String = "$dateTime$offset"

    companion object {
        val MIN = of(-999_999_999, 1, 1, 0, 0, 0, 0, ZoneOffset.of("+18:00"))
        fun of(year: Int, month: Int, day: Int, hour: Int, minute: Int, second: Int, nano: Int, offset: ZoneOffset) =
            OffsetDateTime(LocalDateTime.of(year, month, day, hour, minute, second, nano), offset)
        fun now(): OffsetDateTime = now(Clock.systemDefaultZone())
        fun now(zone: ZoneId): OffsetDateTime = now(Clock.system(zone))
        fun now(clock: Clock): OffsetDateTime = ofInstant(clock.instant(), clock.zone)
        fun ofInstant(instant: Instant, zone: ZoneId): OffsetDateTime = instant.atOffset(zone.offsetAt(instant))
        fun parse(text: CharSequence): OffsetDateTime = parse(text, DateTimeFormatter.ISO_OFFSET_DATE_TIME)
        fun parse(text: CharSequence, formatter: DateTimeFormatter): OffsetDateTime = formatter.parseOffsetDateTime(text)
    }
}

data class Instant internal constructor(internal val value: KInstant) : Comparable<Instant>, Temporal {
    override fun plus(amountToAdd: Long, unit: TemporalUnit): Instant = super.plus(amountToAdd, unit) as Instant
    override fun minus(amountToSubtract: Long, unit: TemporalUnit): Instant = super.minus(amountToSubtract, unit) as Instant
    override fun with(adjuster: TemporalAdjuster): Instant = adjuster.adjustInto(this) as Instant

    val epochSecond: Long get() = value.epochSeconds
    val nano: Int get() = value.nanosecondsOfSecond
    fun atOffset(offset: ZoneOffset): OffsetDateTime = try {
        OffsetDateTime(LocalDateTime.ofInstant(this, offset), offset)
    } catch (error: DateTimeArithmeticException) {
        throw DateTimeException("Instant $value is outside the calendar range at $offset", error)
    }
    fun atZone(zone: ZoneId): ZonedDateTime = ZonedDateTime.ofInstant(this, zone)
    fun toEpochMilli(): Long = value.toEpochMilliseconds()
    internal fun plusExact(seconds: Long, nanos: Long): Instant {
        val nanoAdjustment = nano + nanos
        val adjustment = (nanoAdjustment - nanoAdjustment.mod(1_000_000_000)) / 1_000_000_000
        val epoch = addExact(addExact(epochSecond, seconds), adjustment)
        if (epoch !in -31_557_014_167_219_200L..31_556_889_864_403_199L) {
            throw DateTimeException("Instant exceeds minimum or maximum instant")
        }
        return Instant(KInstant.fromEpochSeconds(epoch, nanoAdjustment.mod(1_000_000_000)))
    }
    fun plusSeconds(seconds: Long): Instant = Instant(value.plus(seconds, DateTimeUnit.SECOND))
    fun minusSeconds(seconds: Long): Instant = Instant(value.minus(seconds, DateTimeUnit.SECOND))
    fun isBefore(other: Instant): Boolean = this < other
    fun isAfter(other: Instant): Boolean = this > other
    override fun compareTo(other: Instant): Int = value.compareTo(other.value)
    override fun toString(): String = value.toString()

    companion object {
        val EPOCH = ofEpochMilli(0)
        fun now(): Instant = Instant(KClock.System.now())
        fun ofEpochMilli(millis: Long): Instant = Instant(KInstant.fromEpochMilliseconds(millis))
        fun ofEpochSecond(seconds: Long): Instant = Instant(KInstant.fromEpochSeconds(seconds))
        fun parse(value: String): Instant = Instant(KInstant.parse(value))
    }
}

class Clock private constructor(private val clock: KClock, val zone: ZoneId) {
    fun instant(): Instant = Instant(clock.now())
    fun millis(): Long = instant().toEpochMilli()
    internal fun localDateTime(): LocalDateTime = LocalDateTime.ofInstant(instant(), zone)

    companion object {
        fun systemDefaultZone(): Clock = system(ZoneId.systemDefault())
        fun systemUTC(): Clock = system(ZoneOffset.UTC)
        fun system(zone: ZoneId): Clock = Clock(KClock.System, zone)
        fun fixed(instant: Instant, zone: ZoneId): Clock = Clock(object : KClock {
            override fun now(): KInstant = instant.value
        }, zone)
    }
}

internal fun isoLeapYear(year: Int): Boolean = year % 4 == 0 && (year % 100 != 0 || year % 400 == 0)

internal fun isoMonthLength(year: Int, month: Int): Int = when (month) {
    2 -> if (isoLeapYear(year)) 29 else 28
    4, 6, 9, 11 -> 30
    else -> 31
}

internal fun checkedField(field: ChronoField, value: Long, range: IntRange): Int {
    if (value !in range.first.toLong()..range.last.toLong()) throw DateTimeException("Invalid value for $field: $value")
    return value.toInt()
}

private fun resolveDate(year: Long, month: Int, day: Int): LocalDate {
    val checkedYear = checkedField(ChronoField.YEAR, year, -999_999_999..999_999_999)
    return LocalDate.of(checkedYear, month, minOf(day, isoMonthLength(checkedYear, month)))
}

internal val ChronoField.isClockField: Boolean
    get() = this == ChronoField.CLOCK_HOUR_OF_AMPM || this == ChronoField.AMPM_OF_DAY
