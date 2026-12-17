package androidx.core.text

fun CharSequence.isDigitsOnly(): Boolean = onlyDecimalDigits(toString())

private fun onlyDecimalDigits(value: String): Boolean = js("!/\\P{Decimal_Number}/u.test(value)")
