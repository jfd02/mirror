package java.time

import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoField
import java.time.temporal.ChronoUnit
import java.time.temporal.Temporal
import java.time.temporal.TemporalAdjuster
import java.time.temporal.TemporalUnit
import kotlinx.datetime.DateTimeArithmeticException
import kotlinx.datetime.toInstant

data class ZonedDateTime private constructor(private val instant: Instant, val zone: ZoneId) :
    Comparable<ZonedDateTime>, Temporal {
    override fun plus(amountToAdd: Long, unit: TemporalUnit): ZonedDateTime = super.plus(amountToAdd, unit) as ZonedDateTime
    override fun minus(amountToSubtract: Long, unit: TemporalUnit): ZonedDateTime = super.minus(amountToSubtract, unit) as ZonedDateTime
    override fun with(adjuster: TemporalAdjuster): ZonedDateTime = adjuster.adjustInto(this) as ZonedDateTime
    override fun getLong(field: ChronoField): Long = toLocalDateTime().getLong(field)
    override fun with(field: ChronoField, newValue: Long): ZonedDateTime =
        ofLocal(toLocalDateTime().with(field, newValue), zone, offset)

    internal fun addChronoUnit(unit: ChronoUnit, amount: Long): ZonedDateTime {
        val local = unit.addLocal(toLocalDateTime(), amount)
        return if (unit.isDateBased) ofLocal(local, zone, offset) else ofInstant(local.toInstant(offset), zone)
    }

    val offset: ZoneOffset get() = zone.offsetAt(instant)
    val year: Int get() = toLocalDate().year
    val month: Month get() = toLocalDate().month
    val monthValue: Int get() = toLocalDate().monthValue
    val dayOfMonth: Int get() = toLocalDate().dayOfMonth
    val dayOfWeek: DayOfWeek get() = toLocalDate().dayOfWeek
    val hour: Int get() = toLocalTime().hour
    val minute: Int get() = toLocalTime().minute
    val second: Int get() = toLocalTime().second
    val nano: Int get() = toLocalTime().nano

    fun toInstant(): Instant = instant
    fun toEpochSecond(): Long = instant.epochSecond
    fun toLocalDateTime(): LocalDateTime = LocalDateTime.ofInstant(instant, offset)
    fun toLocalDate(): LocalDate = toLocalDateTime().toLocalDate()
    fun toLocalTime(): LocalTime = toLocalDateTime().toLocalTime()
    fun toOffsetDateTime(): OffsetDateTime = OffsetDateTime(toLocalDateTime(), offset)
    fun withZoneSameInstant(zone: ZoneId): ZonedDateTime = ofInstant(instant, zone)

    // Date-based amounts follow the local calendar and prefer the old offset in an overlap.
    fun plusYears(years: Long): ZonedDateTime = plusDate { it.plusYears(years) }
    fun plusMonths(months: Long): ZonedDateTime = plusDate { it.plusMonths(months) }
    fun plusWeeks(weeks: Long): ZonedDateTime = plusDate { it.plusWeeks(weeks) }
    fun plusDays(days: Long): ZonedDateTime = plusDate { it.plusDays(days) }
    fun minusYears(years: Long): ZonedDateTime =
        if (years == Long.MIN_VALUE) plusYears(Long.MAX_VALUE).plusYears(1) else plusYears(-years)
    fun minusMonths(months: Long): ZonedDateTime =
        if (months == Long.MIN_VALUE) plusMonths(Long.MAX_VALUE).plusMonths(1) else plusMonths(-months)
    fun minusWeeks(weeks: Long): ZonedDateTime =
        if (weeks == Long.MIN_VALUE) plusWeeks(Long.MAX_VALUE).plusWeeks(1) else plusWeeks(-weeks)
    fun minusDays(days: Long): ZonedDateTime =
        if (days == Long.MIN_VALUE) plusDays(Long.MAX_VALUE).plusDays(1) else plusDays(-days)

    // Time-based amounts advance on the instant timeline, including across a gap or overlap.
    fun plusHours(hours: Long): ZonedDateTime = plusElapsed(hours, 3600)
    fun plusMinutes(minutes: Long): ZonedDateTime = plusElapsed(minutes, 60)
    fun plusSeconds(seconds: Long): ZonedDateTime = plusElapsed(seconds, 1)
    fun minusHours(hours: Long): ZonedDateTime =
        if (hours == Long.MIN_VALUE) plusHours(Long.MAX_VALUE).plusHours(1) else plusHours(-hours)
    fun minusMinutes(minutes: Long): ZonedDateTime =
        if (minutes == Long.MIN_VALUE) plusMinutes(Long.MAX_VALUE).plusMinutes(1) else plusMinutes(-minutes)
    fun minusSeconds(seconds: Long): ZonedDateTime =
        if (seconds == Long.MIN_VALUE) plusSeconds(Long.MAX_VALUE).plusSeconds(1) else plusSeconds(-seconds)

    fun isBefore(other: ZonedDateTime): Boolean = instant < other.instant
    fun isAfter(other: ZonedDateTime): Boolean = instant > other.instant
    fun format(formatter: DateTimeFormatter): String = formatter.format(this)
    override fun compareTo(other: ZonedDateTime): Int =
        compareValuesBy(this, other, { it.instant }, { it.toLocalDateTime() }, { it.zone.id })

    override fun toString(): String {
        val local = toOffsetDateTime().toString()
        return if (zone is ZoneOffset) local else "$local[${zone.id}]"
    }

    private inline fun plusDate(adjust: (LocalDate) -> LocalDate): ZonedDateTime = try {
        val local = toLocalDateTime()
        ofLocal(adjust(local.toLocalDate()).atTime(local.toLocalTime()), zone, offset)
    } catch (error: DateTimeArithmeticException) {
        throw DateTimeException(error.message.orEmpty(), error)
    }

    private fun plusElapsed(amount: Long, secondsPerUnit: Int): ZonedDateTime = try {
        // Resolve the new local fields using the original offset, as in OpenJDK's resolveInstant.
        val unitsPerDay = 86_400 / secondsPerUnit
        val local = toLocalDateTime().plusDays(amount / unitsPerDay).plusSeconds(amount % unitsPerDay * secondsPerUnit)
        ofInstant(local.toInstant(offset), zone)
    } catch (error: DateTimeArithmeticException) {
        throw DateTimeException(error.message.orEmpty(), error)
    }

    companion object {
        fun now(): ZonedDateTime = now(Clock.systemDefaultZone())
        fun now(zone: ZoneId): ZonedDateTime = now(Clock.system(zone))
        fun now(clock: Clock): ZonedDateTime = ofInstant(clock.instant(), clock.zone)

        fun of(local: LocalDateTime, zone: ZoneId): ZonedDateTime = ofLocal(local, zone, null)

        fun of(year: Int, month: Int, dayOfMonth: Int, hour: Int, minute: Int, second: Int, nanoOfSecond: Int, zone: ZoneId): ZonedDateTime =
            of(LocalDateTime.of(year, month, dayOfMonth, hour, minute, second, nanoOfSecond), zone)

        fun ofInstant(instant: Instant, zone: ZoneId): ZonedDateTime {
            // Resolve eagerly so out-of-range dates fail at construction.
            instant.atOffset(zone.offsetAt(instant))
            return ZonedDateTime(instant, zone)
        }

        private fun ofLocal(local: LocalDateTime, zone: ZoneId, preferred: ZoneOffset?): ZonedDateTime {
            if (preferred != null) {
                val candidate = local.toInstant(preferred)
                if (zone.offsetAt(candidate) == preferred) return ZonedDateTime(candidate, zone)
            }
            // kotlinx-datetime chooses the earlier offset in an overlap and shifts forward by the gap.
            return ofInstant(Instant(local.value.toInstant(zone.timeZone)), zone)
        }

        fun parse(text: CharSequence, formatter: DateTimeFormatter): ZonedDateTime = formatter.parseZonedDateTime(text)
        fun parse(text: CharSequence?): ZonedDateTime =
            parse(text ?: throw NullPointerException("text"), DateTimeFormatter.ISO_ZONED_DATE_TIME)
    }
}
