package java.time.format

import java.time.DateTimeException
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset

internal data class IsoDateTime(val local: LocalDateTime, val offset: ZoneOffset?, val zone: ZoneId?)

/** The strict ISO local fields and optional zone suffix used by DateTimeFormatter. */
internal class IsoDateTimeParser(private val text: String) {
    private var index = 0

    fun parse(offsetAllowed: Boolean, offsetRequired: Boolean, zoneAllowed: Boolean): IsoDateTime {
        val yearSign = text.firstOrNull()?.takeIf { it in "+-" }
        if (yearSign != null) index++
        val yearDigits = digits(10)
        val validYear = when (yearSign) {
            '+' -> yearDigits.length >= 5
            '-' -> yearDigits.length >= 4 && yearDigits.any { it != '0' }
            else -> yearDigits.length == 4
        }
        if (!validYear) fail(0)
        expect('-')
        val month = twoDigits()
        expect('-')
        val day = twoDigits()
        expect('T')
        val hour = twoDigits()
        expect(':')
        val minute = twoDigits()
        var second = 0
        var nano = 0
        if (peek() == ':' && digitsAt(index + 1) != null) {
            index++
            second = twoDigits()
            if (peek() == '.') {
                index++
                nano = digits(9).padEnd(9, '0').toInt()
            }
        }

        val offsetStart = index
        val offsetSeconds = if (offsetAllowed) parseOffset(lenient = offsetRequired) else null
        if (offsetRequired && offsetSeconds == null) fail(offsetStart)
        val zone = if (zoneAllowed && offsetSeconds != null) parseZone() else null
        if (index != text.length) fail(index, unparsed = true)

        return try {
            val year = ((if (yearSign == '-') "-" else "") + yearDigits).toInt()
            if (year !in -999_999_999..999_999_999) throw DateTimeException("Invalid year: $year")
            val offset = offsetSeconds?.let(ZoneOffset::ofTotalSeconds)
            IsoDateTime(LocalDateTime.of(year, month, day, hour, minute, second, nano), offset, zone)
        } catch (error: IllegalArgumentException) {
            throw resolutionFailure(error)
        } catch (error: DateTimeException) {
            throw resolutionFailure(error)
        }
    }

    private fun parseOffset(lenient: Boolean): Int? {
        if (peek()?.equals('Z', ignoreCase = true) == true) {
            index++
            return 0
        }
        val sign = peek()
        if (sign != '+' && sign != '-') return null
        val hours = digitsAt(index + 1)?.takeIf { it <= 59 } ?: return null
        val minutes = offsetPartAt(index + 3)
        if (!lenient && minutes == null) return null
        index += 3
        if (minutes != null) index += 3
        val seconds = if (minutes != null) offsetPartAt(index) else null
        if (seconds != null) index += 3
        return (if (sign == '-') -1 else 1) * (hours * 3600 + (minutes ?: 0) * 60 + (seconds ?: 0))
    }

    private fun parseZone(): ZoneId? {
        if (peek() != '[') return null
        val end = text.indexOf(']', index + 1)
        if (end < 0) return null
        val zone = try {
            ZoneId.of(text.substring(index + 1, end))
        } catch (_: DateTimeException) {
            return null
        }
        index = end + 1
        return zone
    }

    private fun offsetPartAt(start: Int): Int? =
        if (text.getOrNull(start) == ':') digitsAt(start + 1)?.takeIf { it <= 59 } else null

    private fun peek(): Char? = text.getOrNull(index)

    private fun expect(char: Char) {
        if (peek()?.equals(char, ignoreCase = true) != true) fail(index)
        index++
    }

    private fun digitsAt(start: Int): Int? {
        val first = text.getOrNull(start) ?: return null
        val second = text.getOrNull(start + 1) ?: return null
        if (first !in '0'..'9' || second !in '0'..'9') return null
        return (first - '0') * 10 + (second - '0')
    }

    private fun twoDigits(): Int {
        val number = digitsAt(index) ?: fail(index)
        index += 2
        return number
    }

    private fun digits(maximum: Int): String {
        val start = index
        while (index - start < maximum && index < text.length && text[index] in '0'..'9') index++
        return text.substring(start, index)
    }

    private val abbreviatedText: String
        get() = if (text.length <= 64) text else text.take(64) + "..."

    private fun fail(index: Int, unparsed: Boolean = false): Nothing {
        val detail = if (unparsed) ", unparsed text found at index $index" else " at index $index"
        throw DateTimeParseException("Text '$abbreviatedText' could not be parsed$detail", text, index)
    }

    private fun resolutionFailure(cause: Throwable): DateTimeParseException =
        DateTimeParseException("Text '$abbreviatedText' could not be parsed: ${cause.message}", text, 0, cause)
}
