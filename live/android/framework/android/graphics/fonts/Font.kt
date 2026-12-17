// Translated from frameworks/base/graphics/java/android/graphics/fonts/Font.java
// (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2018 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.graphics.fonts

import libcore.util.NativeAllocationRegistry
import android.content.res.Resources
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.natives.FontBuilderNatives
import android.graphics.natives.FontNatives
import android.os.LocaleList
import android.os.VirtualFiles
import com.android.internal.util.Preconditions
import mirror.live.AppResources
import mirror.live.SystemFiles
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder

class Font {
    class Builder {
        private var mBuffer: ByteBuffer? = null

        private var mFile: File? = null

        private var mFont: Font? = null

        private var mLocaleList: String = ""

        private var mWeight: Int = NOT_SPECIFIED

        private var mItalic: Int = NOT_SPECIFIED

        private var mTtcIndex: Int = 0

        private var mAxes: Array<FontVariationAxis>? = null

        private var mException: IOException? = null

        constructor(buffer: ByteBuffer) {
            require(buffer.isDirect) {
                "Only direct buffer can be used as the source of font data."
            }
            mBuffer = buffer
        }

        constructor(buffer: ByteBuffer, path: File, localeList: String) : this(buffer) {
            mFile = path
            mLocaleList = localeList
        }

        constructor(path: File, localeList: String) : this(path) {
            mLocaleList = localeList
        }

        constructor(path: File) {
            // Divergence: VirtualFiles supplies synchronous access to preloaded files.
            try {
                mBuffer = readBuffer(path.path)
            } catch (e: IOException) {
                mException = e
            }
            mFile = path
        }

        constructor(res: Resources, resId: Int) {
            // Divergence: AppResources supplies the preview's preloaded resource bytes.
            val path = AppResources.fonts[resId]
            if (path == null || path.endsWith(".xml", ignoreCase = true)) {
                mException = IOException("$resId must be a font file.")
                return
            }
            mBuffer = AppResources.fontData(path).toFontBuffer()
        }

        constructor(font: Font) {
            mFont = font
            // Copy all parameters as the defaults.
            mBuffer = font.buffer
            mWeight = font.style.weight
            mItalic = font.style.slant
            mAxes = font.axes
            mFile = font.file
            mTtcIndex = font.ttcIndex
        }

        fun setWeight(weight: Int): Builder {
            Preconditions.checkArgument(
                FontStyle.FONT_WEIGHT_MIN <= weight && weight <= FontStyle.FONT_WEIGHT_MAX
            )
            mWeight = weight
            return this
        }

        fun setSlant(slant: Int): Builder {
            mItalic = (if (slant == FontStyle.FONT_SLANT_UPRIGHT) STYLE_NORMAL else STYLE_ITALIC)
            return this
        }

        fun setTtcIndex(ttcIndex: Int): Builder {
            mTtcIndex = ttcIndex
            return this
        }

        fun setFontVariationSettings(variationSettings: String?): Builder {
            mAxes = FontVariationAxis.fromFontVariationSettings(variationSettings)
            return this
        }

        fun setFontVariationSettings(axes: Array<FontVariationAxis>?): Builder {
            mAxes = (if (axes == null) null else axes.copyOf())
            return this
        }

        fun build(): Font {
            mException?.let { throw IOException("Failed to read font contents: ${it.message}") }
            val buffer = checkNotNull(mBuffer)
            if (mWeight == NOT_SPECIFIED || mItalic == NOT_SPECIFIED) {
                val packed = FontFileUtil.analyzeStyle(buffer, mTtcIndex, mAxes)
                if (FontFileUtil.isSuccess(packed)) {
                    if (mWeight == NOT_SPECIFIED) mWeight = FontFileUtil.unpackWeight(packed)
                    if (mItalic == NOT_SPECIFIED) {
                        mItalic =
                            if (FontFileUtil.unpackItalic(packed)) STYLE_ITALIC else STYLE_NORMAL
                    }
                } else {
                    mWeight = 400
                    mItalic = STYLE_NORMAL
                }
            }
            mWeight = maxOf(FontStyle.FONT_WEIGHT_MIN, minOf(FontStyle.FONT_WEIGHT_MAX, mWeight))
            val italic = mItalic == STYLE_ITALIC
            val builderPtr = nInitBuilder()
            for (axis in mAxes.orEmpty()) {
                nAddAxis(builderPtr, axis.openTypeTagValue, axis.styleValue)
            }
            val readonlyBuffer = buffer.asReadOnlyBuffer()
            val filePath = mFile?.path.orEmpty()
            val font = mFont
            val ptr =
                if (font == null) {
                    nBuild(
                        builderPtr,
                        readonlyBuffer,
                        filePath,
                        mLocaleList,
                        mWeight,
                        italic,
                        mTtcIndex,
                    )
                } else {
                    nClone(font.nativePtr, builderPtr, mWeight, italic, mTtcIndex)
                }
            return Font(ptr)
        }

        companion object {
            private fun nInitBuilder(): Long = FontBuilderNatives.nInitBuilder()

            private fun nAddAxis(builderPtr: Long, tag: Int, value: Float) =
                FontBuilderNatives.nAddAxis(builderPtr, tag, value)

            private fun nBuild(
                builderPtr: Long,
                buffer: ByteBuffer,
                filePath: String?,
                localeList: String?,
                weight: Int,
                italic: Boolean,
                ttcIndex: Int,
            ): Long =
                FontBuilderNatives.nBuild(
                    builderPtr,
                    buffer,
                    filePath,
                    localeList,
                    weight,
                    italic,
                    ttcIndex,
                )

            private fun nClone(
                fontPtr: Long,
                builderPtr: Long,
                weight: Int,
                italic: Boolean,
                ttcIndex: Int,
            ): Long = FontBuilderNatives.nClone(fontPtr, builderPtr, weight, italic, ttcIndex)
        }
    }

    private val mNativePtr: Long

    // Not ported: locking and native allocation registries require Android runtime services.
    private var mBuffer: ByteBuffer? = null

    private var mIsFileInitialized: Boolean = false

    private var mFile: File? = null

    private var mFontStyle: FontStyle? = null

    private var mAxes: Array<FontVariationAxis>? = null

    private var mLocaleList: LocaleList? = null

    constructor(nativePtr: Long) {
        mNativePtr = nativePtr
        NativeAllocationRegistry.register(this, nativePtr, nGetReleaseNativeFont())
    }

    val buffer: ByteBuffer
        get() {
            // Not ported: Android registers a separate native FontWrapper to keep the buffer alive.
            return mBuffer ?: nNewByteBuffer(mNativePtr).asReadOnlyBuffer().also { mBuffer = it }
        }

    val `file`: File?
        get() {
            if (!mIsFileInitialized) {
                val path = nGetFontPath(mNativePtr)
                if (!path.isNullOrEmpty()) mFile = File(path)
                mIsFileInitialized = true
            }
            return mFile
        }

    val style: FontStyle
        get() {
            mFontStyle?.let {
                return it
            }
            val packedStyle = nGetPackedStyle(mNativePtr)
            val slant =
                if (FontFileUtil.unpackItalic(packedStyle)) {
                    FontStyle.FONT_SLANT_ITALIC
                } else {
                    FontStyle.FONT_SLANT_UPRIGHT
                }
            return FontStyle(FontFileUtil.unpackWeight(packedStyle), slant).also { mFontStyle = it }
        }

    val ttcIndex: Int
        get() = nGetIndex(mNativePtr)

    val axes: Array<FontVariationAxis>?
        get() {
            mAxes?.let {
                return it
            }
            val axisCount = nGetAxisCount(mNativePtr)
            val charBuffer = CharArray(4)
            return Array(axisCount) { i ->
                    val packedAxis = nGetAxisInfo(mNativePtr, i)
                    val value = Float.fromBits(packedAxis.toInt())
                    charBuffer[0] = (packedAxis ushr 56).toInt().toChar()
                    charBuffer[1] = ((packedAxis ushr 48) and 0xff).toInt().toChar()
                    charBuffer[2] = ((packedAxis ushr 40) and 0xff).toInt().toChar()
                    charBuffer[3] = ((packedAxis ushr 32) and 0xff).toInt().toChar()
                    FontVariationAxis(charBuffer.concatToString(), value)
                }
                .also { mAxes = it }
        }

    val localeList: LocaleList
        get() {
            mLocaleList?.let {
                return it
            }
            val langTags = nGetLocaleList(mNativePtr)
            return LocaleList.forLanguageTags(langTags).also { mLocaleList = it }
        }

    fun getGlyphBounds(glyphId: Int, paint: Paint, outBoundingBox: RectF?): Float =
        nGetGlyphBounds(mNativePtr, glyphId, paint.nativeInstance, outBoundingBox)

    fun getMetrics(paint: Paint, outMetrics: Paint.FontMetrics?) {
        nGetFontMetrics(mNativePtr, paint.nativeInstance, outMetrics)
    }

    val nativePtr: Long
        get() = mNativePtr

    val sourceIdentifier: Int
        get() = nGetSourceId(mNativePtr)

    private fun isSameSource(other: Font): Boolean {
        val myBuffer = buffer
        val otherBuffer = other.buffer

        // Shortcut for the same instance.
        if (myBuffer === otherBuffer) {
            return true
        }

        // Shortcut for different font buffer check by comparing size.
        if (myBuffer.capacity() != otherBuffer.capacity()) {
            return false
        }

        // ByteBuffer#equals compares all bytes which is not performant for e.g. HashMap. Since
        // underlying native font object holds buffer address, check if this buffer points exactly
        // the same address as a shortcut of equality. For being compatible with of API30 or before,
        // check buffer position even if the buffer points the same address.
        if (
            sourceIdentifier == other.sourceIdentifier &&
                myBuffer.position() == otherBuffer.position()
        ) {
            return true
        }

        // Unfortunately, need to compare bytes one-by-one since the buffer may be different font
        // file but has the same file size, or two font has same content but they are allocated
        // differently. For being compatible with API30 ore before, compare with ByteBuffer#equals.
        return myBuffer == otherBuffer
    }

    fun paramEquals(f: Font): Boolean {
        return f.style == style &&
            f.ttcIndex == ttcIndex &&
            f.axes.contentEquals(axes) &&
            f.localeList == localeList &&
            `file` == f.`file`
    }

    override fun equals(other: Any?): Boolean {
        if (other === this) {
            return true
        }
        if (!(other is Font)) {
            return false
        }

        val f = (other as Font)

        // The underlying minikin::Font object is the source of the truth of font information. Thus,
        // Pointer equality is the object equality.
        if (nGetMinikinFontPtr(mNativePtr) == nGetMinikinFontPtr(f.mNativePtr)) {
            return true
        }

        if (!paramEquals(f)) {
            return false
        }

        return isSameSource(f)
    }

    override fun hashCode(): Int {
        return arrayOf(
                style,
                ttcIndex,
                axes.contentHashCode(),
                // Use Buffer size instead of ByteBuffer#hashCode since ByteBuffer#hashCode traverse
                // data which is not performant e.g. for HashMap. The hash collision are less likely
                // happens because it is unlikely happens the different font files has exactly the
                // same size.
                localeList,
            )
            .contentHashCode()
    }

    override fun toString(): String {
        return "Font {" +
            "path=" +
            `file` +
            ", style=" +
            style +
            ", ttcIndex=" +
            ttcIndex +
            ", axes=" +
            FontVariationAxis.toFontVariationSettings(axes) +
            ", localeList=" +
            localeList +
            ", buffer=" +
            buffer +
            "}"
    }

    companion object {
        private fun nGetMinikinFontPtr(font: Long): Long = FontNatives.nGetMinikinFontPtr(font)

        private fun nCloneFont(font: Long): Long = FontNatives.nCloneFont(font)

        private fun nNewByteBuffer(font: Long): ByteBuffer = FontNatives.nNewByteBuffer(font)

        private fun nGetBufferAddress(font: Long): Long = FontNatives.nGetBufferAddress(font)

        private fun nGetSourceId(font: Long): Int = FontNatives.nGetSourceId(font)

        private fun nGetReleaseNativeFont(): Long = FontNatives.nGetReleaseNativeFont()

        private fun nGetGlyphBounds(font: Long, glyphId: Int, paint: Long, rect: RectF?): Float =
            FontNatives.nGetGlyphBounds(font, glyphId, paint, rect)

        private fun nGetFontMetrics(font: Long, paint: Long, metrics: Paint.FontMetrics?): Float =
            FontNatives.nGetFontMetrics(font, paint, metrics)

        private fun nGetFontPath(fontPtr: Long): String? = FontNatives.nGetFontPath(fontPtr)

        private fun nGetLocaleList(familyPtr: Long): String = FontNatives.nGetLocaleList(familyPtr)

        private fun nGetPackedStyle(fontPtr: Long): Int = FontNatives.nGetPackedStyle(fontPtr)

        private fun nGetIndex(fontPtr: Long): Int = FontNatives.nGetIndex(fontPtr)

        private fun nGetAxisCount(fontPtr: Long): Int = FontNatives.nGetAxisCount(fontPtr)

        private fun nGetAxisInfo(fontPtr: Long, i: Int): Long = FontNatives.nGetAxisInfo(fontPtr, i)

        private fun nGetAvailableFontSet(): LongArray = FontNatives.nGetAvailableFontSet()

        private const val TAG: String = "Font"

        private const val NOT_SPECIFIED: Int = -1

        private const val STYLE_ITALIC: Int = 1

        private const val STYLE_NORMAL: Int = 0

        val availableFonts: Set<Font>
            get() {
                // The native set is already unique. Avoid hashing or comparing the font contents.
                val fonts = nGetAvailableFontSet().map(::Font)
                return object : AbstractSet<Font>() {
                    override val size: Int
                        get() = fonts.size

                    override fun iterator(): Iterator<Font> = fonts.iterator()

                    override fun contains(element: Font): Boolean = fonts.any { it === element }
                }
            }

        internal fun readBuffer(path: String): ByteBuffer =
            ((VirtualFiles.read(path) ?: SystemFiles.read(path))
                    ?: throw IOException("Font file not found: $path"))
                .toFontBuffer()

        private fun ByteArray.toFontBuffer(): ByteBuffer =
            ByteBuffer.allocateDirect(size).order(ByteOrder.nativeOrder()).put(this).rewind()
    }
}
