// Translated from frameworks/base/graphics/java/android/graphics/fonts/FontVariationAxis.java
// (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2017 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.graphics.fonts

class FontVariationAxis {
    private val mTag: Int

    private val mTagString: String

    private val mStyleValue: Float

    constructor(tagString: String, styleValue: Float) {
        require(isValidTag(tagString)) { "Illegal tag pattern: $tagString" }
        mTag = makeTag(tagString)
        mTagString = tagString
        mStyleValue = styleValue
    }

    val openTypeTagValue: Int
        get() = mTag

    val tag: String
        get() = mTagString

    val styleValue: Float
        get() = mStyleValue

    override fun toString(): String = "'" + mTagString + "' " + mStyleValue.toString()

    override fun equals(other: Any?): Boolean {
        if (other === this) {
            return true
        }
        if (other == null || !(other is FontVariationAxis)) {
            return false
        }
        val axis = (other as FontVariationAxis)
        return axis.mTag == mTag && axis.mStyleValue == mStyleValue
    }

    override fun hashCode(): Int = arrayOf(mTag, mStyleValue).contentHashCode()

    companion object {
        private val TAG_PATTERN = Regex("[ -~]{4}")

        private fun isValidTag(tagString: String): Boolean = TAG_PATTERN.matches(tagString)

        fun makeTag(tagString: String): Int =
            (tagString[0].code shl 24) or
                (tagString[1].code shl 16) or
                (tagString[2].code shl 8) or
                tagString[3].code

        fun fromFontVariationSettings(settings: String?): Array<FontVariationAxis>? {
            val result = fromFontVariationSettingsForList(settings)
            if (result.isEmpty()) {
                return null
            }
            return result.toTypedArray()
        }

        fun fromFontVariationSettingsForList(settings: String?): List<FontVariationAxis> {
            val axisList = ArrayList<FontVariationAxis>()
            if (settings.isNullOrEmpty()) return axisList
            val length = settings.length
            var i = 0
            while (i < length) {
                val c = settings[i]
                if (c.isWhitespace() && c !in "\u00a0\u2007\u202f") {
                    i++
                    continue
                }
                if ((c != '\'' && c != '"') || length < i + 6 || settings[i + 5] != c) {
                    throw IllegalArgumentException(
                        "Tag should be wrapped with double or single quote: $settings"
                    )
                }
                val tagString = settings.substring(i + 1, i + 5)
                i += 6 // Move to end of tag.
                var endOfValueString = settings.indexOf(',', i)
                if (endOfValueString == -1) endOfValueString = length
                val value =
                    try {
                        settings.substring(i, endOfValueString).trim { it <= ' ' }.toFloat()
                    } catch (e: NumberFormatException) {
                        throw IllegalArgumentException("Failed to parse float string: ${e.message}")
                    }
                axisList.add(FontVariationAxis(tagString, value))
                i = endOfValueString + 1
            }
            return axisList
        }

        fun toFontVariationSettings(axes: Array<FontVariationAxis>?): String {
            if (axes == null) {
                return ""
            }
            return axes.joinToString(",")
        }

        fun toFontVariationSettings(axes: List<FontVariationAxis>?): String {
            if (axes == null) {
                return ""
            }
            return axes.joinToString(",")
        }
    }
}
