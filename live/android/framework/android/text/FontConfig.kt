// Translated from frameworks/base/core/java/android/text/FontConfig.java (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2017 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.text

import android.graphics.fonts.FontStyle
import android.graphics.fonts.FontVariationAxis
import android.os.LocaleList
import android.os.likelyLocaleScript
import java.io.File
import java.util.Locale

class FontConfig {
    // Not ported: Parcel serialization and SystemFont IPC types require the Android runtime.

    private val mFamilies: List<FontFamily>

    private val mAliases: List<Alias>

    private val mNamedFamilyLists: List<NamedFamilyList>

    private val mLocaleFallbackCustomizations: List<Customization.LocaleFallback>

    private val mLastModifiedTimeMillis: Long

    private val mConfigVersion: Int

    constructor(
        families: List<FontFamily>,
        aliases: List<Alias>,
        namedFamilyLists: List<NamedFamilyList>,
        localeFallbackCustomizations: List<Customization.LocaleFallback>,
        lastModifiedTimeMillis: Long,
        configVersion: Int,
    ) {
        mFamilies = families
        mAliases = aliases
        mNamedFamilyLists = namedFamilyLists
        mLocaleFallbackCustomizations = localeFallbackCustomizations
        mLastModifiedTimeMillis = lastModifiedTimeMillis
        mConfigVersion = configVersion
    }

    constructor(
        families: List<FontFamily>,
        aliases: List<Alias>,
        lastModifiedTimeMillis: Long,
        configVersion: Int,
    ) : this(families, aliases, emptyList(), emptyList(), lastModifiedTimeMillis, configVersion)

    val fontFamilies: List<FontFamily>
        get() = mFamilies

    val aliases: List<Alias>
        get() = mAliases

    val namedFamilyLists: List<NamedFamilyList>
        get() = mNamedFamilyLists

    val localeFallbackCustomizations: List<Customization.LocaleFallback>
        get() = mLocaleFallbackCustomizations

    val lastModifiedTimeMillis: Long
        get() = mLastModifiedTimeMillis

    val configVersion: Int
        get() = mConfigVersion

    val families: Array<FontFamily>
        get() = mFamilies.toTypedArray()

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other == null || this::class != other::class) return false
        val that = (other as FontConfig)
        return mLastModifiedTimeMillis == that.mLastModifiedTimeMillis &&
            mConfigVersion == that.mConfigVersion &&
            mFamilies == that.mFamilies &&
            mAliases == that.mAliases
    }

    override fun hashCode(): Int =
        arrayOf(mFamilies, mAliases, mLastModifiedTimeMillis, mConfigVersion).contentHashCode()

    override fun toString(): String {
        return "FontConfig{" +
            "mFamilies=" +
            mFamilies +
            ", mAliases=" +
            mAliases +
            ", mLastModifiedTimeMillis=" +
            mLastModifiedTimeMillis +
            ", mConfigVersion=" +
            mConfigVersion +
            '}'
    }

    class Font {
        // Not ported: Parcel serialization and SystemFont IPC types require the Android runtime.

        private val mFile: File

        private val mOriginalFile: File?

        private val mPostScriptName: String

        private val mStyle: FontStyle

        private val mIndex: Int

        private val mFontVariationSettings: String

        private val mFontFamilyName: String?

        private val mVarTypeAxes: Int

        constructor(
            `file`: File,
            originalFile: File?,
            postScriptName: String,
            style: FontStyle,
            index: Int,
            fontVariationSettings: String,
            fontFamilyName: String?,
            varTypeAxes: Int,
        ) {
            mFile = `file`
            mOriginalFile = originalFile
            mPostScriptName = postScriptName
            mStyle = style
            mIndex = index
            mFontVariationSettings = fontVariationSettings
            mFontFamilyName = fontFamilyName
            mVarTypeAxes = varTypeAxes
        }

        val `file`: File
            get() = mFile

        val originalFile: File?
            get() = mOriginalFile

        val style: FontStyle
            get() = mStyle

        val fontVariationSettings: String
            get() = mFontVariationSettings

        val fontFamilyName: String?
            get() = mFontFamilyName

        val ttcIndex: Int
            get() = mIndex

        val postScriptName: String
            get() = mPostScriptName

        val varTypeAxes: Int
            get() = mVarTypeAxes

        val axes: Array<FontVariationAxis>?
            get() = FontVariationAxis.fromFontVariationSettings(mFontVariationSettings)

        val weight: Int
            get() = mStyle.weight

        val isItalic: Boolean
            get() = mStyle.slant == FontStyle.FONT_SLANT_ITALIC

        companion object {
            const val VAR_TYPE_AXES_NONE = 0
            const val VAR_TYPE_AXES_WGHT = 1
            const val VAR_TYPE_AXES_ITAL = 2
        }

        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other == null || this::class != other::class) return false
            val font = (other as Font)
            return mIndex == font.mIndex &&
                mFile == font.mFile &&
                mOriginalFile == font.mOriginalFile &&
                mStyle == font.mStyle &&
                mFontVariationSettings == font.mFontVariationSettings &&
                mFontFamilyName == font.mFontFamilyName &&
                mVarTypeAxes == font.mVarTypeAxes
        }

        override fun hashCode(): Int {
            return arrayOf(
                    mFile,
                    mOriginalFile,
                    mStyle,
                    mIndex,
                    mFontVariationSettings,
                    mFontFamilyName,
                    mVarTypeAxes,
                )
                .contentHashCode()
        }

        override fun toString(): String {
            return "Font{" +
                "mFile=" +
                mFile +
                ", mOriginalFile=" +
                mOriginalFile +
                ", mStyle=" +
                mStyle +
                ", mIndex=" +
                mIndex +
                ", mFontVariationSettings='" +
                mFontVariationSettings +
                '\'' +
                ", mFontFamilyName='" +
                mFontFamilyName +
                '\'' +
                ", mVarTypeAxes='" +
                mVarTypeAxes +
                '\'' +
                '}'
        }
    }

    class Alias {
        // Not ported: Parcel serialization and SystemFont IPC types require the Android runtime.

        private val mName: String

        private val mOriginal: String

        private val mWeight: Int

        constructor(name: String, original: String, weight: Int) {
            mName = name
            mOriginal = original
            mWeight = weight
        }

        val name: String
            get() = mName

        val original: String
            get() = mOriginal

        val weight: Int
            get() = mWeight

        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other == null || this::class != other::class) return false
            val alias = (other as Alias)
            return mWeight == alias.mWeight && mName == alias.mName && mOriginal == alias.mOriginal
        }

        override fun hashCode(): Int = arrayOf(mName, mOriginal, mWeight).contentHashCode()

        override fun toString(): String {
            return "Alias{" +
                "mName='" +
                mName +
                '\'' +
                ", mOriginal='" +
                mOriginal +
                '\'' +
                ", mWeight=" +
                mWeight +
                '}'
        }
    }

    class FontFamily {
        // Not ported: Parcel serialization and SystemFont IPC types require the Android runtime.

        private val mFonts: List<Font>

        private val mLocaleList: LocaleList

        private val mVariant: Int

        private val mPriority: Int

        private val mIsSupplemental: Boolean

        private val mPreloadStrategy: Int

        constructor(
            fonts: List<Font>,
            localeList: LocaleList,
            variant: Int,
        ) : this(fonts, localeList, variant, -1, false, PRELOAD_STRATEGY_LOCALE)

        constructor(
            fonts: List<Font>,
            localeList: LocaleList,
            variant: Int,
            priority: Int,
        ) : this(fonts, localeList, variant, priority, false, PRELOAD_STRATEGY_LOCALE)

        constructor(
            fonts: List<Font>,
            localeList: LocaleList,
            variant: Int,
            isSupplemental: Boolean,
        ) : this(fonts, localeList, variant, -1, isSupplemental, PRELOAD_STRATEGY_LOCALE)

        constructor(
            fonts: List<Font>,
            localeList: LocaleList,
            variant: Int,
            priority: Int,
            isSupplemental: Boolean,
            preloadStrategy: Int,
        ) {
            mFonts = fonts
            mLocaleList = localeList
            mVariant = variant
            mPriority = priority
            mIsSupplemental = isSupplemental
            mPreloadStrategy = preloadStrategy
        }

        val fontList: List<Font>
            get() = mFonts

        val name: String?
            get() = null

        val localeList: LocaleList
            get() = mLocaleList

        val variant: Int
            get() = mVariant

        val priority: Int
            get() = mPriority

        val isSupplemental: Boolean
            get() = mIsSupplemental

        val preloadStrategy: Int
            get() = mPreloadStrategy

        val fonts: Array<Font>?
            get() = mFonts.toTypedArray()

        val languages: String
            get() = mLocaleList.toLanguageTags()

        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other == null || this::class != other::class) return false
            val that = (other as FontFamily)
            if (com.android.text.flags.Flags.insertFontFamily()) {
                return mVariant == that.mVariant &&
                    mPriority == that.mPriority &&
                    mFonts == that.mFonts &&
                    mLocaleList == that.mLocaleList &&
                    mIsSupplemental == that.mIsSupplemental &&
                    mPreloadStrategy == that.mPreloadStrategy
            }
            return mVariant == that.mVariant &&
                mFonts == that.mFonts &&
                mLocaleList == that.mLocaleList &&
                mIsSupplemental == that.mIsSupplemental &&
                mPreloadStrategy == that.mPreloadStrategy
        }

        override fun hashCode(): Int {
            if (com.android.text.flags.Flags.insertFontFamily()) {
                return arrayOf(
                        mFonts,
                        mLocaleList,
                        mVariant,
                        mPriority,
                        mIsSupplemental,
                        mPreloadStrategy,
                    )
                    .contentHashCode()
            }
            return arrayOf(mFonts, mLocaleList, mVariant, mIsSupplemental, mPreloadStrategy)
                .contentHashCode()
        }

        override fun toString(): String {
            if (com.android.text.flags.Flags.insertFontFamily()) {
                return "FontFamily{" +
                    "mFonts=" +
                    mFonts +
                    ", mLocaleList=" +
                    mLocaleList +
                    ", mVariant=" +
                    mVariant +
                    ", mPriority=" +
                    mPriority +
                    ", mIsSupplemental=" +
                    mIsSupplemental +
                    ", mPreloadStrategy=" +
                    mPreloadStrategy +
                    '}'
            }
            return "FontFamily{" +
                "mFonts=" +
                mFonts +
                ", mLocaleList=" +
                mLocaleList +
                ", mVariant=" +
                mVariant +
                ", mIsSupplemental=" +
                mIsSupplemental +
                ", mPreloadStrategy=" +
                mPreloadStrategy +
                '}'
        }

        companion object {
            const val PRELOAD_STRATEGY_LOCALE = 0
            const val PRELOAD_STRATEGY_ALWAYS = 1
            const val PRELOAD_STRATEGY_NONE = 2

            const val VARIANT_DEFAULT = 0
            const val VARIANT_COMPACT = 1
            const val VARIANT_ELEGANT = 2

            fun preloadStrategyToString(preloadStrategy: Int): String =
                when (preloadStrategy) {
                    PRELOAD_STRATEGY_NONE -> "none"
                    PRELOAD_STRATEGY_ALWAYS -> "always"
                    PRELOAD_STRATEGY_LOCALE -> "locale"
                    else -> "unknown"
                }
        }
    }

    class NamedFamilyList {
        // Not ported: Parcel serialization and SystemFont IPC types require the Android runtime.

        private val mFamilies: List<FontFamily>

        private val mName: String?

        private val mFallback: String?

        constructor(families: List<FontFamily>, name: String?, fallback: String?) {
            mFamilies = families
            mName = name
            mFallback = fallback
        }

        constructor(family: FontFamily) : this(listOf(family), family.name, null)

        val families: List<FontFamily>
            get() = mFamilies

        val name: String?
            get() = mName

        val fallback: String?
            get() = mFallback

        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other == null || this::class != other::class) return false
            val that = (other as NamedFamilyList)
            return mFamilies == that.mFamilies && mName == that.mName
        }

        override fun hashCode(): Int = arrayOf(mFamilies, mName).contentHashCode()

        override fun toString(): String {
            return "NamedFamilyList{" +
                "mFamilies=" +
                mFamilies +
                ", mName='" +
                mName +
                '\'' +
                ", mFallback='" +
                mFallback +
                '\'' +
                '}'
        }
    }

    open class Customization {
        private constructor() {}

        open class LocaleFallback {
            private val mLocale: Locale

            private val mOperation: Int

            private val mFamily: FontFamily

            private val mScript: String

            constructor(locale: Locale, operation: Int, family: FontFamily) {
                mLocale = locale
                mOperation = operation
                mFamily = family
                mScript = resolveScript(locale)
            }

            companion object {
                const val OPERATION_PREPEND = 0
                const val OPERATION_APPEND = 1
                const val OPERATION_REPLACE = 2
            }

            open val locale: Locale
                get() = mLocale

            open val operation: Int
                get() = mOperation

            open val family: FontFamily
                get() = mFamily

            open val script: String
                get() = mScript

            override fun toString(): String {
                return "LocaleFallback{" +
                    "mLocale=" +
                    mLocale +
                    ", mOperation=" +
                    mOperation +
                    ", mFamily=" +
                    mFamily +
                    '}'
            }
        }
    }

    companion object {
        fun resolveScript(locale: Locale): String = likelyLocaleScript(locale.toLanguageTag())
    }
}
