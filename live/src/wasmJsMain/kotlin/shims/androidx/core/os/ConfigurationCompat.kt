package androidx.core.os

import android.content.res.Configuration
import java.util.Locale

object ConfigurationCompat {
    fun getLocales(configuration: Configuration): LocaleListCompat = LocaleListCompat(listOf(configuration.locale))
}

class LocaleListCompat(private val locales: List<Locale>) {
    operator fun get(index: Int): Locale? = locales.getOrNull(index)
    fun size(): Int = locales.size
    val isEmpty: Boolean get() = locales.isEmpty()
    fun isEmpty(): Boolean = locales.isEmpty()
    fun toLanguageTags(): String = locales.joinToString(",") { it.toLanguageTag() }
    override fun equals(other: Any?): Boolean = other is LocaleListCompat && locales == other.locales
    override fun hashCode(): Int = locales.hashCode()

    companion object {
        fun getDefault(): LocaleListCompat = LocaleListCompat(listOf(Locale.getDefault()))
        fun getEmptyLocaleList(): LocaleListCompat = LocaleListCompat(emptyList())
        fun create(vararg locales: Locale): LocaleListCompat = LocaleListCompat(locales.toList())
        fun forLanguageTags(tags: String): LocaleListCompat = LocaleListCompat(tags.split(',').filter { it.isNotBlank() }.map { Locale.forLanguageTag(it.trim()) })
    }
}
