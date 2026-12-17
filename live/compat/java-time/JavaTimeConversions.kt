package mirror.compat

import java.time.Duration
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import kotlinx.datetime.TimeZone
import kotlinx.datetime.YearMonth as KYearMonth
import kotlin.time.Duration as KDuration
import kotlin.time.Instant as KInstant

fun KInstant.toJavaInstant(): Instant = Instant(this)
fun kotlinx.datetime.LocalDate.toJavaLocalDate(): java.time.LocalDate = java.time.LocalDate(this)
fun kotlinx.datetime.LocalDateTime.toJavaLocalDateTime(): java.time.LocalDateTime = java.time.LocalDateTime(this)
fun kotlinx.datetime.LocalTime.toJavaLocalTime(): java.time.LocalTime = java.time.LocalTime(this)
fun TimeZone.toJavaZoneId(): ZoneId = ZoneId.fromKotlin(this)
fun KYearMonth.toJavaYearMonth(): YearMonth = YearMonth.of(year, month.ordinal + 1)
fun Duration.toKotlinDuration(): KDuration = value
fun TimeZone.Companion.systemDefault(): TimeZone = currentSystemDefault()
