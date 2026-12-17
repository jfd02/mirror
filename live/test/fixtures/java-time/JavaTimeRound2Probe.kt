package timeprobe

import java.text.DateFormat
import java.text.ParseException
import java.text.ParsePosition
import java.text.SimpleDateFormat
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.Month
import java.time.OffsetDateTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoField
import java.time.temporal.ChronoUnit
import java.time.temporal.Temporal
import java.time.temporal.TemporalAdjusters
import java.util.Date
import java.util.Locale
import java.util.TimeZone

private fun result(block: () -> Any?): String = try {
    block().toString()
} catch (error: Exception) {
    error::class.simpleName.orEmpty()
}

private fun units() {
    val start = LocalDate.of(2024, 1, 31)
    val today = LocalDate.of(2024, 3, 11)
    val toWeekStart = TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)
    println("TIME_PROBE weeks ${ChronoUnit.WEEKS.between(start.with(toWeekStart), today.with(toWeekStart))}")
    val newYork = ZoneId.of("America/New_York")
    val pairs = listOf(
        start to today,
        LocalTime.of(12, 30, 50, 300_000_001) to LocalTime.of(10, 3, 40, 300_000_000),
        start.atTime(13, 15, 30, 500_000_000) to today.atTime(11, 10, 15, 4),
        Instant.parse("2024-03-09T14:30:00.900000500Z") to Instant.parse("2024-03-11T14:30:01.000000001Z"),
        start.atTime(14, 30).atZone(newYork) to today.atTime(14, 30).atZone(newYork),
        OffsetDateTime.parse("2024-03-09T09:30:00-05:00") to OffsetDateTime.parse("2024-03-11T09:30:00-04:00"),
        YearMonth.of(2024, 1) to YearMonth.of(2045, 3),
    )
    for (unit in ChronoUnit.values()) {
        val duration = unit.duration
        println("TIME_PROBE unit $unit ${duration.seconds} ${duration.nano} $duration ${unit.isDateBased} ${unit.isTimeBased} ${unit.isDurationEstimated}")
        for ((from, to) in pairs) {
            println("TIME_PROBE arithmetic $unit ${from::class.simpleName} ${unit.isSupportedBy(from)} ${result { unit.addTo(from, 1) }} ${result { unit.between(from, to) }} ${result { unit.between(to, from) }}")
        }
    }
    val local = start.atTime(10, 0)
    println("TIME_PROBE half days ${ChronoUnit.HALF_DAYS.addTo(local, 513)} ${ChronoUnit.HALF_DAYS.addTo(local, -513)}")
    val firstEra = LocalDate.of(0, 2, 29)
    println("TIME_PROBE era ${ChronoUnit.ERAS.addTo(firstEra, 1)} ${ChronoUnit.ERAS.between(firstEra, today)}")
    println("TIME_PROBE overflow ${result { ChronoUnit.NANOS.between(LocalDateTime.of(-500, 1, 1, 0, 0), local) }} ${result { ChronoUnit.CENTURIES.addTo(start, Long.MAX_VALUE) }} ${result { ChronoUnit.FOREVER.duration.toMillis() }}")
    println("TIME_PROBE duration ${Duration.ofNanos(-1)} ${Duration.ofSeconds(-3_600, 1)} ${Duration.ofDays(1)}")
    fun <T : Temporal> addWeek(value: T): T = ChronoUnit.WEEKS.addTo(value, 1)
    val typed: LocalDate = addWeek(start)
    println("TIME_PROBE typed $typed")
}

private fun adjusters() {
    val date = LocalDate.of(2024, 2, 29)
    val adjusters = listOf(
        TemporalAdjusters.firstDayOfMonth(), TemporalAdjusters.lastDayOfMonth(),
        TemporalAdjusters.firstDayOfNextMonth(), TemporalAdjusters.firstDayOfYear(),
        TemporalAdjusters.lastDayOfYear(), TemporalAdjusters.firstDayOfNextYear(),
        TemporalAdjusters.firstInMonth(DayOfWeek.THURSDAY), TemporalAdjusters.lastInMonth(DayOfWeek.MONDAY),
        TemporalAdjusters.dayOfWeekInMonth(0, DayOfWeek.MONDAY), TemporalAdjusters.dayOfWeekInMonth(5, DayOfWeek.MONDAY),
        TemporalAdjusters.dayOfWeekInMonth(-2, DayOfWeek.TUESDAY), TemporalAdjusters.next(DayOfWeek.THURSDAY),
        TemporalAdjusters.nextOrSame(DayOfWeek.THURSDAY), TemporalAdjusters.previous(DayOfWeek.THURSDAY),
        TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY), TemporalAdjusters.ofDateAdjuster { it.plusDays(2) },
    )
    val time = date.atTime(1, 30).atZone(ZoneId.of("America/New_York"))
    println("TIME_PROBE adjusters ${adjusters.map(date::with)}")
    println("TIME_PROBE zoned adjusters ${adjusters.map(time::with)}")
}

private fun yearMonth() {
    val month = YearMonth.of(2024, Month.FEBRUARY)
    val first = month.atDay(1)
    val firstDayOfWeek: DayOfWeek = first.dayOfWeek
    println("TIME_PROBE year month $month $firstDayOfWeek ${month.atEndOfMonth()} ${month.lengthOfMonth()} ${month.lengthOfYear()} ${month.isLeapYear()} ${month.isValidDay(30)}")
    println("TIME_PROBE year month math ${month.plusMonths(-14)} ${month.minusMonths(14)} ${month.plusYears(1)} ${month.minusYears(2000)} ${month.withYear(2000).withMonth(12)}")
    println("TIME_PROBE year month fields ${month.getLong(ChronoField.PROLEPTIC_MONTH)} ${month.with(ChronoField.ERA, 0)} ${LocalDate.of(2024, 1, 31).with(month)}")
    val parsed = YearMonth.parse("02/2024", DateTimeFormatter.ofPattern("MM/uuuu", Locale.ENGLISH))
    println("TIME_PROBE year month parse ${YearMonth.parse("2024-02")} ${YearMonth.parse("+10000-02")} $parsed ${YearMonth.from(first)} ${result { YearMonth.parse("2024-13") }} ${result { month.atDay(30) }}")
    println("TIME_PROBE year month order ${parsed.isAfter(month.minusMonths(1))} ${parsed.isBefore(month.plusMonths(1))} ${month.format(DateTimeFormatter.ofPattern("MMM uuuu", Locale.ENGLISH))}")
}

private fun dateFormats() {
    val millis = 1_710_049_800_123L
    val date = Date(millis)
    val english = SimpleDateFormat("MMM d", Locale.ENGLISH)
    println("TIME_PROBE english ${english.format(Date(millis))} ${english.parse("Mar 10").time}")
    for (id in listOf("GMT", "UTC", "America/New_York", "Europe/Paris", "Asia/Kolkata", "GMT+5:30", "GMT-0700", "missing")) {
        val zone = TimeZone.getTimeZone(id)
        val formatter = SimpleDateFormat("EEE, MMM d yyyy 'at' h:mm:ss.SSS a z Z XXX", Locale.ENGLISH)
        formatter.timeZone = zone
        val encoded = formatter.format(date)
        println("TIME_PROBE zone ${zone.id} ${zone.getOffset(millis)} $encoded ${formatter.parse(encoded).time}")
    }
    val defaultZone = TimeZone.getDefault()
    Locale.setDefault(Locale.US)
    TimeZone.setDefault(TimeZone.getTimeZone("America/New_York"))
    println("TIME_PROBE default ${TimeZone.getDefault().id} ${SimpleDateFormat("MMM d").format(date)} ${date}")
    for (locale in listOf(Locale.ENGLISH, Locale.getDefault(), Locale.UK, Locale.FRANCE, Locale.GERMANY, Locale.JAPAN)) {
        for (style in DateFormat.FULL..DateFormat.SHORT) {
            val dateInstance = DateFormat.getDateInstance(style, locale)
            val timeInstance = DateFormat.getTimeInstance(style, locale)
            val both = DateFormat.getDateTimeInstance(style, style, locale)
            val encoded = both.format(date)
            println("TIME_PROBE style ${locale.toLanguageTag()} $style ${dateInstance.format(date)} | ${timeInstance.format(date)} | $encoded | ${both.parse(encoded).time}")
        }
    }
    TimeZone.setDefault(defaultZone)

    val utc = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSSXXX", Locale.ENGLISH)
    utc.timeZone = TimeZone.getTimeZone("UTC")
    utc.isLenient = false
    for (input in listOf("2024-02-29T12:30:00.123Z", "2024-02-29T12:30:00.123+05:30", "2024-02-30T12:30:00.123Z", "bad")) {
        val pos = ParsePosition(0)
        val value = utc.parse(input, pos)
        val checked = try { utc.parse(input).time.toString() } catch (e: ParseException) { "ParseException@${e.errorOffset}" }
        println("TIME_PROBE parse $input ${value?.time} ${pos.index} ${pos.errorIndex} $checked")
    }
    utc.isLenient = true
    println("TIME_PROBE lenient ${utc.parse("2024-02-30T12:30:00.123Z").time}")
    val twoDigit = SimpleDateFormat("MM/dd/yy", Locale.ENGLISH)
    twoDigit.timeZone = TimeZone.getTimeZone("UTC")
    twoDigit.set2DigitYearStart(Date(-631_152_000_000L))
    val pos = ParsePosition(2)
    println("TIME_PROBE partial ${twoDigit.parse("--01/01/49tail", pos)?.time} ${pos.index} ${pos.errorIndex}")
    val oldDate = SimpleDateFormat("yyyy-MM-dd E D", Locale.ENGLISH)
    oldDate.timeZone = TimeZone.getTimeZone("UTC")
    println("TIME_PROBE cutover ${oldDate.format(Date(-12_219_292_800_000L))} ${oldDate.format(Date(-12_219_379_200_000L))}")
}

fun round2Main() {
    units()
    adjusters()
    yearMonth()
    dateFormats()
    println("TIME_PROBE done")
}
