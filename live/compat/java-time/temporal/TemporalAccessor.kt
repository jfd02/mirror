package java.time.temporal

interface TemporalAccessor {
    operator fun get(field: ChronoField): Int {
        val value = getLong(field)
        if (field == ChronoField.EPOCH_DAY || field == ChronoField.PROLEPTIC_MONTH || value !in Int.MIN_VALUE..Int.MAX_VALUE) {
            throw UnsupportedTemporalTypeException("Invalid field for get(): $field")
        }
        return value.toInt()
    }

    fun getLong(field: ChronoField): Long = throw UnsupportedTemporalTypeException("Unsupported field: $field")
}
