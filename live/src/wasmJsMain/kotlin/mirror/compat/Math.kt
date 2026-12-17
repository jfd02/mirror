package mirror.compat

import java.math.BigDecimal

fun Double.toBigDecimal(): BigDecimal = BigDecimal.valueOf(this)
fun Int.toBigDecimal(): BigDecimal = BigDecimal(this)
fun Long.toBigDecimal(): BigDecimal = BigDecimal.valueOf(this)

object Math {
    const val PI = kotlin.math.PI

    fun toRadians(degrees: Double): Double = degrees * (PI / 180)
    fun round(value: Float): Int = kotlin.math.floor(value.toDouble() + 0.5).toInt()
    fun round(value: Double): Long = kotlin.math.floor(value + 0.5).toLong()
}
