package java.util.concurrent

/** Java's integral duration conversions, including saturation when converting to a finer unit. */
enum class TimeUnit(private val nanosPerUnit: Long) {
    NANOSECONDS(1),
    MICROSECONDS(1_000),
    MILLISECONDS(1_000_000),
    SECONDS(1_000_000_000),
    MINUTES(60_000_000_000),
    HOURS(3_600_000_000_000),
    DAYS(86_400_000_000_000);

    fun convert(duration: Long, sourceUnit: TimeUnit): Long {
        if (sourceUnit.nanosPerUnit <= nanosPerUnit) return duration / (nanosPerUnit / sourceUnit.nanosPerUnit)
        val scale = sourceUnit.nanosPerUnit / nanosPerUnit
        return when {
            duration > Long.MAX_VALUE / scale -> Long.MAX_VALUE
            duration < Long.MIN_VALUE / scale -> Long.MIN_VALUE
            else -> duration * scale
        }
    }

    fun toNanos(duration: Long): Long = NANOSECONDS.convert(duration, this)
    fun toMicros(duration: Long): Long = MICROSECONDS.convert(duration, this)
    fun toMillis(duration: Long): Long = MILLISECONDS.convert(duration, this)
    fun toSeconds(duration: Long): Long = SECONDS.convert(duration, this)
    fun toMinutes(duration: Long): Long = MINUTES.convert(duration, this)
    fun toHours(duration: Long): Long = HOURS.convert(duration, this)
    fun toDays(duration: Long): Long = DAYS.convert(duration, this)
}
