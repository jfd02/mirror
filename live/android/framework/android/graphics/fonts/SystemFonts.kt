// Translated from frameworks/base/graphics/java/android/graphics/fonts/SystemFonts.java
// (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright 2018 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.graphics.fonts

import android.graphics.FontListParser
import android.graphics.FontListParser.XmlPullParserException
import android.graphics.Typeface
import android.os.LocaleList
import android.os.likelyLocaleScript
import android.text.FontConfig
import android.text.FontConfig.Customization.LocaleFallback.Companion.OPERATION_APPEND
import android.text.FontConfig.Customization.LocaleFallback.Companion.OPERATION_PREPEND
import android.text.FontConfig.Customization.LocaleFallback.Companion.OPERATION_REPLACE
import android.util.Log
import android.util.SparseIntArray
import mirror.live.SystemFiles
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer

class SystemFonts {
    private constructor()

    private class NativeFamilyListSet {
        val familyList = ArrayList<FontFamily>()
        // Divergence: use reference identity directly instead of System.identityHashCode.
        val seenXmlFamilies = ArrayList<FontConfig.FontFamily>()
        var customFallback: String? = null
    }

    companion object {
        private const val TAG: String = "SystemFonts"

        private const val FONTS_XML: String = "/system/etc/font_fallback.xml"

        const val LEGACY_FONTS_XML: String = "/system/etc/fonts.xml"

        const val SYSTEM_FONT_DIR: String = "/system/fonts/"

        private const val OEM_XML: String = "/product/etc/fonts_customization.xml"

        const val OEM_FONT_DIR: String = "/product/fonts/"

        private const val DEVICE_FONTS_XML_DIR: String = "/system/etc/"

        private const val DEVICE_FONT_DIR: String = "/system/fonts/"

        // Not ported: the system font cache is confined to the browser thread.

        private var sAvailableFonts: Set<Font>? = null

        val availableFonts: Set<Font>
            get() = sAvailableFonts ?: Font.availableFonts.also { sAvailableFonts = it }

        fun resetAvailableFonts() {
            sAvailableFonts = null
        }

        fun resolveVarFamilyType(xmlFamily: FontConfig.FontFamily, familyName: String?): Int {
            var wghtCount = 0
            var italCount = 0
            var targetFonts = 0
            var hasItalicFont = false

            val fonts = xmlFamily.fontList
            for (i in 0 until fonts.size) {
                val font = fonts[i]

                if (familyName == null) { // for default family
                    if (font.fontFamilyName != null) {
                        continue // this font is not for the default family.
                    }
                } else { // for the specific family
                    if (familyName != font.fontFamilyName) {
                        continue // this font is not for given family.
                    }
                }

                val varTypeAxes = font.varTypeAxes
                if (varTypeAxes == 0) {
                    // If we see static font, we can immediately return as VAR_TYPE_NONE.
                    return FontFamily.Builder.VARIABLE_FONT_FAMILY_TYPE_NONE
                }

                if ((varTypeAxes and FontConfig.Font.VAR_TYPE_AXES_WGHT) != 0) {
                    wghtCount++
                }

                if ((varTypeAxes and FontConfig.Font.VAR_TYPE_AXES_ITAL) != 0) {
                    italCount++
                }

                if (font.style.slant == FontStyle.FONT_SLANT_ITALIC) {
                    hasItalicFont = true
                }
                targetFonts++
            }

            if (italCount == 0) { // No ital font.
                if (targetFonts == 1 && wghtCount == 1) {
                    // If there is only single font that has wght, use it for regular style and
                    // use synthetic bolding for italic.
                    return FontFamily.Builder.VARIABLE_FONT_FAMILY_TYPE_SINGLE_FONT_WGHT_ONLY
                } else if (targetFonts == 2 && wghtCount == 2 && hasItalicFont) {
                    // If there are two fonts and italic font is available, use them for regular and
                    // italic separately. (It is impossible to have two italic fonts. It will end up
                    // with Typeface creation failure.)
                    return FontFamily.Builder.VARIABLE_FONT_FAMILY_TYPE_TWO_FONTS_WGHT
                }
            } else if (italCount == 1) {
                // If ital font is included, a single font should support both wght and ital.
                if (wghtCount == 1 && targetFonts == 1) {
                    return FontFamily.Builder.VARIABLE_FONT_FAMILY_TYPE_SINGLE_FONT_WGHT_ITAL
                }
            }
            // Otherwise, unsupported.
            return FontFamily.Builder.VARIABLE_FONT_FAMILY_TYPE_NONE
        }

        private fun pushFamilyToFallback(
            xmlFamily: FontConfig.FontFamily,
            fallbackMap: MutableMap<String, NativeFamilyListSet>,
            cache: MutableMap<String, ByteBuffer>,
        ) {
            val languageTags = xmlFamily.localeList.toLanguageTags()
            val variant = xmlFamily.variant
            val defaultFonts = ArrayList<FontConfig.Font>()
            val specificFallbackFonts = linkedMapOf<String, ArrayList<FontConfig.Font>>()
            for (font in xmlFamily.fontList) {
                val fallbackName = font.fontFamilyName
                if (fallbackName == null) {
                    defaultFonts.add(font)
                } else {
                    specificFallbackFonts.getOrPut(fallbackName) { ArrayList() }.add(font)
                }
            }
            val defaultFamily =
                if (defaultFonts.isEmpty()) null
                else
                    createFontFamily(
                        defaultFonts,
                        languageTags,
                        variant,
                        resolveVarFamilyType(xmlFamily, null),
                        false,
                        cache,
                    )
            for ((name, familyListSet) in fallbackMap) {
                if (familyListSet.customFallback != null) continue
                if (familyListSet.seenXmlFamilies.any { it === xmlFamily }) continue
                familyListSet.seenXmlFamilies.add(xmlFamily)
                val fallback = specificFallbackFonts[name]
                val family =
                    if (fallback == null) defaultFamily
                    else
                        createFontFamily(
                            fallback,
                            languageTags,
                            variant,
                            resolveVarFamilyType(xmlFamily, name),
                            false,
                            cache,
                        ) ?: defaultFamily
                if (family != null) familyListSet.familyList.add(family)
            }
        }

        private fun createFontFamily(
            fonts: List<FontConfig.Font>,
            languageTags: String,
            variant: Int,
            varFamilyType: Int,
            isDefaultFallback: Boolean,
            cache: MutableMap<String, ByteBuffer>,
        ): FontFamily? {
            if (fonts.isEmpty()) return null

            var b: FontFamily.Builder? = null
            for (fontConfig in fonts) {
                val fullPath = fontConfig.file.path
                // Divergence: VirtualFiles provides font buffers without a memory-mapped file.
                val buffer =
                    cache[fullPath]
                        ?: try {
                            Font.readBuffer(fullPath).also { cache[fullPath] = it }
                        } catch (e: IOException) {
                            continue
                        }
                val font =
                    try {
                        Font.Builder(buffer, File(fullPath), languageTags)
                            .setWeight(fontConfig.style.weight)
                            .setSlant(fontConfig.style.slant)
                            .setTtcIndex(fontConfig.ttcIndex)
                            .setFontVariationSettings(fontConfig.fontVariationSettings)
                            .build()
                    } catch (e: IOException) {
                        throw RuntimeException(e)
                    }
                if (b == null) b = FontFamily.Builder(font) else b.addFont(font)
            }
            if (b == null) return null
            return try {
                b.build(languageTags, variant, false, isDefaultFallback, varFamilyType)
            } catch (e: Exception) {
                Log.e(
                    TAG,
                    "Failed during creating FontFamily, possibly invalid font format: ${fonts.joinToString(",")}",
                )
                null
            }
        }

        private fun appendNamedFamilyList(
            namedFamilyList: FontConfig.NamedFamilyList,
            bufferCache: MutableMap<String, ByteBuffer>,
            fallbackListMap: MutableMap<String, NativeFamilyListSet>,
        ) {
            val familyName = checkNotNull(namedFamilyList.name)
            val familyListSet = NativeFamilyListSet()
            for (xmlFamily in namedFamilyList.families) {
                val family =
                    createFontFamily(
                        xmlFamily.fontList,
                        xmlFamily.localeList.toLanguageTags(),
                        xmlFamily.variant,
                        resolveVarFamilyType(xmlFamily, null),
                        true,
                        bufferCache,
                    ) ?: return
                familyListSet.familyList.add(family)
                familyListSet.seenXmlFamilies.add(xmlFamily)
                // Divergence: cleanupDuplicateFontFallbacks is absent in the pinned runtime.
            }
            familyListSet.customFallback = namedFamilyList.fallback
            fallbackListMap[familyName] = familyListSet
        }

        private fun scriptMatch(localeList: LocaleList, targetScript: String): Boolean {
            if (localeList.isEmpty) return false
            for (tag in localeList.toLanguageTags().split(',')) {
                val baseScript = likelyLocaleScript(tag)
                if (baseScript == targetScript) return true
                if (targetScript == "Bopo" && baseScript == "Hanb") return true
                if (
                    targetScript == "Hani" &&
                        baseScript in listOf("Hanb", "Hans", "Hant", "Kore", "Jpan")
                )
                    return true
                if (
                    targetScript in listOf("Hira", "Hrkt", "Kana") &&
                        baseScript in listOf("Jpan", "Hrkt")
                )
                    return true
            }
            return false
        }

        fun getSystemFontConfig(
            updatableFontMap: Map<String, File>?,
            lastModifiedDate: Long,
            configVersion: Int,
        ): FontConfig {
            return getSystemFontConfigInternal(
                preinstalledFontsXml,
                SYSTEM_FONT_DIR,
                OEM_XML,
                OEM_FONT_DIR,
                updatableFontMap,
                lastModifiedDate,
                configVersion,
            )
        }

        fun getSystemFontConfigForTesting(
            fontsXml: String,
            updatableFontMap: Map<String, File>?,
            lastModifiedDate: Long,
            configVersion: Int,
        ): FontConfig {
            return getSystemFontConfigInternal(
                fontsXml,
                SYSTEM_FONT_DIR,
                OEM_XML,
                OEM_FONT_DIR,
                updatableFontMap,
                lastModifiedDate,
                configVersion,
            )
        }

        // Divergence: the pinned Robolectric distribution ships the legacy XML only.
        private val preinstalledFontsXml: String
            get() = if (SystemFiles.exists(FONTS_XML)) FONTS_XML else LEGACY_FONTS_XML

        val systemPreinstalledFontConfig: FontConfig
            get() =
                getSystemFontConfigInternal(
                    preinstalledFontsXml,
                    SYSTEM_FONT_DIR,
                    OEM_XML,
                    OEM_FONT_DIR,
                    null,
                    0,
                    0,
                )

        val systemPreinstalledFontConfigFromLegacyXml: FontConfig
            get() =
                getSystemFontConfigInternal(
                    LEGACY_FONTS_XML,
                    SYSTEM_FONT_DIR,
                    OEM_XML,
                    OEM_FONT_DIR,
                    null,
                    0,
                    0,
                )

        fun getSystemFontConfigInternal(
            fontsXml: String,
            systemFontDir: String,
            oemXml: String?,
            productFontDir: String?,
            updatableFontMap: Map<String, File>?,
            lastModifiedDate: Long,
            configVersion: Int,
        ): FontConfig {
            try {
                Log.i(TAG, "Loading font config from $fontsXml")
                return FontListParser.parse(
                    fontsXml,
                    systemFontDir,
                    oemXml,
                    productFontDir,
                    updatableFontMap,
                    lastModifiedDate,
                    configVersion,
                )
            } catch (e: IOException) {
                Log.e(TAG, "Failed to open/read system font configurations.", e)
            } catch (e: XmlPullParserException) {
                Log.e(TAG, "Failed to parse the system font configuration.", e)
            }
            return FontConfig(emptyList(), emptyList(), emptyList(), emptyList(), 0, 0)
        }

        fun buildSystemFallback(fontConfig: FontConfig): Map<String, Array<FontFamily>> =
            buildSystemFallback(fontConfig, linkedMapOf())

        fun buildSystemFallback(
            fontConfig: FontConfig,
            outBufferCache: MutableMap<String, ByteBuffer>,
        ): Map<String, Array<FontFamily>> {
            val fallbackListMap = linkedMapOf<String, NativeFamilyListSet>()
            val localeFallbacks = fontConfig.localeFallbackCustomizations
            val xmlFamilies = fontConfig.fontFamilies
            for (namedFamilyList in fontConfig.namedFamilyLists) {
                appendNamedFamilyList(namedFamilyList, outBufferCache, fallbackListMap)
            }

            // Then add fallback fonts to the fallback map.
            val customizations = ArrayList<FontConfig.Customization.LocaleFallback>()
            val seenCustomization = SparseIntArray()
            for (xmlFamily in xmlFamilies) {
                customizations.clear()
                for (j in localeFallbacks.indices) {
                    if (seenCustomization.get(j, -1) != -1) continue
                    val localeFallback = localeFallbacks[j]
                    if (scriptMatch(xmlFamily.localeList, localeFallback.script)) {
                        customizations.add(localeFallback)
                        seenCustomization.put(j, 1)
                    }
                }

                if (customizations.isEmpty()) {
                    pushFamilyToFallback(xmlFamily, fallbackListMap, outBufferCache)
                } else {
                    for (localeFallback in customizations) {
                        if (localeFallback.operation == OPERATION_PREPEND) {
                            pushFamilyToFallback(
                                localeFallback.family,
                                fallbackListMap,
                                outBufferCache,
                            )
                        }
                    }
                    var isReplaced = false
                    for (localeFallback in customizations) {
                        if (localeFallback.operation == OPERATION_REPLACE) {
                            pushFamilyToFallback(
                                localeFallback.family,
                                fallbackListMap,
                                outBufferCache,
                            )
                            isReplaced = true
                        }
                    }
                    if (!isReplaced)
                        pushFamilyToFallback(xmlFamily, fallbackListMap, outBufferCache)
                    for (localeFallback in customizations) {
                        if (localeFallback.operation == OPERATION_APPEND) {
                            pushFamilyToFallback(
                                localeFallback.family,
                                fallbackListMap,
                                outBufferCache,
                            )
                        }
                    }
                }
            }

            val fallbackMap = linkedMapOf<String, Array<FontFamily>>()
            for ((fallbackName, familyListSet) in fallbackListMap) {
                val customFallback = familyListSet.customFallback
                if (customFallback == null) {
                    fallbackMap[fallbackName] = familyListSet.familyList.toTypedArray()
                } else {
                    val fallbackListSet =
                        checkNotNull(fallbackListMap[customFallback]) {
                            "Unknown fallback target: $customFallback"
                        }
                    if (fallbackListSet.customFallback != null) {
                        throw UnsupportedOperationException(
                            "Nested fallback in system font definition is not supported."
                        )
                    }
                    fallbackMap[fallbackName] =
                        (familyListSet.familyList + fallbackListSet.familyList).toTypedArray()
                }
            }
            return fallbackMap
        }

        fun buildSystemTypefaces(
            fontConfig: FontConfig,
            fallbackMap: Map<String, Array<FontFamily>>,
        ): Map<String, Typeface> {
            val result = linkedMapOf<String, Typeface>()
            Typeface.initSystemDefaultTypefaces(fallbackMap, fontConfig.aliases, result)
            return result
        }
    }
}
