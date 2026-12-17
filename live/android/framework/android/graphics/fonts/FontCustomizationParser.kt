// Translated from frameworks/base/graphics/java/android/graphics/fonts/FontCustomizationParser.java
// (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2018 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.graphics.fonts

import android.graphics.FontListParser
import android.graphics.FontListParser.XmlPullParser
import android.text.FontConfig.Alias
import android.text.FontConfig.Customization.LocaleFallback
import android.text.FontConfig.NamedFamilyList
import java.io.File
import java.util.Locale

open class FontCustomizationParser {
    open class Result(
        private val mAdditionalNamedFamilies: Map<String, NamedFamilyList>,
        private val mLocaleFamilyCustomizations: List<LocaleFallback>,
        private val mAdditionalAliases: List<Alias>,
    ) {
        constructor() : this(emptyMap(), emptyList(), emptyList())

        open val additionalNamedFamilies: Map<String, NamedFamilyList>
            get() = mAdditionalNamedFamilies

        open val additionalAliases: List<Alias>
            get() = mAdditionalAliases

        open val localeFamilyCustomizations: List<LocaleFallback>
            get() = mLocaleFamilyCustomizations
    }

    companion object {
        private const val TAG = "FontCustomizationParser"

        // Divergence: VirtualFiles provides the customization XML as bytes.
        fun parse(input: ByteArray, fontDir: String, updatableFontMap: Map<String, File>?): Result {
            val parser = XmlPullParser(input)
            parser.nextTag()
            return readFamilies(parser, fontDir, updatableFontMap)
        }

        private fun validateAndTransformToResult(
            families: List<NamedFamilyList>,
            outLocaleFamilies: List<LocaleFallback>,
            aliases: List<Alias>,
        ): Result {
            val namedFamily = HashMap<String, NamedFamilyList>()
            for (family in families) {
                val name =
                    requireNotNull(family.name) {
                        "new-named-family requires name attribute or new-default-fallback-family requires fallackTarget attribute"
                    }
                require(namedFamily.put(name, family) == null) {
                    "new-named-family requires unique name attribute"
                }
            }
            return Result(namedFamily, outLocaleFamilies, aliases)
        }

        private fun readFamilies(
            parser: XmlPullParser,
            fontDir: String,
            updatableFontMap: Map<String, File>?,
        ): Result {
            val families = ArrayList<NamedFamilyList>()
            val aliases = ArrayList<Alias>()
            val outLocaleFamilies = ArrayList<LocaleFallback>()
            parser.require(XmlPullParser.START_TAG, null, "fonts-modification")
            while (parser.next() != XmlPullParser.END_TAG) {
                if (parser.eventType != XmlPullParser.START_TAG) continue
                when (parser.name) {
                    "family" ->
                        readFamily(parser, fontDir, families, outLocaleFamilies, updatableFontMap)
                    "family-list" -> readFamilyList(parser, fontDir, families, updatableFontMap)
                    "alias" -> aliases.add(FontListParser.readAlias(parser))
                    else -> FontListParser.skip(parser)
                }
            }
            return validateAndTransformToResult(families, outLocaleFamilies, aliases)
        }

        private fun readFamily(
            parser: XmlPullParser,
            fontDir: String,
            out: MutableList<NamedFamilyList>,
            outCustomization: MutableList<LocaleFallback>,
            updatableFontMap: Map<String, File>?,
        ) {
            val customizationType =
                requireNotNull(parser.getAttributeValue(null, "customizationType")) {
                    "customizationType must be specified"
                }
            when (customizationType) {
                "new-named-family" -> {
                    val fontFamily =
                        FontListParser.readNamedFamily(parser, fontDir, updatableFontMap, false)
                    if (fontFamily != null) out.add(fontFamily)
                }
                "new-locale-family" -> {
                    val lang = parser.getAttributeValue(null, "lang")
                    val op = parser.getAttributeValue(null, "operation")
                    val intOp =
                        when (op) {
                            "append" -> LocaleFallback.OPERATION_APPEND
                            "prepend" -> LocaleFallback.OPERATION_PREPEND
                            "replace" -> LocaleFallback.OPERATION_REPLACE
                            else -> throw IllegalArgumentException("Unknown operation=$op")
                        }

                    val family = FontListParser.readFamily(parser, fontDir, updatableFontMap, false)
                    // Consume ignored families without registering a customization.
                    if (family != null) {
                        outCustomization.add(
                            LocaleFallback(
                                Locale.forLanguageTag(requireNotNull(lang)),
                                intOp,
                                family,
                            )
                        )
                    }
                }
                else ->
                    throw IllegalArgumentException("Unknown customizationType=$customizationType")
            }
        }

        private fun readFamilyList(
            parser: XmlPullParser,
            fontDir: String,
            out: MutableList<NamedFamilyList>,
            updatableFontMap: Map<String, File>?,
        ) {
            val customizationType =
                requireNotNull(parser.getAttributeValue(null, "customizationType")) {
                    "customizationType must be specified"
                }
            require(customizationType == "new-named-family") {
                "Unknown customizationType=$customizationType"
            }
            val fontFamily =
                FontListParser.readNamedFamilyList(parser, fontDir, updatableFontMap, false)
            if (fontFamily != null) out.add(fontFamily)
        }
    }
}
