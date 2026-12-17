package java.time.temporal

import java.time.DateTimeException

interface Temporal : TemporalAccessor {
    fun isSupported(unit: TemporalUnit): Boolean =
        if (unit is ChronoUnit) unit.supports(this) else unit.isSupportedBy(this)

    fun plus(amountToAdd: Long, unit: TemporalUnit): Temporal =
        if (unit is ChronoUnit) unit.add(this, amountToAdd) else unit.addTo(this, amountToAdd)

    fun minus(amountToSubtract: Long, unit: TemporalUnit): Temporal =
        if (amountToSubtract == Long.MIN_VALUE) plus(Long.MAX_VALUE, unit).plus(1, unit)
        else plus(-amountToSubtract, unit)

    fun until(endExclusive: Temporal, unit: TemporalUnit): Long =
        if (unit is ChronoUnit) unit.elapsed(this, endExclusive) else unit.between(this, endExclusive)

    fun with(adjuster: TemporalAdjuster): Temporal = adjuster.adjustInto(this)

    fun with(field: ChronoField, newValue: Long): Temporal =
        throw UnsupportedTemporalTypeException("Unsupported field: $field")
}

interface TemporalUnit {
    val duration: java.time.Duration
    val isDurationEstimated: Boolean
    val isDateBased: Boolean
    val isTimeBased: Boolean
    fun isSupportedBy(temporal: Temporal): Boolean
    fun <R : Temporal> addTo(temporal: R, amount: Long): R
    fun between(temporal1Inclusive: Temporal, temporal2Exclusive: Temporal): Long
}

class UnsupportedTemporalTypeException(message: String) : DateTimeException(message)

internal fun addExact(left: Long, right: Long): Long {
    val result = left + right
    if ((right > 0 && result < left) || (right < 0 && result > left)) throw ArithmeticException("long overflow")
    return result
}

internal fun multiplyExact(left: Long, right: Long): Long {
    val result = left * right
    if (right != 0L && (result / right != left || left == Long.MIN_VALUE && right == -1L)) {
        throw ArithmeticException("long overflow")
    }
    return result
}
