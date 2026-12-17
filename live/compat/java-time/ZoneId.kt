package java.time

import kotlinx.datetime.FixedOffsetTimeZone
import kotlinx.datetime.TimeZone
import kotlinx.datetime.UtcOffset
import kotlinx.datetime.offsetAt

sealed class ZoneId(val id: String, internal val timeZone: TimeZone) {
    internal fun offsetAt(instant: Instant): ZoneOffset = ZoneOffset(timeZone.offsetAt(instant.value))
    override fun toString(): String = id

    private class Region(id: String, timeZone: TimeZone) : ZoneId(id, timeZone) {
        override fun equals(other: Any?): Boolean = other is Region && id == other.id
        override fun hashCode(): Int = id.hashCode()
    }

    companion object {
        fun systemDefault(): ZoneId {
            val current = TimeZone.currentSystemDefault()
            return if (current.id == "SYSTEM") Region(systemZoneName(), current) else fromKotlin(current)
        }

        fun of(zoneId: String): ZoneId {
            if (zoneId.length <= 1 || zoneId.startsWith('+') || zoneId.startsWith('-')) {
                return ZoneOffset.of(zoneId)
            }
            for (prefix in listOf("UTC", "GMT", "UT")) {
                if (zoneId == prefix) return Region(prefix, TimeZone.UTC)
                if (zoneId.startsWith("$prefix+") || zoneId.startsWith("$prefix-")) {
                    val offset = ZoneOffset.of(zoneId.substring(prefix.length))
                    val id = if (offset == ZoneOffset.UTC) prefix else prefix + offset.id
                    return Region(id, offset.timeZone)
                }
            }
            return try {
                Region(zoneId, TimeZone.of(zoneId))
            } catch (error: IllegalArgumentException) {
                throw DateTimeException("Unknown time-zone ID: $zoneId", error)
            }
        }

        internal fun fromKotlin(zone: TimeZone): ZoneId =
            if (zone is FixedOffsetTimeZone && zone.id == zone.offset.toString()) ZoneOffset(zone.offset)
            else Region(zone.id, zone)
    }
}

data class ZoneOffset internal constructor(internal val value: UtcOffset) :
    ZoneId(value.toString(), FixedOffsetTimeZone(value)) {
    val totalSeconds: Int get() = value.totalSeconds
    override fun toString(): String = id

    companion object {
        val UTC = ZoneOffset(UtcOffset.ZERO)

        fun of(offsetId: String): ZoneOffset {
            val text = if (offsetId.length == 2 && offsetId[0] in "+-" && offsetId[1] in '0'..'9') {
                "${offsetId[0]}0${offsetId[1]}"
            } else offsetId
            val format = if (':' in text) UtcOffset.Formats.ISO else UtcOffset.Formats.ISO_BASIC
            return try {
                ZoneOffset(UtcOffset.parse(text, format))
            } catch (error: IllegalArgumentException) {
                throw DateTimeException("Invalid ID for ZoneOffset: $offsetId", error)
            }
        }

        fun ofTotalSeconds(totalSeconds: Int): ZoneOffset {
            if (totalSeconds !in -64_800..64_800) throw DateTimeException("Zone offset not in valid range: -18:00 to +18:00")
            return ZoneOffset(UtcOffset(seconds = totalSeconds))
        }
    }
}

private fun systemZoneName(): String = js("Intl.DateTimeFormat().resolvedOptions().timeZone || 'UTC'")
