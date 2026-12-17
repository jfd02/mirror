package androidx.core.text

import android.text.Spannable
import android.text.SpannableString
import android.text.Spanned

inline fun <reified T : Any> Spanned.getSpans(start: Int = 0, end: Int = length): Array<T> =
    getSpans(start, end, T::class)

fun CharSequence.toSpannable(): Spannable = SpannableString.valueOf(this)
