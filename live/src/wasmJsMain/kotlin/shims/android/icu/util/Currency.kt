package android.icu.util

import java.util.Locale
import java.util.Currency as LocaleCurrency

/** Currency codes and localized names from the browser's ICU data. */
data class Currency private constructor(val currencyCode: String) {
    val displayName: String get() = getDisplayName(Locale.getDefault())

    fun getDisplayName(locale: Locale): String = currencyName(locale.toLanguageTag().ifEmpty { "en-US" }, currencyCode)

    override fun toString(): String = currencyCode

    companion object {
        fun getInstance(code: String): Currency {
            require(code.length == 3 && code.all { it in 'A'..'Z' || it in 'a'..'z' }) { "Invalid currency code $code" }
            return Currency(code.uppercase())
        }

        fun getInstance(locale: Locale): Currency = getInstance(LocaleCurrency.forNumberFormat(locale).currencyCode)

        fun getAvailableCurrencies(): Set<Currency> = supportedCurrencies().split(',').mapTo(linkedSetOf(), ::getInstance)
    }
}

private fun supportedCurrencies(): String = js("Intl.supportedValuesOf('currency').join(',')")

private fun currencyName(locale: String, code: String): String =
    js("new Intl.DisplayNames(locale, { type: 'currency' }).of(code) ?? code")
