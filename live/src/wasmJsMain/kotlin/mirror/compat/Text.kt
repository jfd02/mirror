package mirror.compat

import mirror.live.formatAndroid
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.intl.Locale as ComposeLocale
import java.util.Locale

// Star-imported into every ported file: JVM-only stdlib idioms, so they resolve ahead of the default imports.

// Java's StringBuilder.replace accepts an end past the last character.
fun StringBuilder.replace(start: Int, end: Int, value: String): StringBuilder =
    setRange(start, end.coerceAtMost(length), value)

fun String.format(vararg args: Any?): String = formatAndroid(this, args)
fun String.format(locale: Locale?, vararg args: Any?): String = formatAndroid(this, args)
fun String.Companion.format(format: String, vararg args: Any?): String = formatAndroid(format, args)
fun String.Companion.format(locale: Locale?, format: String, vararg args: Any?): String = formatAndroid(format, args)

fun String.uppercase(locale: Locale?): String =
    localeUppercase(this, (locale ?: Locale.getDefault()).toLanguageTag().ifEmpty { "und" })

fun String.lowercase(locale: Locale?): String =
    localeLowercase(this, (locale ?: Locale.getDefault()).toLanguageTag().ifEmpty { "und" })

private fun localeUppercase(value: String, tag: String): String = js("value.toLocaleUpperCase(tag)")
private fun localeLowercase(value: String, tag: String): String = js("value.toLocaleLowerCase(tag)")
fun String.capitalize(locale: Locale): String = replaceFirstChar { it.titlecase() }
fun Char.titlecase(locale: Locale): String = titlecase()
fun Char.uppercase(locale: Locale): String = uppercase()
fun Char.lowercase(locale: Locale): String = lowercase()


// Font padding is an Android text-layout notion; elsewhere there is nothing to include or exclude.
fun PlatformTextStyle(includeFontPadding: Boolean): PlatformTextStyle = PlatformTextStyle(spanStyle = null, paragraphStyle = null)

// Android code reads Compose's `Locale.platformLocale` as a java.util.Locale; on the web it is Intl.Locale.
// The port rewrites `.platformLocale` to this, on the same line.
val ComposeLocale.javaLocale: Locale get() = Locale.forLanguageTag(toLanguageTag())
