package timeprobe

import java.time.Clock
import java.time.DateTimeException
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.Month
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.Locale

private val zone: ZoneId get() = ZoneId.systemDefault()

private fun <T : Comparable<T>> checkNow(start: () -> T, sample: () -> T) {
    val before = start()
    val result = sample()
    val after = start()
    check(result in before..after) { "$result outside $before..$after" }
}

private fun nowProbe() {
    check(zone.id == "America/New_York") { "Unexpected system zone: $zone" }
    check(LocalDate.now(zone) == LocalDate.now())
    checkNow({ LocalDate.now(Clock.system(zone)) }, LocalDate::now)
    checkNow({ LocalDateTime.now(Clock.system(zone)) }) { LocalDateTime.now(zone) }
    checkNow({ LocalDateTime.now(Clock.system(zone)) }, LocalDateTime::now)
    checkNow({ LocalTime.now(Clock.system(zone)) }) { LocalTime.now(zone) }
    checkNow({ LocalTime.now(Clock.system(zone)) }, LocalTime::now)
    checkNow({ ZonedDateTime.now(Clock.system(zone)) }) { ZonedDateTime.now(zone) }
    checkNow({ ZonedDateTime.now(Clock.system(zone)) }, ZonedDateTime::now)
    checkNow({ OffsetDateTime.now(Clock.system(zone)) }) { OffsetDateTime.now(zone) }
    checkNow({ OffsetDateTime.now(Clock.system(zone)) }, OffsetDateTime::now)
    val utc: ZoneId = ZoneOffset.UTC
    check(LocalDate.now(utc) == LocalDate.now(ZoneOffset.UTC))
    checkNow({ LocalDateTime.now(utc) }) { LocalDateTime.now(ZoneOffset.UTC) }
    checkNow({ LocalTime.now(utc) }) { LocalTime.now(ZoneOffset.UTC) }
    checkNow({ OffsetDateTime.now(utc) }) { OffsetDateTime.now(ZoneOffset.UTC) }
    checkNow({ ZonedDateTime.now(utc).minusYears(1) }) { ZonedDateTime.now(ZoneOffset.UTC).minusYears(1) }
    val fixed = Clock.fixed(Instant.parse("2024-03-10T04:30:00Z"), zone)
    println("TIME_PROBE now ${LocalDate.now(fixed)} ${LocalDateTime.now(fixed)} ${LocalTime.now(fixed)} ${ZonedDateTime.now(fixed)} ${OffsetDateTime.now(fixed)}")
}

private fun invalidDate(block: () -> Any): String = try {
    block()
    error("Expected DateTimeException")
} catch (error: DateTimeException) {
    error::class.simpleName.orEmpty()
}

private fun overflow(block: () -> ZonedDateTime): String = try {
    invalidDate(block)
} catch (error: ArithmeticException) {
    error::class.simpleName.orEmpty()
}

private fun parsedDate(text: String): String = try {
    OffsetDateTime.parse(text).atZoneSameInstant(zone).toLocalDate().toString()
} catch (error: DateTimeParseException) {
    check(error.parsedString == text)
    "DateTimeParseException@${error.errorIndex}"
}

fun main() {
    nowProbe()
    val today = LocalDate.of(2024, 3, 10)
    val age = 25
    val birthday = LocalDate.of(today.year - age, Month.JANUARY, 1).toString()
    val sundayBased = (today.dayOfWeek.value % 7).toLong()
    val isoDays = listOf(7, 1, 4, 2, 6, 3, 5, 1)
    val list = isoDays.map { DayOfWeek.of(it) }.toSet()
    val startDay = DayOfWeek.SATURDAY
    val rotated: List<DayOfWeek> = (0L..6L).map { offset -> startDay.plus(offset) }
    println("TIME_PROBE weekday $birthday $sundayBased ${list.sortedBy { it.value }} $rotated ${startDay.plus(Long.MIN_VALUE)} ${startDay.minus(Long.MIN_VALUE)}")
    println("TIME_PROBE invalid ${invalidDate { DayOfWeek.of(0) }} ${invalidDate { DayOfWeek.of(8) }} ${invalidDate { LocalDate.of(2023, Month.FEBRUARY, 29) }}")
    val adjusted = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    println("TIME_PROBE temporal $adjusted ${ChronoUnit.DAYS.between(adjusted, today)} ${ChronoUnit.DAYS.between(LocalDate.MIN, LocalDate.MAX)}")

    val locales = listOf(Locale.ROOT, Locale.US, Locale.UK, Locale.GERMANY, Locale.FRANCE, Locale.JAPAN,
        Locale.forLanguageTag("zh-Hant-HK"), Locale.forLanguageTag("ar-EG"), Locale.forLanguageTag("zz-ZZ"))
    val styles = listOf(TextStyle.SHORT, TextStyle.FULL, TextStyle.NARROW, TextStyle.SHORT_STANDALONE)
    for (locale in locales) for (style in styles) {
        val tag = locale.toLanguageTag().ifEmpty { "und" }
        println("TIME_PROBE names $tag $style ${list.sortedBy { it.value }.map { it.getDisplayName(style, locale) }}")
    }

    val paris = ZoneId.of("Europe/Paris")
    val formatters = listOf(DateTimeFormatter.ISO_OFFSET_DATE_TIME, DateTimeFormatter.ISO_ZONED_DATE_TIME,
        DateTimeFormatter.ISO_LOCAL_DATE, DateTimeFormatter.ISO_LOCAL_DATE_TIME, DateTimeFormatter.ISO_DATE_TIME)
    val times = listOf(today.atStartOfDay(zone), today.atStartOfDay(ZoneOffset.UTC), today.atStartOfDay(paris),
        today.atTime(LocalTime.MAX).atZone(paris), today.atTime(12, 34, 56, 120_000_000).atZone(ZoneOffset.UTC),
        today.atTime(12, 34, 56, 1).atZone(ZoneOffset.of("+00:19:32")), today.atStartOfDay(ZoneId.of("UTC")),
        LocalDate.of(2011, 12, 30).atStartOfDay(ZoneId.of("Pacific/Apia")),
        LocalDate.of(1986, 1, 1).atStartOfDay(ZoneId.of("Asia/Kathmandu")),
        LocalDate.of(10000, Month.JANUARY, 1).atStartOfDay(ZoneOffset.UTC))
    for (time in times) {
        val accessor: java.time.temporal.TemporalAccessor = time
        check(formatters.all { it.format(accessor) == time.format(it) })
        println("TIME_PROBE format ${formatters.map { time.format(it) }}")
    }

    val texts = listOf("2024-03-10T00:30:00Z", "2024-10-27T01:00:00+01:00",
        "2024-03-10t00:30z", "2024-03-10T00:30+01", "2024-03-10T00:30:56.999999999+01:02:03",
        "2024-03-10T00:30:56.Z", "2024-03-10T00:30:56.1234567890Z", "2024-03-10T00:30+0102",
        "2024-03-10T00:30+19:00", "2024-03-10T00:30+01:60", "2024-03-10T00:30Z[UTC]",
        "2024-02-30T12:30:00Z", "2024-03-10T25:30:00Z", "2024-03-10T01:30:60Z", "2024-03-10T00:30", "bad")
    for (text in texts) println("TIME_PROBE parse $text ${parsedDate(text)}")
    println("TIME_PROBE region ${ZonedDateTime.parse("2024-11-03T01:30:00-05:00[America/New_York]").format(DateTimeFormatter.ISO_ZONED_DATE_TIME)}")

    val beforeGap = ZonedDateTime.of(2024, 3, 9, 2, 30, 0, 0, zone)
    val overlap = ZonedDateTime.of(2024, 11, 4, 1, 30, 0, 0, zone).minusDays(1)
    val earlier = ZonedDateTime.of(2024, 11, 3, 1, 30, 0, 0, zone)
    val leapDay = ZonedDateTime.of(2024, 2, 29, 12, 0, 0, 0, zone)
    val monthEnd = ZonedDateTime.of(2024, 1, 31, 12, 0, 0, 0, zone)
    for (time in listOf(beforeGap, overlap, earlier, leapDay, monthEnd)) {
        val changed = listOf(time.plusYears(1), time.minusYears(1), time.plusMonths(1), time.minusMonths(1),
            time.plusWeeks(1), time.minusWeeks(1), time.plusDays(1), time.minusDays(1), time.plusHours(24),
            time.minusHours(1), time.plusMinutes(60), time.minusMinutes(60), time.plusSeconds(3600), time.minusSeconds(3600))
        println("TIME_PROBE arithmetic ${changed.map { it.format(DateTimeFormatter.ISO_ZONED_DATE_TIME) }}")
    }
    val sameInstant = overlap.withZoneSameInstant(ZoneOffset.UTC)
    println("TIME_PROBE compare ${earlier.isBefore(overlap)} ${overlap.isAfter(earlier)} ${overlap.isBefore(sameInstant)} ${sameInstant.isAfter(overlap)}")
    val limits = listOf(overflow { earlier.plusDays(Long.MAX_VALUE) }, overflow { earlier.plusWeeks(Long.MAX_VALUE) },
        overflow { earlier.minusDays(Long.MAX_VALUE) }, overflow { earlier.plusHours(Long.MAX_VALUE) })
    println("TIME_PROBE overflow $limits")
    println("TIME_PROBE done")
}
