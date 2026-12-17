package java.text

import java.util.Currency
import java.util.Locale

/** Formats with the browser's Intl.NumberFormat, which follows the same CLDR data as the JVM. */
open class NumberFormat internal constructor(private val locale: Locale, private val style: String) {
    var minimumIntegerDigits: Int = 1
        set(value) {
            field = value.coerceAtLeast(0)
            if (maximumIntegerDigits < field) maximumIntegerDigits = field
        }
    var maximumIntegerDigits: Int = Int.MAX_VALUE
        set(value) {
            field = value.coerceAtLeast(0)
            if (minimumIntegerDigits > field) minimumIntegerDigits = field
        }
    var maximumFractionDigits: Int = if (style == "currency") 2 else 3
    var minimumFractionDigits: Int = if (style == "currency") 2 else 0
    var isGroupingUsed: Boolean = true
    var currency: Currency = Currency.forNumberFormat(locale)

    open fun format(number: Number): String = intlFormat(
        locale.toLanguageTag().ifEmpty { "en-US" }, style, currency.currencyCode,
        minimumIntegerDigits.coerceIn(1, 21), maximumIntegerDigits, minimumFractionDigits, maximumFractionDigits,
        isGroupingUsed, number.toDouble(),
    )

    fun format(number: Long): String = format(number as Number)
    fun format(number: Double): String = format(number as Number)

    open fun parse(text: String): Number {
        val tag = locale.toLanguageTag().ifEmpty { "en-US" }
        return parseNumber(text, DecimalFormatSymbols(locale), numberSymbol(tag, "minusSign").first())
    }

    protected fun parseNumber(text: String, symbols: DecimalFormatSymbols, minus: Char): Number {
        val normalized = buildString {
            for ((index, character) in text.withIndex()) {
                when {
                    index == 0 && (character == minus || character == '-') -> append('-')
                    character == symbols.groupingSeparator && isGroupingUsed && '.' !in this -> Unit
                    character == symbols.decimalSeparator && '.' !in this -> append('.')
                    character.isDigit() -> append(character.digitToInt())
                    else -> break
                }
            }
        }
        val number = normalized.toLongOrNull() ?: normalized.toDoubleOrNull() ?: throw ParseException(text, 0)
        return if (style == "percent") number.toDouble() / 100 else number
    }

    companion object {
        fun getInstance(locale: Locale = Locale.getDefault(Locale.Category.FORMAT)): NumberFormat = getNumberInstance(locale)
        fun getNumberInstance(locale: Locale = Locale.getDefault(Locale.Category.FORMAT)): NumberFormat =
            DecimalFormat("#,##0.###", DecimalFormatSymbols(locale))
        fun getIntegerInstance(locale: Locale = Locale.getDefault(Locale.Category.FORMAT)) = NumberFormat(locale, "decimal").apply { maximumFractionDigits = 0 }
        fun getCurrencyInstance(locale: Locale = Locale.getDefault(Locale.Category.FORMAT)) = NumberFormat(locale, "currency")
        fun getPercentInstance(locale: Locale = Locale.getDefault(Locale.Category.FORMAT)) = NumberFormat(locale, "percent").apply { maximumFractionDigits = 0 }
    }
}

class ParseException(message: String, val errorOffset: Int) : Exception(message)

internal fun numberSymbol(locale: String, type: String): String = js(
    "new Intl.NumberFormat(locale).formatToParts(-12345.6).find(part => part.type === type).value",
)

private fun intlFormat(
    locale: String, style: String, currency: String, minIntegerDigits: Int, maxIntegerDigits: Int,
    minFd: Int, maxFd: Int, grouping: Boolean, value: Double,
): String = js("""(() => {
    const format = new Intl.NumberFormat(locale, {
        style, currency: style === 'currency' ? currency : undefined, minimumIntegerDigits: minIntegerDigits,
        minimumFractionDigits: minFd, maximumFractionDigits: maxFd, useGrouping: grouping
    });
    if (maxIntegerDigits >= 312) return format.format(value);
    const parts = format.formatToParts(value);
    let keep = maxIntegerDigits;
    for (let i = parts.length - 1; i >= 0; i--) {
        const part = parts[i];
        if (part.type === 'integer') {
            const digits = Array.from(part.value);
            part.value = digits.slice(Math.max(0, digits.length - keep)).join('');
            keep = Math.max(0, keep - digits.length);
        } else if (part.type === 'group' && keep === 0) part.value = '';
    }
    return parts.map(part => part.value).join('');
})()""")
