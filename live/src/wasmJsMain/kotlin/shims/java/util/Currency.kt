package java.util

/** OpenJDK 21 ISO 4217 codes and localized CLDR symbols. */
class Currency private constructor(val currencyCode: String, val defaultFractionDigits: Int) {
    val symbol: String get() = getSymbol(Locale.getDefault(Locale.Category.DISPLAY))

    fun getSymbol(locale: Locale): String {
        val language = locale.language.lowercase()
        val script = locale.script.lowercase()
        val region = locale.country.lowercase()
        val tag = locale.toLanguageTag().lowercase()
        val symbols = localizedSymbols[tag]
            ?: localizedSymbols["$language-$script-$region"]
            ?: localizedSymbols["$language-$script"]
            ?: localizedSymbols["$language-$region"]
            ?: localizedSymbols[language]
            ?: localizedSymbols["und"]
        return symbols?.get(currencyCode) ?: currencyCode
    }

    override fun toString(): String = currencyCode

    companion object {
        private val currencies by lazy {
            currencyFractions.trim().split(Regex("\\s+")).associate {
                val code = it.take(3)
                code to Currency(code, it.substring(3).toInt())
            }
        }
        private val regions by lazy {
            regionCurrencies.trim().split(Regex("\\s+")).associate { it.take(2) to it.drop(2) }
        }
        private val localizedSymbols by lazy {
            buildMap {
                for (row in currencySymbolRows.trim().lineSequence()) {
                    val parts = row.split('|')
                    val symbols = parts.drop(1).filter(String::isNotEmpty).associate {
                        it.take(3) to it.drop(3).replace("\\u0024", "$")
                    }
                    for (tag in parts[0].split(' ')) put(tag.lowercase(), symbols)
                }
            }
        }

        fun getInstance(currencyCode: String): Currency =
            requireNotNull(currencies[currencyCode]) { "Unsupported currency code: $currencyCode" }

        fun getInstance(locale: Locale): Currency? {
            val code = requireNotNull(regions[locale.country.uppercase()]) { "Unsupported country: ${locale.country}" }
            return currencies[code]
        }

        fun getAvailableCurrencies(): MutableSet<Currency> = currencies.values.toMutableSet()

        internal fun forNumberFormat(locale: Locale): Currency =
            currencies[regions[locale.country.uppercase()]] ?: getInstance("XXX")
    }
}
