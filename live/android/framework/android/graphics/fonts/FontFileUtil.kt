// Translated from frameworks/base/graphics/java/android/graphics/fonts/FontFileUtil.java
// (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright 2018 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.graphics.fonts

import android.graphics.natives.FontFileUtilNatives
import java.nio.ByteBuffer
import java.nio.ByteOrder

open class FontFileUtil {
    private constructor()

    companion object {
        private fun nGetFontRevision(buffer: ByteBuffer, index: Int): Long =
            FontFileUtilNatives.nGetFontRevision(buffer, index)

        private fun nGetFontPostScriptName(buffer: ByteBuffer, index: Int): String? =
            FontFileUtilNatives.nGetFontPostScriptName(buffer, index)

        private fun nIsPostScriptType1Font(buffer: ByteBuffer, index: Int): Int =
            FontFileUtilNatives.nIsPostScriptType1Font(buffer, index)

        fun unpackWeight(packed: Int): Int = packed and 0xFFFF

        fun unpackItalic(packed: Int): Boolean = (packed and 0x10000) != 0

        fun isSuccess(packed: Int): Boolean = packed != ANALYZE_ERROR

        private const val SFNT_VERSION_1: Int = 65536

        private const val SFNT_VERSION_OTTO: Int = 1330926671

        private const val TTC_TAG: Int = 1953784678

        private const val OS2_TABLE_TAG: Int = 1330851634

        private const val FVAR_TABLE_TAG: Int = 1719034226

        private const val ANALYZE_ERROR: Int = -1

        private fun pack(weight: Int, italic: Boolean): Int = weight or if (italic) 0x10000 else 0

        private fun getUInt16(buffer: ByteBuffer, offset: Int): Int =
            buffer.getShort(offset).toInt() and 0xFFFF

        fun analyzeStyle(
            buffer: ByteBuffer,
            ttcIndex: Int,
            varSettings: Array<FontVariationAxis>?,
        ): Int {
            var weight = -1
            var italic = -1
            if (varSettings != null) {
                for (axis in varSettings) {
                    if ("wght" == axis.tag) {
                        weight = axis.styleValue.toInt()
                    } else if ("ital" == axis.tag) {
                        italic = (if ((axis.styleValue == 1.0f)) 1 else 0)
                    }
                }
            }

            if (weight != -1 && italic != -1) {
                // Both weight/italic style are specified by variation settings.
                // No need to look into OS/2 table.
                // TODO: Good to look HVAR table to check if this font supports wght/ital axes.
                return pack(weight, italic == 1)
            }

            val originalOrder = buffer.order()
            buffer.order(ByteOrder.BIG_ENDIAN)
            try {
                var fontFileOffset = 0
                val magicNumber = buffer.getInt(0)
                if (magicNumber == TTC_TAG) {
                    // TTC file.
                    if (ttcIndex >= buffer.getInt(8 /* offset to number of fonts in TTC */)) {
                        return ANALYZE_ERROR
                    }
                    fontFileOffset =
                        buffer.getInt(
                            12 /* offset to array of offsets of font files */ + 4 * ttcIndex
                        )
                }
                val sfntVersion = buffer.getInt(fontFileOffset)

                if (sfntVersion != SFNT_VERSION_1 && sfntVersion != SFNT_VERSION_OTTO) {
                    return ANALYZE_ERROR
                }

                val numTables = buffer.getShort(fontFileOffset + 4 /* offset to number of tables */)
                var os2TableOffset = -1
                for (i in 0 until numTables) {
                    val tableOffset = fontFileOffset + 12 /* size of offset table */ + i * 16
                    if (buffer.getInt(tableOffset) == OS2_TABLE_TAG) {
                        os2TableOffset = buffer.getInt(tableOffset + 8 /* offset to the table */)
                        break
                    }
                }

                if (os2TableOffset == -1) {
                    // Couldn't find OS/2 table. use regular style
                    return pack(400, false)
                }

                val weightFromOS2 =
                    buffer.getShort(os2TableOffset + 4 /* offset to weight class */).toInt()
                val italicFromOS2 =
                    (buffer.getShort(os2TableOffset + 62 /* offset to fsSelection */).toInt() and
                        1) != 0
                return pack(
                    (if (weight == -1) weightFromOS2 else weight),
                    (if (italic == -1) italicFromOS2 else italic == 1),
                )
            } finally {
                buffer.order(originalOrder)
            }
        }

        fun getRevision(buffer: ByteBuffer, index: Int): Long = nGetFontRevision(buffer, index)

        fun getPostScriptName(buffer: ByteBuffer, index: Int): String? =
            nGetFontPostScriptName(buffer, index)

        fun isPostScriptType1Font(buffer: ByteBuffer, index: Int): Int =
            nIsPostScriptType1Font(buffer, index)

        fun isCollectionFont(buffer: ByteBuffer): Int {
            val copied = buffer.slice()
            copied.order(ByteOrder.BIG_ENDIAN)
            val magicNumber = copied.getInt(0)
            if (magicNumber == TTC_TAG) {
                return 1
            } else if (magicNumber == SFNT_VERSION_1 || magicNumber == SFNT_VERSION_OTTO) {
                return 0
            } else {
                return -1
            }
        }

        fun getSupportedAxes(buffer: ByteBuffer, index: Int): Set<Int> {
            val originalOrder = buffer.order()
            buffer.order(ByteOrder.BIG_ENDIAN)
            try {
                var fontFileOffset = 0
                val magicNumber = buffer.getInt(0)
                if (magicNumber == TTC_TAG) {
                    // TTC file.
                    if (index >= buffer.getInt(8 /* offset to number of fonts in TTC */)) {
                        return emptySet()
                    }
                    fontFileOffset =
                        buffer.getInt(12 /* offset to array of offsets of font files */ + 4 * index)
                }
                val sfntVersion = buffer.getInt(fontFileOffset)

                if (sfntVersion != SFNT_VERSION_1 && sfntVersion != SFNT_VERSION_OTTO) {
                    return emptySet()
                }

                val numTables = buffer.getShort(fontFileOffset + 4 /* offset to number of tables */)
                var fvarTableOffset = -1
                for (i in 0 until numTables) {
                    val tableOffset = fontFileOffset + 12 /* size of offset table */ + i * 16
                    if (buffer.getInt(tableOffset) == FVAR_TABLE_TAG) {
                        fvarTableOffset = buffer.getInt(tableOffset + 8 /* offset to the table */)
                        break
                    }
                }

                if (fvarTableOffset == -1) {
                    // Couldn't find OS/2 table. use regular style
                    return emptySet()
                }

                if (
                    buffer.getShort(fvarTableOffset).toInt() != 1 ||
                        buffer.getShort(fvarTableOffset + 2).toInt() != 0
                ) {
                    return emptySet()
                }

                val axesArrayOffset = getUInt16(buffer, fvarTableOffset + 4)
                val axisCount = getUInt16(buffer, fvarTableOffset + 8)
                val axisSize = getUInt16(buffer, fvarTableOffset + 10)

                val axes = linkedSetOf<Int>()
                for (i in 0 until axisCount) {
                    axes.add(buffer.getInt(fvarTableOffset + axesArrayOffset + axisSize * i))
                }

                return axes
            } finally {
                buffer.order(originalOrder)
            }
        }
    }
}
