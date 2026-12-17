package android.icu.text

import android.icu.util.Measure
import android.icu.util.ULocale
import java.util.Locale
import kotlin.math.abs
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive

class MeasureFormat private constructor(
    private val locale: Locale,
    private val width: FormatWidth,
    private val numberFormat: NumberFormat?,
) {
    enum class FormatWidth(internal val display: String) {
        WIDE("long"), SHORT("short"), NARROW("narrow"),
    }

    fun format(measure: Measure): String {
        val number = measure.number.toDouble()
        val prefix = (numberFormat as? DecimalFormat)?.let {
            if (number < 0) it.negativePrefix else it.positivePrefix
        }.orEmpty()
        return prefix + formatUnit(
            locale.toLanguageTag().ifEmpty { "en-US" },
            if (prefix.isEmpty()) number else abs(number),
            measure.unit.identifier,
            width.display,
        )
    }

    fun formatMeasures(vararg measures: Measure): String {
        val values = JsonArray(measures.map { JsonPrimitive(format(it)) })
        return formatList(locale.toLanguageTag().ifEmpty { "en-US" }, width.display, values.toString())
    }

    companion object {
        fun getInstance(locale: Locale, width: FormatWidth): MeasureFormat = MeasureFormat(locale, width, null)

        fun getInstance(locale: ULocale, width: FormatWidth, format: NumberFormat): MeasureFormat =
            MeasureFormat(locale.locale, width, format)
    }
}

abstract class NumberFormat {
    companion object {
        fun getIntegerInstance(locale: Locale): NumberFormat {
            val symbols = DecimalFormatSymbols.getInstance(locale)
            return DecimalFormat().apply { negativePrefix = symbols.minusSignString }
        }
    }
}

class DecimalFormat internal constructor() : NumberFormat() {
    var positivePrefix: String = ""
    var negativePrefix: String = "-"
}

class DecimalFormatSymbols private constructor(val plusSignString: String, val minusSignString: String) {
    companion object {
        fun getInstance(locale: Locale): DecimalFormatSymbols {
            val tag = locale.toLanguageTag().ifEmpty { "en-US" }
            return DecimalFormatSymbols(sign(tag, 1.0, "plusSign"), sign(tag, -1.0, "minusSign"))
        }
    }
}

private fun sign(tag: String, value: Double, type: String): String =
    js("new Intl.NumberFormat(tag, { signDisplay: 'always' }).formatToParts(value).find(part => part.type === type).value")

private fun formatUnit(tag: String, value: Double, unit: String, display: String): String =
    js("new Intl.NumberFormat(tag, { style: 'unit', unit, unitDisplay: display }).format(value)")

private fun formatList(tag: String, style: String, values: String): String =
    js("new Intl.ListFormat(tag, { type: 'unit', style }).format(JSON.parse(values))")
