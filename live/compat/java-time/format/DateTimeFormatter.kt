package java.time.format

import java.time.DateTimeException
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.Instant
import java.time.LocalTime
import java.time.OffsetDateTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.chrono.IsoChronology
import java.time.temporal.TemporalAccessor
import java.util.Locale

enum class FormatStyle { FULL, LONG, MEDIUM, SHORT }
enum class TextStyle { FULL, FULL_STANDALONE, SHORT, SHORT_STANDALONE, NARROW, NARROW_STANDALONE }

private enum class IsoFormat { DATE, LOCAL_DATE_TIME, OFFSET_DATE_TIME, ZONED_DATE_TIME, DATE_TIME }

class DateTimeFormatter private constructor(
    private val locale: Locale,
    private val style: FormatStyle? = null,
    private val pattern: String? = null,
    private val zone: ZoneId? = null,
    private val includeTime: Boolean = false,
    private val iso: IsoFormat? = null,
) {
    fun withLocale(locale: Locale): DateTimeFormatter = DateTimeFormatter(locale, style, pattern, zone, includeTime, iso)
    fun withZone(zone: ZoneId?): DateTimeFormatter = DateTimeFormatter(locale, style, pattern, zone, includeTime, iso)

    internal fun parseLocalDate(value: CharSequence): LocalDate {
        require(iso == IsoFormat.DATE) { "Date parsing requires an ISO local date formatter" }
        return LocalDate.parse(value.toString())
    }

    fun format(date: LocalDate): String = when (iso) {
        IsoFormat.DATE -> date.toString()
        null -> formatMillis(date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
        else -> throw DateTimeException("Unable to obtain local time from $date")
    }

    fun format(time: LocalTime): String = formatMillis(time.toSecondOfDay() * 1000L)
    fun format(date: YearMonth): String = format(date.atDay(1))
    internal fun parseYearMonth(value: CharSequence): YearMonth {
        val pattern = pattern ?: throw DateTimeParseException("Unable to obtain YearMonth: $value", value, 0)
        val fields = Regex("[uy]+|M+|L+|'(?:[^']|'')*'|[^a-zA-Z']+")
        val tokens = fields.findAll(pattern).map { it.value }.toList()
        val regex = tokens.joinToString("") { token ->
            when (token[0]) {
                'u', 'y' -> "(?<year>[+-]?[0-9]{${token.length},10})"
                'M', 'L' -> "(?<month>[0-9]{${token.length},2})"
                else -> Regex.escape(token.removeSurrounding("'").replace("''", "'"))
            }
        }
        val match = if (tokens.joinToString("") == pattern && tokens.count { it[0] in "uy" } == 1 &&
            tokens.count { it[0] in "ML" && it.length <= 2 } == 1
        ) Regex(regex).matchEntire(value) else null
        val year = match?.groups?.get("year")?.value?.toIntOrNull()
        val month = match?.groups?.get("month")?.value?.toIntOrNull()
        if (year == null || month == null || year !in -999_999_999..999_999_999 || month !in 1..12) {
            throw DateTimeParseException("Unable to obtain YearMonth: $value", value, 0)
        }
        return YearMonth.of(year, month)
    }
    fun format(date: LocalDateTime): String = formatDateTime(date, null, null)

    fun format(date: OffsetDateTime): String =
        if (zone == null) formatDateTime(date.toLocalDateTime(), date.offset, null)
        else formatZoned(date.atZoneSameInstant(zone))

    fun format(date: ZonedDateTime): String = formatZoned(zone?.let(date::withZoneSameInstant) ?: date)

    private fun formatZoned(date: ZonedDateTime): String =
        formatDateTime(date.toLocalDateTime(), date.offset, date.zone)

    private fun formatDateTime(date: LocalDateTime, offset: ZoneOffset?, zone: ZoneId?): String = when (iso) {
        IsoFormat.DATE -> date.toLocalDate().toString()
        null -> formatMillis(date.toInstant(ZoneOffset.UTC).toEpochMilli())
        else -> buildString {
            append(date.toLocalDate()).append('T')
            append(date.hour.toString().padStart(2, '0')).append(':')
            append(date.minute.toString().padStart(2, '0')).append(':')
            append(date.second.toString().padStart(2, '0'))
            if (date.nano != 0) append('.').append(date.nano.toString().padStart(9, '0').trimEnd('0'))
            when (iso) {
                IsoFormat.OFFSET_DATE_TIME, IsoFormat.ZONED_DATE_TIME ->
                    append(offset ?: throw DateTimeException("Unable to obtain offset from $date"))
                IsoFormat.DATE_TIME -> if (offset != null) append(offset)
                else -> Unit
            }
            if ((iso == IsoFormat.ZONED_DATE_TIME || iso == IsoFormat.DATE_TIME) && zone != null && zone !is ZoneOffset) {
                append('[').append(zone.id).append(']')
            }
        }
    }

    fun format(instant: Instant): String = formatZoned(instant.atZone(checkNotNull(zone)))

    fun format(value: TemporalAccessor): String = when (value) {
        is LocalDate -> format(value)
        is LocalTime -> format(value)
        is LocalDateTime -> format(value)
        is OffsetDateTime -> format(value)
        is ZonedDateTime -> format(value)
        is Instant -> format(value)
        is YearMonth -> format(value)
        else -> error("Unsupported date and time type: ${value::class}")
    }

    private fun formatMillis(millis: Long): String {
        val tag = locale.toLanguageTag().ifEmpty { "en-US" }
        return if (pattern != null) formattedPattern(tag, pattern, millis.toDouble())
        else localizedDate(tag, checkNotNull(style).name.lowercase(), millis.toDouble(), includeTime)
    }

    internal fun parseLocalDateTime(text: CharSequence): LocalDateTime = parseIso(text).local

    internal fun parseOffsetDateTime(text: CharSequence): OffsetDateTime {
        val parsed = parseIso(text)
        val offset = parsed.offset ?: throw DateTimeParseException("Unable to obtain offset: $text", text, 0)
        return OffsetDateTime(parsed.local, offset)
    }

    internal fun parseZonedDateTime(text: CharSequence): ZonedDateTime {
        val parsed = parseIso(text)
        val zone = parsed.zone ?: zone ?: parsed.offset
            ?: throw DateTimeParseException("Unable to obtain zone: $text", text, 0)
        return parsed.offset?.let { OffsetDateTime(parsed.local, it).atZoneSameInstant(zone) }
            ?: parsed.local.atZone(zone)
    }

    private fun parseIso(text: CharSequence): IsoDateTime {
        require(iso != null && iso != IsoFormat.DATE) { "Date-time parsing requires an ISO date-time formatter" }
        return IsoDateTimeParser(text.toString()).parse(
            offsetAllowed = iso != IsoFormat.LOCAL_DATE_TIME,
            offsetRequired = iso == IsoFormat.OFFSET_DATE_TIME || iso == IsoFormat.ZONED_DATE_TIME,
            zoneAllowed = iso == IsoFormat.DATE_TIME || iso == IsoFormat.ZONED_DATE_TIME,
        )
    }

    companion object {
        val ISO_LOCAL_DATE = DateTimeFormatter(Locale.ROOT, iso = IsoFormat.DATE)
        val ISO_LOCAL_DATE_TIME = DateTimeFormatter(Locale.ROOT, iso = IsoFormat.LOCAL_DATE_TIME)
        val ISO_OFFSET_DATE_TIME = DateTimeFormatter(Locale.ROOT, iso = IsoFormat.OFFSET_DATE_TIME)
        val ISO_ZONED_DATE_TIME = DateTimeFormatter(Locale.ROOT, iso = IsoFormat.ZONED_DATE_TIME)
        val ISO_DATE_TIME = DateTimeFormatter(Locale.ROOT, iso = IsoFormat.DATE_TIME)

        fun ofLocalizedDate(style: FormatStyle): DateTimeFormatter = DateTimeFormatter(Locale.getDefault(), style)
        fun ofLocalizedDateTime(style: FormatStyle): DateTimeFormatter =
            DateTimeFormatter(Locale.getDefault(), style, includeTime = true)
        fun ofLocalizedDateTime(dateStyle: FormatStyle, timeStyle: FormatStyle): DateTimeFormatter {
            val locale = Locale.getDefault()
            return ofPattern(DateTimeFormatterBuilder.getLocalizedDateTimePattern(dateStyle, timeStyle, IsoChronology.INSTANCE, locale), locale)
        }
        fun ofLocalizedTime(style: FormatStyle): DateTimeFormatter {
            val locale = Locale.getDefault()
            return ofPattern(DateTimeFormatterBuilder.getLocalizedDateTimePattern(null, style, IsoChronology.INSTANCE, locale), locale)
        }
        fun ofPattern(pattern: String, locale: Locale? = null): DateTimeFormatter =
            DateTimeFormatter(locale ?: Locale.getDefault(), pattern = pattern)
    }
}

private fun localizedDate(locale: String, style: String, millis: Double, includeTime: Boolean): String =
    js("new Intl.DateTimeFormat(locale, { dateStyle: style, timeStyle: includeTime ? style : undefined, timeZone: 'UTC' }).format(millis)")

private fun formattedPattern(locale: String, pattern: String, millis: Double): String = js(
    """(() => {
        const tokens = pattern.match(/'(?:[^']|'')*'|([a-zA-Z])\1*|[^a-zA-Z']/g) || [];
        const options = { calendar: 'gregory', timeZone: 'UTC' };
        const fields = { y: 'year', u: 'year', M: 'month', L: 'month', d: 'day', E: 'weekday',
                         h: 'hour', H: 'hour', m: 'minute', s: 'second', a: 'dayPeriod' };
        const width = (first, size) => {
            if (first === 'M' || first === 'L') return ['numeric', '2-digit', 'short', 'long', 'narrow'][size - 1];
            if (first === 'E') return size < 4 ? 'short' : size === 4 ? 'long' : 'narrow';
            return size === 2 ? '2-digit' : 'numeric';
        };
        for (const token of tokens) {
            const first = token[0];
            if (!fields[first]) {
                if (/^[a-zA-Z]/.test(token)) throw new Error('Unsupported date pattern: ' + token);
                continue;
            }
            if (first === 'h' || first === 'a') options.hourCycle = 'h12';
            if (first === 'H') options.hourCycle = 'h23';
            if (first === 'a' && !options.hour) options.hour = 'numeric';
            if (first !== 'a') options[fields[first]] = width(first, token.length);
        }
        const parts = Object.fromEntries(new Intl.DateTimeFormat(locale, options).formatToParts(millis)
            .map(part => [part.type, part.value]));
        const zero = new Intl.NumberFormat(locale, { useGrouping: false }).format(0);
        return tokens.map(token => {
            if (token === "''") return "'";
            if (token.startsWith("'")) return token.slice(1, -1).replace(/''/g, "'");
            const field = fields[token[0]];
            if (!field) return token;
            const value = parts[field] || '';
            const numeric = ['year', 'day', 'hour', 'minute', 'second'].includes(field);
            return numeric ? value.padStart(token.length, zero) : value;
        }).join('');
    })()""",
)
