// Translated from frameworks/base/graphics/java/android/graphics/FontListParser.java
// (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2014 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.graphics

import android.graphics.fonts.FontCustomizationParser
import android.graphics.fonts.FontStyle
import android.graphics.fonts.FontVariationAxis
import android.os.LocaleList
import android.text.FontConfig
import android.text.FontConfig.NamedFamilyList
import mirror.live.SystemFiles
import java.io.File
import java.io.IOException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive

open class FontListParser {

    // Divergence: Adapt the browser XML parser to the pull operations used by font configuration.
    class XmlPullParser(input: ByteArray) {
        private val events =
            parseFontXml(input.decodeToString())?.let { Json.parseToJsonElement(it).jsonArray }
                ?: throw XmlPullParserException("Malformed font configuration")
        private var index = 0
        private val event: JsonArray
            get() = events[index].jsonArray

        val eventType: Int
            get() = event[0].jsonPrimitive.int

        val name: String?
            get() =
                if (eventType == START_TAG || eventType == END_TAG) event[1].jsonPrimitive.content
                else null

        val text: String?
            get() = if (eventType == TEXT) event[1].jsonPrimitive.content else null

        fun next(): Int {
            if (index < events.lastIndex) index++
            return eventType
        }

        fun nextTag(): Int {
            var type = next()
            while (type == TEXT && text.orEmpty().all { it in " \t\n\r" }) type = next()
            if (type != START_TAG && type != END_TAG) throw XmlPullParserException("Expected a tag")
            return type
        }

        fun getAttributeValue(namespace: String?, name: String): String? {
            if (eventType != START_TAG) return null
            for (attribute in event[3].jsonArray) {
                val values = attribute.jsonArray
                if (
                    values[0].jsonPrimitive.content == name &&
                        (namespace == null ||
                            values[1].jsonPrimitive.contentOrNull.orEmpty() == namespace)
                )
                    return values[2].jsonPrimitive.content
            }
            return null
        }

        fun require(type: Int, namespace: String?, name: String?) {
            if (
                eventType != type ||
                    (name != null && this.name != name) ||
                    (namespace != null &&
                        event.getOrNull(2)?.jsonPrimitive?.contentOrNull.orEmpty() != namespace)
            )
                throw XmlPullParserException(
                    "Expected XML event $type for $name, found $eventType for ${this.name}"
                )
        }

        companion object {
            const val START_DOCUMENT = 0
            const val END_DOCUMENT = 1
            const val START_TAG = 2
            const val END_TAG = 3
            const val TEXT = 4
        }
    }

    class XmlPullParserException(message: String) : Exception(message)

    companion object {
        private const val TAG: String = "FontListParser"

        private const val ATTR_NAME: String = "name"

        private const val ATTR_LANG: String = "lang"

        private const val ATTR_VARIANT: String = "variant"

        private const val ATTR_PRELOAD: String = "preload"

        private const val TAG_FONT: String = "font"

        private const val VARIANT_COMPACT: String = "compact"

        private const val VARIANT_ELEGANT: String = "elegant"

        const val ATTR_SUPPORTED_AXES: String = "supportedAxes"

        const val ATTR_INDEX: String = "index"

        const val ATTR_WEIGHT: String = "weight"

        const val ATTR_POSTSCRIPT_NAME: String = "postScriptName"

        const val ATTR_STYLE: String = "style"

        const val ATTR_FALLBACK_FOR: String = "fallbackFor"

        const val STYLE_ITALIC: String = "italic"

        const val STYLE_NORMAL: String = "normal"

        const val TAG_AXIS: String = "axis"

        const val ATTR_TAG: String = "tag"

        const val ATTR_STYLEVALUE: String = "stylevalue"

        private const val TAG_WGHT: String = "wght"

        private const val TAG_ITAL: String = "ital"

        fun parse(
            fontsXmlPath: String,
            systemFontDir: String,
            oemCustomizationXmlPath: String?,
            productFontDir: String?,
            updatableFontMap: Map<String, File>?,
            lastModifiedDate: Long,
            configVersion: Int,
        ): FontConfig {
            val customization =
                if (oemCustomizationXmlPath != null) {
                    try {
                        val bytes =
                            SystemFiles.read(oemCustomizationXmlPath)
                                ?: throw IOException(oemCustomizationXmlPath)
                        FontCustomizationParser.parse(
                            bytes,
                            checkNotNull(productFontDir),
                            updatableFontMap,
                        )
                    } catch (e: IOException) {
                        // OEM customization may be absent.
                        FontCustomizationParser.Result()
                    }
                } else {
                    FontCustomizationParser.Result()
                }
            val input = SystemFiles.read(fontsXmlPath) ?: throw IOException(fontsXmlPath)
            val parser = XmlPullParser(input)
            parser.nextTag()
            return readFamilies(
                parser,
                systemFontDir,
                customization,
                updatableFontMap,
                lastModifiedDate,
                configVersion,
                false,
            )
        }

        // Divergence: Font XML is read from VirtualFiles or supplied as preloaded bytes.
        fun parse(input: ByteArray): FontConfig {
            val parser = XmlPullParser(input)
            parser.nextTag()
            return readFamilies(
                parser,
                "/system/fonts/",
                FontCustomizationParser.Result(),
                null,
                0,
                0,
                true,
            )
        }

        fun readFamilies(
            parser: XmlPullParser,
            fontDir: String,
            customization: FontCustomizationParser.Result,
            updatableFontMap: Map<String, File>?,
            lastModifiedDate: Long,
            configVersion: Int,
            allowNonExistingFile: Boolean,
        ): FontConfig {
            val families: MutableList<FontConfig.FontFamily> = ArrayList()
            val resultNamedFamilies: MutableList<FontConfig.NamedFamilyList> = ArrayList()
            val aliases: MutableList<FontConfig.Alias> = ArrayList(customization.additionalAliases)

            val oemNamedFamilies = customization.additionalNamedFamilies

            var firstFamily = true
            parser.require(XmlPullParser.START_TAG, null, "familyset")
            while (keepReading(parser)) {
                if (parser.eventType != XmlPullParser.START_TAG) continue
                val tag = parser.name
                if (tag == "family") {
                    val name = parser.getAttributeValue(null, "name")
                    if (name == null) {
                        val family =
                            readFamily(parser, fontDir, updatableFontMap, allowNonExistingFile)
                        if (family == null) {
                            continue
                        }
                        families.add(family)
                    } else {
                        val namedFamilyList =
                            readNamedFamily(parser, fontDir, updatableFontMap, allowNonExistingFile)
                        if (namedFamilyList == null) {
                            continue
                        }
                        if (!oemNamedFamilies.containsKey(name)) {
                            // The OEM customization overrides system named family. Skip if OEM
                            // customization XML defines the same named family.
                            resultNamedFamilies.add(namedFamilyList)
                        }
                        if (firstFamily) {
                            // The first font family is used as a fallback family as well.
                            families.addAll(namedFamilyList.families)
                        }
                    }
                    firstFamily = false
                } else if (tag == "family-list") {
                    val namedFamilyList =
                        readNamedFamilyList(parser, fontDir, updatableFontMap, allowNonExistingFile)
                    if (namedFamilyList == null) {
                        continue
                    }
                    if (!oemNamedFamilies.containsKey(namedFamilyList.name)) {
                        // The OEM customization overrides system named family. Skip if OEM
                        // customization XML defines the same named family.
                        resultNamedFamilies.add(namedFamilyList)
                    }
                    if (firstFamily) {
                        // The first font family is used as a fallback family as well.
                        families.addAll(namedFamilyList.families)
                    }
                    firstFamily = false
                } else if (tag == "alias") {
                    aliases.add(readAlias(parser))
                } else {
                    skip(parser)
                }
            }

            resultNamedFamilies.addAll(oemNamedFamilies.values)

            // Filters aliases that point to non-existing families.
            val namedFamilies = linkedSetOf<String>()
            for (i in 0 until resultNamedFamilies.size) {
                val name = resultNamedFamilies[i].name
                if (name != null) {
                    namedFamilies.add(name)
                }
            }
            val filtered: MutableList<FontConfig.Alias> = ArrayList()
            for (i in 0 until aliases.size) {
                val alias = aliases[i]
                if (namedFamilies.contains(alias.original)) {
                    filtered.add(alias)
                }
            }

            return FontConfig(
                families,
                filtered,
                resultNamedFamilies,
                customization.localeFamilyCustomizations,
                lastModifiedDate,
                configVersion,
            )
        }

        fun readFamily(
            parser: XmlPullParser,
            fontDir: String,
            updatableFontMap: Map<String, File>?,
            allowNonExistingFile: Boolean,
        ): FontConfig.FontFamily? {
            val lang = parser.getAttributeValue("", "lang")
            val variant = parser.getAttributeValue(null, "variant")
            val ignore = parser.getAttributeValue(null, "ignore")
            val preload = parser.getAttributeValue(null, ATTR_PRELOAD)
            val fonts: MutableList<FontConfig.Font> = ArrayList()
            while (keepReading(parser)) {
                if (parser.eventType != XmlPullParser.START_TAG) continue
                val tag = parser.name
                if (tag == TAG_FONT) {
                    val font = readFont(parser, fontDir, updatableFontMap, allowNonExistingFile)
                    if (font != null) {
                        fonts.add(font)
                    }
                } else {
                    skip(parser)
                }
            }
            var intVariant = FontConfig.FontFamily.VARIANT_DEFAULT
            if (variant != null) {
                if (variant == VARIANT_COMPACT) {
                    intVariant = FontConfig.FontFamily.VARIANT_COMPACT
                } else if (variant == VARIANT_ELEGANT) {
                    intVariant = FontConfig.FontFamily.VARIANT_ELEGANT
                }
            }

            var intPreload = FontConfig.FontFamily.PRELOAD_STRATEGY_LOCALE
            if (preload != null) {
                if (preload == "always") {
                    intPreload = FontConfig.FontFamily.PRELOAD_STRATEGY_ALWAYS
                } else if (preload == "none") {
                    intPreload = FontConfig.FontFamily.PRELOAD_STRATEGY_NONE
                } else if (preload == "locale") {
                    intPreload = FontConfig.FontFamily.PRELOAD_STRATEGY_LOCALE
                }
            }

            val skip = (ignore != null && (ignore == "true" || ignore == "1"))
            if (skip || fonts.isEmpty()) {
                return null
            }
            return FontConfig.FontFamily(
                fonts,
                LocaleList.forLanguageTags(lang),
                intVariant,
                -1,
                false,
                intPreload,
            )
        }

        fun readNamedFamily(
            parser: XmlPullParser,
            fontDir: String,
            updatableFontMap: Map<String, File>?,
            allowNonExistingFile: Boolean,
        ): FontConfig.NamedFamilyList? {
            val name = parser.getAttributeValue(null, "name")
            val fallback = parser.getAttributeValue(null, "fallback")
            throwIfAttributeExists("lang", parser)
            throwIfAttributeExists("variant", parser)
            throwIfAttributeExists("ignore", parser)

            val family = readFamily(parser, fontDir, updatableFontMap, allowNonExistingFile)
            if (family == null) {
                return null
            }
            return NamedFamilyList(listOf(family), name, fallback)
        }

        fun readNamedFamilyList(
            parser: XmlPullParser,
            fontDir: String,
            updatableFontMap: Map<String, File>?,
            allowNonExistingFile: Boolean,
        ): FontConfig.NamedFamilyList? {
            val name = parser.getAttributeValue(null, "name")
            val fallback = parser.getAttributeValue(null, "fallback")
            val familyList: MutableList<FontConfig.FontFamily> = ArrayList()
            while (keepReading(parser)) {
                if (parser.eventType != XmlPullParser.START_TAG) continue
                val tag = parser.name
                if (tag == "family") {
                    throwIfAttributeExists("name", parser)
                    throwIfAttributeExists("lang", parser)
                    throwIfAttributeExists("variant", parser)
                    throwIfAttributeExists("ignore", parser)

                    val family = readFamily(parser, fontDir, updatableFontMap, allowNonExistingFile)
                    if (family != null) {
                        familyList.add(family)
                    }
                } else {
                    skip(parser)
                }
            }

            if (familyList.isEmpty()) {
                return null
            }
            return FontConfig.NamedFamilyList(familyList, name, fallback)
        }

        fun readAlias(parser: XmlPullParser): FontConfig.Alias {
            val name = parser.getAttributeValue(null, "name")
            val toName = parser.getAttributeValue(null, "to")
            val weightStr = parser.getAttributeValue(null, "weight")
            var weight: Int
            if (weightStr == null) {
                weight = FontStyle.FONT_WEIGHT_NORMAL
            } else {
                weight = weightStr.toInt()
            }
            skip(parser) // alias tag is empty, ignore any contents and consume end tag
            return FontConfig.Alias(requireNotNull(name), requireNotNull(toName), weight)
        }

        fun skip(parser: XmlPullParser) {
            var depth = 1
            while (depth > 0) {
                when (parser.next()) {
                    XmlPullParser.START_TAG -> depth++
                    XmlPullParser.END_TAG -> depth--
                    XmlPullParser.END_DOCUMENT ->
                        throw XmlPullParserException("Unexpected end of font configuration")
                }
            }
        }

        private fun keepReading(parser: XmlPullParser): Boolean {
            val next = parser.next()
            return next != XmlPullParser.END_TAG && next != XmlPullParser.END_DOCUMENT
        }

        private fun throwIfAttributeExists(attrName: String, parser: XmlPullParser) {
            if (parser.getAttributeValue(null, attrName) != null) {
                throw IllegalArgumentException(
                    attrName +
                        " cannot be used in FontFamily inside " +
                        " family or family-list with name attribute."
                )
            }
        }

        private fun readFont(
            parser: XmlPullParser,
            fontDir: String,
            updatableFontMap: Map<String, File>?,
            allowNonExistingFile: Boolean,
        ): FontConfig.Font? {

            val indexStr = parser.getAttributeValue(null, ATTR_INDEX)
            val index = (if (indexStr == null) 0 else indexStr.toInt())
            val axes: MutableList<FontVariationAxis> = ArrayList()
            val weightStr = parser.getAttributeValue(null, ATTR_WEIGHT)
            val weight =
                (if (weightStr == null) FontStyle.FONT_WEIGHT_NORMAL else weightStr.toInt())
            val isItalic = STYLE_ITALIC == parser.getAttributeValue(null, ATTR_STYLE)
            val fallbackFor = parser.getAttributeValue(null, ATTR_FALLBACK_FOR)
            var postScriptName = parser.getAttributeValue(null, ATTR_POSTSCRIPT_NAME)
            val supportedAxes = parser.getAttributeValue(null, ATTR_SUPPORTED_AXES)
            val filename = StringBuilder()
            while (keepReading(parser)) {
                if (parser.eventType == XmlPullParser.TEXT) {
                    filename.append(parser.text)
                }
                if (parser.eventType != XmlPullParser.START_TAG) continue
                val tag = parser.name
                if (tag == TAG_AXIS) {
                    axes.add(readAxis(parser))
                } else {
                    skip(parser)
                }
            }
            val sanitizedName = filename.toString().trim { it in " \n\r\t" }

            var varTypeAxes = 0
            if (supportedAxes != null) {
                for (tag in supportedAxes.split(",")) {
                    val strippedTag = tag.trim()
                    if (strippedTag == TAG_WGHT) {
                        varTypeAxes = varTypeAxes or FontConfig.Font.VAR_TYPE_AXES_WGHT
                    } else if (strippedTag == TAG_ITAL) {
                        varTypeAxes = varTypeAxes or FontConfig.Font.VAR_TYPE_AXES_ITAL
                    }
                }
            }

            if (postScriptName == null) {
                // If post script name was not provided, assume the file name is same to PostScript
                // name.
                postScriptName = sanitizedName.substring(0, sanitizedName.length - 4)
            }

            val updatedName = findUpdatedFontFile(postScriptName, updatableFontMap)
            val filePath: String
            val originalPath: String?
            if (updatedName != null) {
                filePath = updatedName
                originalPath = fontDir + sanitizedName
            } else {
                filePath = fontDir + sanitizedName
                originalPath = null
            }

            val varSettings: String
            if (axes.isEmpty()) {
                varSettings = ""
            } else {
                varSettings = FontVariationAxis.toFontVariationSettings(axes)
            }

            val `file` = File(filePath)

            if (!(allowNonExistingFile || SystemFiles.exists(`file`.path))) {
                return null
            }

            return FontConfig.Font(
                `file`,
                (if (originalPath == null) null else File(originalPath)),
                postScriptName,
                FontStyle(
                    weight,
                    (if (isItalic) FontStyle.FONT_SLANT_ITALIC else FontStyle.FONT_SLANT_UPRIGHT),
                ),
                index,
                varSettings,
                fallbackFor,
                varTypeAxes,
            )
        }

        private fun findUpdatedFontFile(
            psName: String,
            updatableFontMap: Map<String, File>?,
        ): String? {
            if (updatableFontMap != null) {
                val updatedFile = updatableFontMap[psName]
                if (updatedFile != null) {
                    return updatedFile.path
                }
            }
            return null
        }

        private fun readAxis(parser: XmlPullParser): FontVariationAxis {
            val tagStr = parser.getAttributeValue(null, ATTR_TAG)
            val styleValueStr = parser.getAttributeValue(null, ATTR_STYLEVALUE)
            skip(parser) // axis tag is empty, ignore any contents and consume end tag
            return FontVariationAxis(
                requireNotNull(tagStr),
                requireNotNull(styleValueStr).toFloat(),
            )
        }
    }
}

// Each event contains its type, name or text, namespace, and (for start tags) attributes.
@JsFun(
    """(xml) => {
    const doc = new DOMParser().parseFromString(xml, "application/xml");
    if (doc.getElementsByTagName("parsererror").length) return null;
    const events = [[0]];
    function append(node) {
        if (node.nodeType === 1) {
            events.push([2, node.localName, node.namespaceURI,
                Array.from(node.attributes, attr => [attr.localName, attr.namespaceURI, attr.value])]);
            for (const child of node.childNodes) append(child);
            events.push([3, node.localName, node.namespaceURI]);
        } else if (node.nodeType === 3 || node.nodeType === 4) {
            events.push([4, node.nodeValue]);
        }
    }
    for (const child of doc.childNodes) append(child);
    events.push([1]);
    return JSON.stringify(events);
}"""
)
private external fun parseFontXml(xml: String): String?
