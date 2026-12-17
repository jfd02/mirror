package androidx.core.text.util

import android.text.Spannable
import android.text.util.Linkify

object LinkifyCompat {
    @Retention(AnnotationRetention.SOURCE)
    annotation class LinkifyMask

    fun addLinks(text: Spannable, @LinkifyMask mask: Int): Boolean = Linkify.addLinks(text, mask)
}
