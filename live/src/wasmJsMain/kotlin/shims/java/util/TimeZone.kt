package java.util

import java.text.legacyZoneNames
import java.text.legacyNamesFor

class TimeZone private constructor(var id: String, private val region: String?, private val fixedOffset: Int) {
    private var rawOffsetOverride: Int? = null
    var rawOffset: Int
        get() = rawOffsetOverride ?: standardOffset(currentDateMillis())
        set(value) { rawOffsetOverride = value }

    fun getOffset(date: Long): Int {
        val offset = region?.let { zoneOffset(it, date.toDouble()) } ?: fixedOffset
        val override = rawOffsetOverride ?: return offset
        return override + offset - standardOffset(date)
    }

    internal val dstSavings: Int get() {
        val offsets = daylightOffsets(currentDateMillis())
        return offsets.max() - offsets.min()
    }

    fun useDaylightTime(): Boolean = dstSavings != 0

    fun inDaylightTime(date: Date): Boolean = getOffset(date.time) != (rawOffsetOverride ?: standardOffset(date.time))

    fun getDisplayName(): String = getDisplayName(false, LONG, Locale.getDefault(Locale.Category.DISPLAY))
    fun getDisplayName(locale: Locale): String = getDisplayName(false, LONG, locale)
    fun getDisplayName(daylight: Boolean, style: Int): String =
        getDisplayName(daylight, style, Locale.getDefault(Locale.Category.DISPLAY))

    fun getDisplayName(daylight: Boolean, style: Int, locale: Locale): String {
        require(style == SHORT || style == LONG) { "Illegal style: $style" }
        if (locale.language in setOf("en", "fr", "de", "ja")) {
            val names = legacyNamesFor(id, locale)
            if (names != null) return names[(if (daylight) 2 else 0) + (if (style == SHORT) 1 else 0)]
        }
        if (region != null) {
            val year = legacyFields(currentDateMillis(), 0).year
            for (month in listOf(0, 6, 3, 9)) {
                val at = legacyEpochDay(year, month + 1, 1) * MILLIS_PER_DAY
                if (inDaylightTime(Date(at)) == daylight) {
                    return zoneDisplayName(region, at.toDouble(), locale.toLanguageTag().ifEmpty { "en" }, style == LONG)
                }
            }
        }
        return gmtOffset(rawOffset + if (daylight) dstSavings else 0)
    }

    fun clone(): TimeZone = TimeZone(id, region, fixedOffset).also { it.rawOffsetOverride = rawOffsetOverride }
    fun hasSameRules(other: TimeZone): Boolean =
        region == other.region && rawOffset == other.rawOffset

    override fun equals(other: Any?): Boolean = other is TimeZone && id == other.id && hasSameRules(other)
    override fun hashCode(): Int = id.hashCode()

    private fun standardOffset(millis: Long): Int = if (region == null) fixedOffset else daylightOffsets(millis).min()
    private fun daylightOffsets(millis: Long): List<Int> {
        val zone = region ?: return listOf(fixedOffset)
        val year = legacyFields(millis, 0).year
        return listOf(1, 4, 7, 10).map { month ->
            zoneOffset(zone, (legacyEpochDay(year, month, 15).toDouble() * MILLIS_PER_DAY))
        }
    }

    companion object {
        const val SHORT = 0
        const val LONG = 1
        private var default: TimeZone? = null
        private val shortRegions = mapOf(
            "ACT" to "Australia/Darwin", "AET" to "Australia/Sydney", "AGT" to "America/Argentina/Buenos_Aires",
            "ART" to "Africa/Cairo", "AST" to "America/Anchorage", "BET" to "America/Sao_Paulo",
            "BST" to "Asia/Dhaka", "CAT" to "Africa/Harare", "CNT" to "America/St_Johns",
            "CST" to "America/Chicago", "CTT" to "Asia/Shanghai", "EAT" to "Africa/Addis_Ababa",
            "ECT" to "Europe/Paris", "IET" to "America/Indiana/Indianapolis", "IST" to "Asia/Kolkata",
            "JST" to "Asia/Tokyo", "MIT" to "Pacific/Apia", "NET" to "Asia/Yerevan", "NST" to "Pacific/Auckland",
            "PLT" to "Asia/Karachi", "PNT" to "America/Phoenix", "PRT" to "America/Puerto_Rico",
            "PST" to "America/Los_Angeles", "SST" to "Pacific/Guadalcanal", "VST" to "Asia/Ho_Chi_Minh",
        )
        private val customOffset = Regex("""GMT([+-])([0-9]{1,2})(?::?([0-9]{2}))?""")

        fun getDefault(): TimeZone = (default ?: getTimeZone(browserZone())).clone()
        fun setDefault(zone: TimeZone?) { default = zone?.clone() }
        fun getAvailableIDs(): Array<String> = legacyZoneNames.keys.sorted().toTypedArray()

        fun getTimeZone(id: String): TimeZone {
            when (id) {
                "GMT", "UTC", "UT" -> return TimeZone(if (id == "UT") "GMT" else id, null, 0)
                "EST" -> return TimeZone(id, null, -18_000_000)
                "MST" -> return TimeZone(id, null, -25_200_000)
                "HST" -> return TimeZone(id, null, -36_000_000)
            }
            val custom = customOffset.matchEntire(id)
            if (custom != null) {
                val (sign, hours, minutes) = custom.destructured
                val hour = hours.toInt()
                val minute = minutes.toIntOrNull() ?: 0
                if (hour <= 23 && minute <= 59) {
                    val offset = (hour * 60 + minute) * 60_000 * (if (sign == "-") -1 else 1)
                    return TimeZone(if (offset == 0 && sign == "-") "GMT-00:00" else gmtOffset(offset), null, offset)
                }
            }
            val region = shortRegions[id] ?: id
            if (id in legacyZoneNames && validRegion(region)) return TimeZone(id, region, 0)
            return TimeZone("GMT", null, 0)
        }
    }
}

private fun browserZone(): String = js("Intl.DateTimeFormat().resolvedOptions().timeZone || 'UTC'")
private fun validRegion(zone: String): Boolean = js("""(() => {
    try { new Intl.DateTimeFormat('en', {timeZone: zone}); return true; } catch (_) { return false; }
})()""")

private fun zoneOffset(zone: String, millis: Double): Int = js("""(() => {
    if (Math.abs(millis) > 8640000000000000) return 0;
    const formatters = globalThis.__javaZoneOffsetFormatters ??= new Map();
    if (!formatters.has(zone)) formatters.set(zone, new Intl.DateTimeFormat('en', {timeZone: zone, timeZoneName: 'longOffset'}));
    const name = formatters.get(zone).formatToParts(millis).find(part => part.type === 'timeZoneName').value;
    const parts = /^GMT([+-])(\d\d):(\d\d)(?::(\d\d))?$/.exec(name);
    if (!parts) return 0;
    return (parts[1] === '-' ? -1 : 1) * (Number(parts[2]) * 3600 + Number(parts[3]) * 60 + Number(parts[4] || 0)) * 1000;
})()""")

private fun zoneDisplayName(zone: String, millis: Double, locale: String, long: Boolean): String =
    js("""new Intl.DateTimeFormat(locale, {timeZone: zone, timeZoneName: long ? 'long' : 'short'})
        .formatToParts(millis).find(part => part.type === 'timeZoneName').value""")

internal fun gmtOffset(millis: Int): String {
    val minutes = kotlin.math.abs(millis.toLong()) / 60_000
    val sign = if (millis < 0) '-' else '+'
    return "GMT$sign${(minutes / 60).toString().padStart(2, '0')}:${(minutes % 60).toString().padStart(2, '0')}"
}
