package java.math

import kotlin.js.JsAny

enum class RoundingMode { UP, DOWN, CEILING, FLOOR, HALF_UP, HALF_DOWN, HALF_EVEN, UNNECESSARY }

/** OpenJDK's signed unscaled integer and decimal scale, with JS BigInt for integer arithmetic. */
class BigDecimal private constructor(private val coefficient: Integer, private val scale: Int) : Number(), Comparable<BigDecimal> {
    private constructor(parts: Pair<Integer, Int>) : this(parts.first, parts.second)
    constructor(value: Double) : this(exactDouble(value))
    constructor(value: Long) : this(integer(value.toString()), 0)
    constructor(value: Int) : this(value.toLong())
    constructor(value: String) : this(parseDecimal(value))

    fun scale(): Int = scale
    fun precision(): Int = magnitude().length
    fun signum(): Int = sign(coefficient)

    fun setScale(newScale: Int): BigDecimal = setScale(newScale, RoundingMode.UNNECESSARY)

    fun setScale(newScale: Int, roundingMode: RoundingMode): BigDecimal {
        if (newScale == scale) return this
        val sign = signum()
        if (sign == 0) return BigDecimal(coefficient, newScale)
        val change = newScale.toLong() - scale
        if (change > 0) return BigDecimal(shift(coefficient, checkedScale(change)), newScale)

        // When the divisor has more digits than the coefficient, the quotient is zero
        // and the remainder is strictly below half the divisor.
        val drop = -change
        val divisor = if (drop > precision()) null else power(10, drop.toInt())
        val quotient = divisor?.let { divide(coefficient, it) } ?: integer("0")
        val remainder = divisor?.let { remainder(coefficient, it) } ?: coefficient
        if (sign(remainder) == 0) return BigDecimal(quotient, newScale)

        val increment = when (roundingMode) {
            RoundingMode.UP -> true
            RoundingMode.DOWN -> false
            RoundingMode.CEILING -> sign > 0
            RoundingMode.FLOOR -> sign < 0
            RoundingMode.UNNECESSARY -> throw ArithmeticException("Rounding necessary")
            else -> {
                val half = divisor?.let { compare(multiply(abs(remainder), integer("2")), it) } ?: -1
                half > 0 || (half == 0 && when (roundingMode) {
                    RoundingMode.HALF_UP -> true
                    RoundingMode.HALF_EVEN -> sign(remainder(quotient, integer("2"))) != 0
                    else -> false
                })
            }
        }
        return BigDecimal(if (increment) add(quotient, integer(sign.toString())) else quotient, newScale)
    }

    fun stripTrailingZeros(): BigDecimal {
        if (signum() == 0) return ZERO
        val digits = decimalString(coefficient)
        val stripped = digits.trimEnd('0')
        return if (stripped.length == digits.length) this else
            BigDecimal(integer(stripped), checkedScale(scale.toLong() - (digits.length - stripped.length)))
    }

    fun movePointLeft(n: Int): BigDecimal = movePoint(scale.toLong() + n)
    fun movePointRight(n: Int): BigDecimal = movePoint(scale.toLong() - n)

    private fun movePoint(newScale: Long): BigDecimal {
        if (newScale == scale.toLong()) return this
        val moved = BigDecimal(coefficient, if (signum() == 0) saturatedScale(newScale) else checkedScale(newScale))
        return if (moved.scale < 0) moved.setScale(0) else moved
    }

    fun add(other: BigDecimal): BigDecimal {
        val scale = maxOf(scale, other.scale)
        return BigDecimal(add(setScale(scale).coefficient, other.setScale(scale).coefficient), scale)
    }

    fun subtract(other: BigDecimal): BigDecimal = add(BigDecimal(negate(other.coefficient), other.scale))

    fun multiply(other: BigDecimal): BigDecimal {
        val product = multiply(coefficient, other.coefficient)
        val scale = scale.toLong() + other.scale
        return BigDecimal(product, if (sign(product) == 0) saturatedScale(scale) else checkedScale(scale))
    }

    fun divide(other: BigDecimal): BigDecimal {
        if (other.signum() == 0) throw ArithmeticException(if (signum() == 0) "Division undefined" else "Division by zero")
        val preferredScale = scale.toLong() - other.scale
        if (signum() == 0) return BigDecimal(coefficient, saturatedScale(preferredScale))
        val gcd = gcd(abs(coefficient), abs(other.coefficient))
        var numerator = divide(coefficient, gcd)
        var denominator = divide(other.coefficient, gcd)
        if (sign(denominator) < 0) {
            numerator = negate(numerator)
            denominator = negate(denominator)
        }
        val two = integer("2")
        val five = integer("5")
        var twos = 0
        var fives = 0
        while (sign(remainder(denominator, two)) == 0) {
            denominator = divide(denominator, two)
            twos++
        }
        while (sign(remainder(denominator, five)) == 0) {
            denominator = divide(denominator, five)
            fives++
        }
        if (compare(denominator, integer("1")) != 0) {
            throw ArithmeticException("Non-terminating decimal expansion; no exact representable decimal result.")
        }
        val extraScale = maxOf(twos, fives)
        numerator = multiply(numerator, power(2, extraScale - twos))
        numerator = multiply(numerator, power(5, extraScale - fives))
        return BigDecimal(numerator, checkedScale(preferredScale + extraScale))
    }

    operator fun plus(other: BigDecimal) = add(other)
    operator fun minus(other: BigDecimal) = subtract(other)
    operator fun times(other: BigDecimal) = multiply(other)
    operator fun div(other: BigDecimal) = divide(other)

    fun toPlainString(): String {
        val digits = magnitude()
        val prefix = if (signum() < 0) "-" else ""
        if (scale <= 0) return if (signum() == 0) "0" else prefix + digits + zeroes(-scale.toLong())
        val point = digits.length - scale
        return if (point > 0) prefix + digits.substring(0, point) + "." + digits.substring(point)
            else prefix + "0." + zeroes(-point.toLong()) + digits
    }

    override fun toString(): String {
        val digits = magnitude()
        val exponent = digits.length.toLong() - 1 - scale
        if (scale >= 0 && exponent >= -6) return toPlainString()
        return buildString {
            if (signum() < 0) append('-')
            append(digits[0])
            if (digits.length > 1) append('.').append(digits.substring(1))
            append('E')
            if (exponent >= 0) append('+')
            append(exponent)
        }
    }

    private fun magnitude(): String = decimalString(coefficient).removePrefix("-")

    override fun toDouble(): Double = toString().toDouble()
    override fun toFloat(): Float = toString().toFloat()
    override fun toLong(): Long {
        if (scale <= -64) return 0L
        return narrowToLong(setScale(0, RoundingMode.DOWN).coefficient).toLong()
    }
    override fun toInt() = toLong().toInt()
    override fun toShort() = toLong().toShort()
    override fun toByte() = toLong().toByte()

    override fun compareTo(other: BigDecimal): Int {
        val sign = signum()
        if (sign != other.signum() || sign == 0) return sign.compareTo(other.signum())
        val left = magnitude()
        val right = other.magnitude()
        val order = (left.length.toLong() - scale).compareTo(right.length.toLong() - other.scale)
        if (order != 0) return order * sign
        for (index in 0 until maxOf(left.length, right.length)) {
            val digit = left.getOrElse(index) { '0' }.compareTo(right.getOrElse(index) { '0' })
            if (digit != 0) return digit * sign
        }
        return 0
    }

    override fun equals(other: Any?): Boolean =
        other is BigDecimal && scale == other.scale && compare(coefficient, other.coefficient) == 0

    override fun hashCode(): Int = integerHash(coefficient) * 31 + scale

    companion object {
        val ZERO = BigDecimal(0)
        val ONE = BigDecimal(1)
        val TEN = BigDecimal(10)
        fun valueOf(v: Long) = BigDecimal(v)
        fun valueOf(v: Double): BigDecimal {
            if (!v.isFinite()) throw NumberFormatException("Infinite or NaN")
            val shortest = BigDecimal(v.toString())
            val magnitude = kotlin.math.abs(v)
            if (magnitude == 0.0) return shortest.setScale(1)
            if (magnitude < 0.001 || magnitude >= 1e7) {
                val normalized = shortest.stripTrailingZeros()
                return if (normalized.precision() == 1) normalized.setScale(normalized.scale + 1) else normalized
            }
            return if (shortest.scale < 1) shortest.setScale(1) else shortest
        }
    }
}

private fun exactDouble(value: Double): Pair<Integer, Int> {
    if (!value.isFinite()) throw NumberFormatException("Infinite or NaN")
    if (value == 0.0) return integer("0") to 0
    val bits = value.toBits()
    val biasedExponent = (bits ushr 52).toInt() and 0x7ff
    val fraction = bits and 0x000f_ffff_ffff_ffffL
    var significand = if (biasedExponent == 0) fraction else fraction or (1L shl 52)
    val trailing = significand.countTrailingZeroBits()
    significand = significand shr trailing
    val exponent = maxOf(1, biasedExponent) - 1075 + trailing
    val numerator = integer((if (bits < 0) -significand else significand).toString())
    return if (exponent < 0) multiply(numerator, power(5, -exponent)) to -exponent
        else multiply(numerator, power(2, exponent)) to 0
}

private val decimalPattern = Regex("""([+-]?)([0-9]*)(?:\.([0-9]*))?(?:[eE]([+-]?[0-9]+))?""")

private fun parseDecimal(value: String): Pair<Integer, Int> {
    val ascii = value.map { it.digitToIntOrNull()?.digitToChar() ?: it }.joinToString("")
    val match = decimalPattern.matchEntire(ascii) ?: throw NumberFormatException("Invalid decimal: $value")
    val (sign, whole, fraction, exponent) = match.destructured
    if (whole.isEmpty() && fraction.isEmpty()) throw NumberFormatException("No digits found.")
    val exp = if (exponent.isEmpty()) 0 else exponent.toIntOrNull() ?: throw NumberFormatException("Exponent overflow.")
    val scale = fraction.length.toLong() - exp
    if (scale != scale.toInt().toLong()) throw NumberFormatException("Scale out of range.")
    return integer(sign + whole + fraction) to scale.toInt()
}

private fun saturatedScale(scale: Long): Int = scale.coerceIn(Int.MIN_VALUE.toLong(), Int.MAX_VALUE.toLong()).toInt()

private fun checkedScale(scale: Long): Int {
    val clipped = saturatedScale(scale)
    if (scale != clipped.toLong()) throw ArithmeticException(if (scale > 0) "Underflow" else "Overflow")
    return clipped
}

private fun zeroes(count: Long): String {
    if (count > Int.MAX_VALUE) throw ArithmeticException("Overflow")
    return "0".repeat(count.toInt())
}

private external interface Integer : JsAny

private fun integer(value: String): Integer = js("BigInt(value)")
private fun abs(value: Integer): Integer = js("value < 0n ? -value : value")
private fun negate(value: Integer): Integer = js("-value")
private fun sign(value: Integer): Int = js("value > 0n ? 1 : value < 0n ? -1 : 0")
private fun compare(a: Integer, b: Integer): Int = js("a > b ? 1 : a < b ? -1 : 0")
private fun add(a: Integer, b: Integer): Integer = js("a + b")
private fun multiply(a: Integer, b: Integer): Integer = js("a * b")
private fun divide(a: Integer, b: Integer): Integer = js("a / b")
private fun remainder(a: Integer, b: Integer): Integer = js("a % b")
private fun power(base: Int, exponent: Int): Integer = js("BigInt(base) ** BigInt(exponent)")
private fun shift(value: Integer, length: Int): Integer = multiply(value, power(10, length))
private fun decimalString(value: Integer): String = js("value.toString()")
private fun narrowToLong(value: Integer): String = js("BigInt.asIntN(64, value).toString()")
private fun gcd(a: Integer, b: Integer): Integer = js("{ while (b !== 0n) [a, b] = [b, a % b]; return a; }")
private fun integerHash(value: Integer): Int = js("""{
    const negative = value < 0n;
    let magnitude = negative ? -value : value, hash = 0;
    for (const block of magnitude.toString(16).padStart(Math.ceil(magnitude.toString(16).length / 8) * 8, "0").match(/.{8}/g)) {
        hash = (Math.imul(hash, 31) + parseInt(block, 16)) | 0;
    }
    return negative ? -hash : hash;
}""")
