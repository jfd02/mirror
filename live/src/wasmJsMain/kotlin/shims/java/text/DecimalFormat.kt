package java.text

import java.util.Locale

/** The browser's decimal symbols for the Java locale used by the preview. */
class DecimalFormatSymbols(internal val locale: Locale = Locale.getDefault(Locale.Category.FORMAT)) {
    internal val languageTag get() = locale.toLanguageTag().ifEmpty { "en-US" }
    var decimalSeparator: Char = numberSymbol(languageTag, "decimal").first()
    var groupingSeparator: Char = numberSymbol(languageTag, "group").first()

    companion object {
        fun getInstance(locale: Locale = Locale.getDefault(Locale.Category.FORMAT)): DecimalFormatSymbols = DecimalFormatSymbols(locale)
    }
}

/** Plain digit patterns with required digits, optional digits and grouping. */
class DecimalFormat(pattern: String, var decimalFormatSymbols: DecimalFormatSymbols = DecimalFormatSymbols()) :
    NumberFormat(decimalFormatSymbols.locale, "decimal") {
    private var groupSize = 0
    private var alwaysShowDecimal = false
    var positivePrefix = ""
    var positiveSuffix = ""

    init {
        applyPattern(pattern)
    }

    fun applyPattern(pattern: String) {
        val (prefix, digits, suffix) = requireNotNull(digitPattern.matchEntire(pattern)) { "Unsupported decimal pattern $pattern" }.destructured
        positivePrefix = prefix
        positiveSuffix = suffix
        val integer = digits.substringBefore('.')
        val fraction = digits.substringAfter('.', "")
        groupSize = integer.substringAfterLast(',', "").length
        isGroupingUsed = groupSize > 0
        alwaysShowDecimal = digits.endsWith('.')
        minimumIntegerDigits = integer.count { it == '0' }
        minimumFractionDigits = fraction.count { it == '0' }
        maximumFractionDigits = fraction.length
        // Keep one digit when a pattern has no required digit on either side of the separator.
        if (minimumIntegerDigits == 0 && minimumFractionDigits == 0) minimumIntegerDigits = 1
    }

    override fun format(number: Number): String = with(decimalFormatSymbols) {
        positivePrefix + formatDecimal(
            languageTag, number.toString(), minimumIntegerDigits, maximumIntegerDigits, minimumFractionDigits,
            maxOf(minimumFractionDigits, maximumFractionDigits), if (isGroupingUsed) groupSize else 0,
            decimalSeparator.toString(), groupingSeparator.toString(), alwaysShowDecimal,
        ) + positiveSuffix
    }

    override fun parse(text: String): Number = parseNumber(
        text.removePrefix(positivePrefix), decimalFormatSymbols,
        numberSymbol(decimalFormatSymbols.languageTag, "minusSign").first(),
    )

    companion object {
        private val digitPattern = Regex("""([^0#]*?)([#,0]*[0#][#,0]*(?:\.[0#]*)?|\.[0#]+)(.*)""")
    }
}

class FieldPosition(val field: Int)

private fun formatDecimal(
    locale: String, value: String, minInt: Int, maxInt: Int, minFraction: Int, maxFraction: Int, groupSize: Int,
    decimal: String, grouping: String, alwaysShowDecimal: Boolean,
): String = js(
    """(() => {
        const format = new Intl.NumberFormat(locale, {
            useGrouping: false, minimumIntegerDigits: Math.min(21, Math.max(1, minInt)),
            minimumFractionDigits: minFraction, maximumFractionDigits: maxFraction, roundingMode: 'halfEven',
        });
        const parts = format.formatToParts(value);
        const zero = format.formatToParts(0).find(part => part.type === 'integer').value;
        return parts.map(part => {
            if (part.type === 'decimal') return decimal;
            if (part.type !== 'integer') return part.value;
            if (minInt === 0 && part.value === zero) return '';
            const digits = Array.from(part.value);
            if (digits.length > maxInt) digits.splice(0, digits.length - maxInt);
            if (groupSize <= 0) return digits.join('');
            return digits.map((digit, i) => i > 0 && (digits.length - i) % groupSize === 0 ? grouping + digit : digit).join('');
        }).join('') + (alwaysShowDecimal && parts.some(part => part.type === 'integer') ? decimal : '');
    })()""",
)
