package androidx.core.text

import android.text.Html
import android.text.Spanned
import android.text.SpannedString

/** AndroidX delegates to the framework overload with flags on API 24 and later. */
object HtmlCompat {
    const val FROM_HTML_MODE_LEGACY = Html.FROM_HTML_MODE_LEGACY
    const val FROM_HTML_MODE_COMPACT = Html.FROM_HTML_MODE_COMPACT
    const val FROM_HTML_OPTION_USE_CSS_COLORS = Html.FROM_HTML_OPTION_USE_CSS_COLORS
    fun fromHtml(source: String, flags: Int): Spanned = Html.fromHtml(source, flags)
}

fun String.parseAsHtml(flags: Int = HtmlCompat.FROM_HTML_MODE_LEGACY): Spanned = HtmlCompat.fromHtml(this, flags)

fun CharSequence.toSpanned(): Spanned = SpannedString.valueOf(this)
