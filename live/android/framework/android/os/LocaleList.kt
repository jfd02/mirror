// Translated from frameworks/base/core/java/android/os/LocaleList.java (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2015 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.os

import java.util.Locale

class LocaleList {
    // Not ported: Parcel serialization requires the Android runtime.
    private val mList: Array<Locale>
    private val mStringRepresentation: String

    operator fun get(index: Int): Locale? = mList.getOrNull(index)

    val isEmpty: Boolean
        get() = mList.isEmpty()

    val size: Int
        get() = mList.size

    fun indexOf(locale: Locale): Int = mList.indexOf(locale)

    override fun equals(other: Any?): Boolean {
        if (other === this) return true
        return other is LocaleList && mList.contentEquals(other.mList)
    }

    override fun hashCode(): Int = mList.contentHashCode()

    override fun toString(): String = mList.joinToString(",", "[", "]")

    fun toLanguageTags(): String = mStringRepresentation

    fun getIntersection(other: LocaleList): Array<Locale> {
        val intersection = ArrayList<Locale>()
        for (l1 in mList) {
            for (l2 in other.mList) {
                if (matchesLanguageAndScript(l2, l1)) {
                    intersection.add(l1)
                    break
                }
            }
        }
        return intersection.toTypedArray()
    }

    constructor(vararg list: Locale) {
        // The browser Locale is immutable, so the references do not need cloning.
        mList = if (list.isEmpty()) sEmptyList else list.distinct().toTypedArray()
        mStringRepresentation = mList.joinToString(",") { it.toLanguageTag() }
    }

    constructor(topLocale: Locale, otherLocales: LocaleList?) {
        val inputLength = otherLocales?.mList?.size ?: 0
        val topLocaleIndex = otherLocales?.indexOf(topLocale) ?: -1
        val outputLength = inputLength + if (topLocaleIndex == -1) 1 else 0
        mList =
            Array(outputLength) { i ->
                when {
                    i == 0 -> topLocale
                    topLocaleIndex == -1 || i <= topLocaleIndex ->
                        checkNotNull(otherLocales).mList[i - 1]
                    else -> checkNotNull(otherLocales).mList[i]
                }
            }
        mStringRepresentation = mList.joinToString(",") { it.toLanguageTag() }
    }

    private constructor(list: Array<Locale>, languageTags: String) {
        mList = list
        mStringRepresentation = languageTags
    }

    private fun findFirstMatchIndex(supportedLocale: Locale): Int {
        for (idx in mList.indices) {
            if (matchesLanguageAndScript(supportedLocale, mList[idx])) return idx
        }
        return Int.MAX_VALUE
    }

    private fun computeFirstMatchIndex(
        supportedLocales: Collection<String>,
        assumeEnglishIsSupported: Boolean,
    ): Int {
        if (mList.size == 1) return 0
        if (mList.isEmpty()) return -1

        var bestIndex = Int.MAX_VALUE
        if (assumeEnglishIsSupported) {
            val idx = findFirstMatchIndex(EN_LATN)
            if (idx == 0) return 0
            if (idx < bestIndex) bestIndex = idx
        }
        for (languageTag in supportedLocales) {
            val idx = findFirstMatchIndex(Locale.forLanguageTag(languageTag))
            if (idx == 0) return 0
            if (idx < bestIndex) bestIndex = idx
        }
        return if (bestIndex == Int.MAX_VALUE) 0 else bestIndex
    }

    private fun computeFirstMatch(
        supportedLocales: Collection<String>,
        assumeEnglishIsSupported: Boolean,
    ): Locale? = this[computeFirstMatchIndex(supportedLocales, assumeEnglishIsSupported)]

    fun getFirstMatch(supportedLocales: Array<String>): Locale? =
        computeFirstMatch(supportedLocales.asList(), false)

    fun getFirstMatchIndex(supportedLocales: Array<String>): Int =
        computeFirstMatchIndex(supportedLocales.asList(), false)

    fun getFirstMatchWithEnglishSupported(supportedLocales: Array<String>): Locale? =
        computeFirstMatch(supportedLocales.asList(), true)

    fun getFirstMatchIndexWithEnglishSupported(supportedLocales: Collection<String>): Int =
        computeFirstMatchIndex(supportedLocales, true)

    fun getFirstMatchIndexWithEnglishSupported(supportedLocales: Array<String>): Int =
        getFirstMatchIndexWithEnglishSupported(supportedLocales.asList())

    companion object {
        private val sEmptyList = emptyArray<Locale>()
        private val sEmptyLocaleList = LocaleList()

        val emptyLocaleList: LocaleList
            get() = sEmptyLocaleList

        fun forLanguageTags(list: String?): LocaleList {
            if (list.isNullOrEmpty()) return emptyLocaleList
            // Divergence: the Locale shim retains only the first two subtags. Preserve complete
            // tags for font fallback even when exposing their shim Locale values.
            val tags = list.split(',').dropLastWhile { it.isEmpty() }.distinct()
            return LocaleList(
                tags.map { Locale.forLanguageTag(it) }.toTypedArray(),
                tags.joinToString(","),
            )
        }

        private const val STRING_EN_XA = "en-XA"
        private const val STRING_AR_XB = "ar-XB"
        private val LOCALE_EN_XA = Locale("en", "XA")
        private val LOCALE_AR_XB = Locale("ar", "XB")
        private const val NUM_PSEUDO_LOCALES = 2

        fun isPseudoLocale(locale: Locale?): Boolean =
            locale == LOCALE_EN_XA || locale == LOCALE_AR_XB

        fun matchesLanguageAndScript(supported: Locale, desired: Locale): Boolean {
            if (supported == desired) return true
            if (supported.language != desired.language) return false
            if (isPseudoLocale(supported) || isPseudoLocale(desired)) return false

            val supportedScr = likelyLocaleScript(supported.toLanguageTag())
            if (supportedScr.isEmpty()) {
                val supportedRegion = supported.country
                return supportedRegion.isEmpty() || supportedRegion == desired.country
            }
            return supportedScr == likelyLocaleScript(desired.toLanguageTag())
        }

        private val EN_LATN = Locale.forLanguageTag("en-Latn")

        fun isPseudoLocalesOnly(supportedLocales: Array<String>?): Boolean {
            if (supportedLocales == null) return true
            if (supportedLocales.size > NUM_PSEUDO_LOCALES + 1) return false
            for (locale in supportedLocales) {
                if (locale.isNotEmpty() && locale != STRING_EN_XA && locale != STRING_AR_XB)
                    return false
            }
            return true
        }

        // Not ported: the default locale state is confined to the browser thread.
        internal class Defaults(private var locale: Locale) {
            var explicit: LocaleList? = null
            var list: LocaleList? = null
            var adjusted: LocaleList? = null
            var lastLocale: Locale? = null

            /** Each browser preview behaves like a separate Android process for its locale defaults. */
            fun <T> use(block: () -> T): T {
                val previousDefaults = defaults
                if (previousDefaults === this) return block()
                val previousLocale = Locale.getDefault()
                defaults = this
                Locale.setDefault(locale)
                try {
                    return block()
                } finally {
                    locale = Locale.getDefault()
                    Locale.setDefault(previousLocale)
                    defaults = previousDefaults
                }
            }
        }

        private var defaults = Defaults(Locale.getDefault())

        var default: LocaleList
            get() {
                val defaultLocale = Locale.getDefault()
                if (defaultLocale != defaults.lastLocale) {
                    defaults.lastLocale = defaultLocale
                    if (defaultLocale == defaults.list?.get(0))
                        return checkNotNull(defaults.list)
                    defaults.list = LocaleList(defaultLocale, defaults.explicit)
                    defaults.adjusted = defaults.list
                }
                return checkNotNull(defaults.list)
            }
            set(value) {
                setDefault(value, 0)
            }

        val adjustedDefault: LocaleList
            get() {
                default // Recalculate the default list if the locale changed.
                return checkNotNull(defaults.adjusted)
            }

        fun setDefault(locales: LocaleList, localeIndex: Int) {
            require(!locales.isEmpty) { "locales is empty" }
            val locale = checkNotNull(locales[localeIndex])
            defaults.lastLocale = locale
            Locale.setDefault(locale)
            defaults.explicit = locales
            defaults.list = locales
            defaults.adjusted =
                if (localeIndex == 0) locales else LocaleList(locale, locales)
        }
    }
}

// Divergence: the browser's Intl ICU implementation provides likely-subtag expansion.
@JsFun(
    """(tag) => {
    try {
        const locale = new Intl.Locale(tag);
        return locale.script || locale.maximize().script || "";
    } catch (_) {
        return "";
    }
}"""
)
internal external fun likelyLocaleScript(tag: String): String
