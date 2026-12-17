// Translated from frameworks/base/graphics/java/android/graphics/Typeface.java (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2006 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.graphics

import libcore.util.NativeAllocationRegistry
import android.graphics.fonts.Font
import android.graphics.fonts.FontFamily
import android.graphics.fonts.FontStyle
import android.graphics.fonts.FontVariationAxis
import android.graphics.fonts.SystemFonts
import android.graphics.natives.TypefaceNatives
import android.os.LocaleList
import android.text.FontConfig
import android.util.Log
import android.util.LongSparseArray
import android.util.LruCache
import android.util.SparseArray
import com.android.internal.util.Preconditions
import mirror.live.SystemFiles
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer

open class Typeface {
    // Not ported: SharedMemory, font providers, and AssetManager require Android runtime services.

    class FrozenTextFlags {
        private constructor()

        companion object {
            // Divergence: defaultFontCustomization is absent in the pinned runtime.
            private val DEFAULT_FONT_CUSTOMIZATION: Boolean = false

            fun defaultFontCustomization(): Boolean = DEFAULT_FONT_CUSTOMIZATION
        }
    }

    private var releaseNative: (() -> Unit)? = null

    val native_instance: Long

    open val nativeInstance: Long
        get() {
            if (native_instance != 0L) return native_instance
            return checkNotNull(mPendingTypeface) { "The Typeface is not fully initialized." }
                .nativeInstance
        }

    private var mPendingTypeface: Typeface? = null

    private fun completeTypefaceInitialization(initializedTypeface: Typeface) {
        check(native_instance == 0L) { "Do not call this method other than placeholder Typeface." }
        mPendingTypeface = initializedTypeface
    }

    private val mDerivedFrom: Typeface?

    private val mSystemFontFamilyName: String?

    private val mStyle: Int

    private val mWeight: Int

    private var mSupportedAxes: IntArray? = null

    open val weight: Int
        get() = mWeight

    open val style: Int
        get() = mStyle

    val isBold: Boolean
        get() = mStyle and BOLD != 0

    val isItalic: Boolean
        get() = mStyle and ITALIC != 0

    val derivedFrom: Typeface?
        get() = mDerivedFrom

    val systemFontFamilyName: String?
        get() = mSystemFontFamilyName

    class Builder {
        // Not ported: the asset path and asset UID cache require Android's AssetManager.
        private val mFontBuilder: Font.Builder
        private var mFallbackFamilyName: String? = null
        private var mWeight = RESOLVE_BY_FONT_TABLE
        private var mItalic = RESOLVE_BY_FONT_TABLE

        constructor(path: File) {
            mFontBuilder = Font.Builder(path)
        }

        constructor(path: String) {
            mFontBuilder = Font.Builder(File(path))
        }

        fun setWeight(weight: Int): Builder {
            mWeight = weight
            mFontBuilder.setWeight(weight)
            return this
        }

        fun setItalic(italic: Boolean): Builder {
            mItalic = if (italic) FontStyle.FONT_SLANT_ITALIC else FontStyle.FONT_SLANT_UPRIGHT
            mFontBuilder.setSlant(mItalic)
            return this
        }

        fun setTtcIndex(ttcIndex: Int): Builder {
            mFontBuilder.setTtcIndex(ttcIndex)
            return this
        }

        fun setFontVariationSettings(variationSettings: String?): Builder {
            mFontBuilder.setFontVariationSettings(variationSettings)
            return this
        }

        fun setFontVariationSettings(axes: Array<FontVariationAxis>?): Builder {
            mFontBuilder.setFontVariationSettings(axes)
            return this
        }

        fun setFallback(familyName: String?): Builder {
            mFallbackFamilyName = familyName
            return this
        }

        private fun resolveFallbackTypeface(): Typeface? {
            val fallbackFamilyName = mFallbackFamilyName ?: return null
            val base = getSystemDefaultTypeface(fallbackFamilyName)
            if (mWeight == RESOLVE_BY_FONT_TABLE && mItalic == RESOLVE_BY_FONT_TABLE) return base
            val weight = if (mWeight == RESOLVE_BY_FONT_TABLE) base.mWeight else mWeight
            val italic =
                if (mItalic == RESOLVE_BY_FONT_TABLE) base.mStyle and ITALIC != 0 else mItalic == 1
            return createWeightStyle(base, weight, italic)
        }

        fun build(): Typeface? {
            try {
                val font = mFontBuilder.build()
                val family = FontFamily.Builder(font).build()
                val weight = if (mWeight == RESOLVE_BY_FONT_TABLE) font.style.weight else mWeight
                val slant = if (mItalic == RESOLVE_BY_FONT_TABLE) font.style.slant else mItalic
                val builder = CustomFallbackBuilder(family).setStyle(FontStyle(weight, slant))
                mFallbackFamilyName?.let(builder::setSystemFallback)
                return builder.build()
            } catch (e: IOException) {
                return resolveFallbackTypeface()
            } catch (e: IllegalArgumentException) {
                return resolveFallbackTypeface()
            }
        }

        companion object {
            const val NORMAL_WEIGHT: Int = 400
            const val BOLD_WEIGHT: Int = 700
        }
    }

    class CustomFallbackBuilder {
        private val mFamilies: ArrayList<FontFamily> = ArrayList()

        private var mFallbackName: String? = null

        private var mStyle: FontStyle? = null

        constructor(family: FontFamily) {
            mFamilies.add(family)
        }

        fun setSystemFallback(familyName: String): CustomFallbackBuilder {
            mFallbackName = familyName
            return this
        }

        fun setStyle(style: FontStyle): CustomFallbackBuilder {
            mStyle = style
            return this
        }

        fun addCustomFallback(family: FontFamily): CustomFallbackBuilder {
            require(mFamilies.size < maxCustomFallbackCount) {
                "Custom fallback limit exceeded($maxCustomFallbackCount)"
            }
            mFamilies.add(family)
            return this
        }

        fun build(): Typeface {
            val userFallbackSize = mFamilies.size
            val fallbackTypeface = getSystemDefaultTypeface(mFallbackName)
            val ptrArray = LongArray(userFallbackSize) { mFamilies[it].nativePtr }
            val weight = mStyle?.weight ?: 400
            val italic = if (mStyle?.slant == FontStyle.FONT_SLANT_ITALIC) 1 else 0
            return Typeface(
                nativeCreateFromArray(ptrArray, fallbackTypeface.nativeInstance, weight, italic),
                null,
            )
        }

        companion object {
            private const val MAX_CUSTOM_FALLBACK: Int = 64

            val maxCustomFallbackCount: Int
                get() = MAX_CUSTOM_FALLBACK
        }
    }

    private constructor(ni: Long) : this(ni, null, null)

    private constructor(
        ni: Long,
        systemFontFamilyName: String?,
    ) : this(ni, systemFontFamilyName, null)

    private constructor(ni: Long, systemFontFamilyName: String?, derivedFrom: Typeface?) {
        if (ni == 0L) throw RuntimeException("native typeface cannot be made")
        native_instance = ni
        releaseNative = NativeAllocationRegistry.register(this, ni, nativeGetReleaseFunc())
        mStyle = nativeGetStyle(ni)
        mWeight = nativeGetWeight(ni)
        mSystemFontFamilyName = systemFontFamilyName
        mDerivedFrom = derivedFrom
    }

    // Constructor for pending typefaces created while the font map is initialized.
    constructor(style: Int, weight: Int, systemFontFamilyName: String?) {
        native_instance = 0L
        mStyle = style
        mWeight = weight
        mSystemFontFamilyName = systemFontFamilyName
        mDerivedFrom = null
    }

    open fun releaseNativeObjectForTest() {
        releaseNative?.invoke()
        releaseNative = null
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is Typeface || this::class != other::class) return false
        return mStyle == other.mStyle && nativeInstance == other.nativeInstance
    }

    override fun hashCode(): Int {
        var result = 17
        result = 31 * result + (nativeInstance xor (nativeInstance ushr 32)).toInt()
        result = 31 * result + mStyle
        return result
    }

    open fun isSupportedAxes(axis: Int): Boolean {
        val axes =
            mSupportedAxes
                ?: (nativeGetSupportedAxes(nativeInstance) ?: EMPTY_AXES).also {
                    mSupportedAxes = it
                }
        return axes.asList().binarySearch(axis) >= 0
    }

    companion object {
        private fun nativeCreateFromTypeface(native_instance: Long, style: Int): Long =
            TypefaceNatives.nativeCreateFromTypeface(native_instance, style)

        private fun nativeCreateFromTypefaceWithExactStyle(
            native_instance: Long,
            weight: Int,
            italic: Boolean,
        ): Long =
            TypefaceNatives.nativeCreateFromTypefaceWithExactStyle(native_instance, weight, italic)

        private fun nativeCreateFromTypefaceWithVariation(
            native_instance: Long,
            axes: List<FontVariationAxis>?,
        ): Long = TypefaceNatives.nativeCreateFromTypefaceWithVariation(native_instance, axes)

        private fun nativeCreateWeightAlias(native_instance: Long, weight: Int): Long =
            TypefaceNatives.nativeCreateWeightAlias(native_instance, weight)

        private fun nativeCreateFromArray(
            familyArray: LongArray,
            fallbackTypeface: Long,
            weight: Int,
            italic: Int,
        ): Long =
            TypefaceNatives.nativeCreateFromArray(familyArray, fallbackTypeface, weight, italic)

        private fun nativeGetSupportedAxes(native_instance: Long): IntArray? =
            TypefaceNatives.nativeGetSupportedAxes(native_instance)

        private fun nativeSetDefault(nativePtr: Long) = TypefaceNatives.nativeSetDefault(nativePtr)

        private fun nativeGetStyle(nativePtr: Long): Int = TypefaceNatives.nativeGetStyle(nativePtr)

        private fun nativeGetWeight(nativePtr: Long): Int =
            TypefaceNatives.nativeGetWeight(nativePtr)

        private fun nativeGetReleaseFunc(): Long = TypefaceNatives.nativeGetReleaseFunc()

        private fun nativeRegisterGenericFamily(str: String, nativePtr: Long) =
            TypefaceNatives.nativeRegisterGenericFamily(str, nativePtr)

        private fun nativeWriteTypefaces(
            buffer: ByteBuffer?,
            position: Int,
            nativePtrs: LongArray,
        ): Int = TypefaceNatives.nativeWriteTypefaces(buffer, position, nativePtrs)

        private fun nativeReadTypefaces(buffer: ByteBuffer, position: Int): LongArray? =
            TypefaceNatives.nativeReadTypefaces(buffer, position)

        private fun nativeForceSetStaticFinalField(fieldName: String, typeface: Typeface) =
            TypefaceNatives.nativeForceSetStaticFinalField(fieldName, typeface)

        private fun nativeAddFontCollections(nativePtr: Long) =
            TypefaceNatives.nativeAddFontCollections(nativePtr)

        private fun nativeWarmUpCache(fileName: String) =
            TypefaceNatives.nativeWarmUpCache(fileName)

        private fun nativeRegisterLocaleList(locales: String) =
            TypefaceNatives.nativeRegisterLocaleList(locales)

        private fun nativeSetFontRenderingBackend(type: Int): Boolean =
            TypefaceNatives.nativeSetFontRenderingBackend(type)

        private const val TAG = "Typeface"
        const val GENERIC_FAMILY_SANS_SERIF_INDEX = 0

        private val pendingSansSerif = Typeface(NORMAL, 400, "sans-serif")
        private val pendingSerif = Typeface(NORMAL, 400, "serif")
        private val pendingMonospace = Typeface(NORMAL, 400, "monospace")
        private val pendingDefaultBold = Typeface(BOLD, 700, DEFAULT_FAMILY)

        val DEFAULT: Typeface
            get() = SANS_SERIF

        val DEFAULT_BOLD: Typeface
            get() {
                ensureSystemFontMap()
                return pendingDefaultBold
            }

        val SANS_SERIF: Typeface
            get() {
                ensureSystemFontMap()
                return pendingSansSerif
            }

        val SERIF: Typeface
            get() {
                ensureSystemFontMap()
                return pendingSerif
            }

        val MONOSPACE: Typeface
            get() {
                ensureSystemFontMap()
                return pendingMonospace
            }

        private var defaults: Array<Typeface>? = null
        var sDefaults: Array<Typeface>
            get() {
                ensureSystemFontMap()
                return checkNotNull(defaults)
            }
            set(value) {
                defaults = value
            }

        // Not ported: cache synchronization is unnecessary on the browser thread.
        private val sStyledTypefaceCache = LongSparseArray<SparseArray<Typeface>>(3)
        private val sWeightTypefaceCache = LongSparseArray<SparseArray<Typeface>>(3)
        private val sDynamicTypefaceCache = LruCache<String, Typeface>(16)
        private val sVariableCache = LruCache<Long, LruCache<String, Typeface>>(16)

        fun clearTypefaceCachesForTestingPurpose() {
            sWeightTypefaceCache.clear()
            sDynamicTypefaceCache.evictAll()
            sVariableCache.evictAll()
        }

        private var defaultTypeface: Typeface? = null
        var sDefaultTypeface: Typeface
            get() {
                ensureSystemFontMap()
                return checkNotNull(defaultTypeface)
            }
            set(value) {
                defaultTypeface = value
            }

        private const val SANS_SERIF_FAMILY_KEY = "sans-serif"

        fun overrideDefaultFontForApp(fallbackName: String) {
            if (!FrozenTextFlags.defaultFontCustomization()) return
            if (fallbackName.isEmpty()) {
                Log.e(TAG, "Ignoring empty default font.")
                return
            }
            if (fallbackName == SANS_SERIF_FAMILY_KEY) {
                Log.e(TAG, "$SANS_SERIF_FAMILY_KEY cannot be used for the default font fallback")
                return
            }
            ensureSystemFontMap()
            val newDefault = fontMap[fallbackName]
            if (newDefault == null) {
                Log.w(
                    TAG,
                    "android.graphics.text.default_font specifies $fallbackName but not found in the preloaded system font map",
                )
                return
            }
            fontMap[SANS_SERIF_FAMILY_KEY] = newDefault
            initializePendingTypefaceLocked(pendingSansSerif, fallbackName, fontMap)
            if (DEFAULT_FAMILY == SANS_SERIF_FAMILY_KEY) setDefault(newDefault)
            Log.i(TAG, "The default font is overridden to $fallbackName")
        }

        private val fontMap = linkedMapOf<String, Typeface>()
        val sSystemFontMap: Map<String, Typeface>
            get() = systemFontMap

        val sSystemFallbackMap: Map<String, Array<android.graphics.FontFamily>> = emptyMap()

        const val NORMAL = 0
        const val BOLD = 1
        const val ITALIC = 2
        const val BOLD_ITALIC = 3
        const val STYLE_MASK = 3
        const val RESOLVE_BY_FONT_TABLE = -1
        const val DEFAULT_FAMILY = "sans-serif"
        private val EMPTY_AXES = intArrayOf()

        private fun setDefault(typeface: Typeface) {
            nativeSetDefault(typeface.nativeInstance)
            defaultTypeface = typeface
        }

        private fun getSystemDefaultTypeface(familyName: String?): Typeface {
            ensureSystemFontMap()
            return fontMap[familyName] ?: pendingSansSerif
        }

        fun create(familyName: String?, style: Int): Typeface =
            create(getSystemDefaultTypeface(familyName), style)

        fun create(family: Typeface?, style: Int): Typeface {
            val resolvedStyle = if (style and STYLE_MASK.inv() != 0) NORMAL else style
            val base = family ?: sDefaultTypeface
            // Return early if we're asked for the same face/style.
            if (base.mStyle == resolvedStyle) return base
            val ni = base.nativeInstance
            val styles =
                sStyledTypefaceCache[ni]
                    ?: SparseArray<Typeface>(4).also { sStyledTypefaceCache.put(ni, it) }
            return styles[resolvedStyle]
                ?: Typeface(nativeCreateFromTypeface(ni, resolvedStyle), base.systemFontFamilyName)
                    .also { styles.put(resolvedStyle, it) }
        }

        fun create(family: Typeface?, weight: Int, italic: Boolean): Typeface {
            Preconditions.checkArgumentInRange(weight, 0, 1000, "weight")
            return createWeightStyle(family ?: sDefaultTypeface, weight, italic)
        }

        private fun createWeightStyle(base: Typeface, weight: Int, italic: Boolean): Typeface {
            val key = (weight shl 1) or if (italic) 1 else 0
            val ni = base.nativeInstance
            val innerCache =
                sWeightTypefaceCache[ni]
                    ?: SparseArray<Typeface>(4).also { sWeightTypefaceCache.put(ni, it) }
            return innerCache[key]
                ?: Typeface(
                        nativeCreateFromTypefaceWithExactStyle(ni, weight, italic),
                        base.systemFontFamilyName,
                    )
                    .also { innerCache.put(key, it) }
        }

        fun createFromTypefaceWithVariation(
            family: Typeface?,
            axes: List<FontVariationAxis>,
        ): Typeface {
            val target = family ?: DEFAULT
            if (com.android.text.flags.Flags.typefaceCacheForVarSettings()) {
                val base = target.mDerivedFrom ?: target
                val key =
                    axes
                        .sortedBy { it.openTypeTagValue }
                        .joinToString("") { "${it.tag}${it.styleValue}" }
                val ni = base.nativeInstance
                val innerCache =
                    sVariableCache[ni]
                        ?: LruCache<String, Typeface>(16).also { sVariableCache.put(ni, it) }
                return innerCache[key]
                    ?: Typeface(
                            nativeCreateFromTypefaceWithVariation(ni, axes),
                            base.systemFontFamilyName,
                            base,
                        )
                        .also { innerCache.put(key, it) }
            }
            return Typeface(
                nativeCreateFromTypefaceWithVariation(target.nativeInstance, axes),
                target.systemFontFamilyName,
            )
        }

        fun defaultFromStyle(style: Int): Typeface = sDefaults[style]

        fun createFromFile(`file`: File?): Typeface {
            val path = `file` ?: throw NullPointerException("file")
            Builder(path).build()?.let {
                return it
            }
            if (!SystemFiles.exists(path.path))
                throw RuntimeException("Font asset not found ${path.path}")
            return DEFAULT
        }

        fun createFromFile(path: String?): Typeface =
            createFromFile(File(path ?: throw NullPointerException("path")))

        private fun createFromFamilies(familyName: String, families: Array<FontFamily>): Typeface {
            val ptrArray = LongArray(families.size) { families[it].nativePtr }
            return Typeface(
                nativeCreateFromArray(ptrArray, 0L, RESOLVE_BY_FONT_TABLE, RESOLVE_BY_FONT_TABLE),
                familyName,
            )
        }

        fun initSystemDefaultTypefaces(
            fallbacks: Map<String, Array<FontFamily>>,
            aliases: List<FontConfig.Alias>,
            outSystemFontMap: MutableMap<String, Typeface>,
        ) {
            for ((name, families) in fallbacks) {
                outSystemFontMap[name] = createFromFamilies(name, families)
            }
            for (alias in aliases) {
                if (outSystemFontMap.containsKey(alias.name)) continue
                val base = outSystemFontMap[alias.original] ?: continue
                val weight = alias.weight
                outSystemFontMap[alias.name] =
                    if (weight == 400) base
                    else Typeface(nativeCreateWeightAlias(base.nativeInstance, weight), alias.name)
            }
        }

        fun deserializeFontMap(buffer: ByteBuffer, out: MutableMap<String, Typeface>): LongArray =
            deserializeFontMap(buffer, out, ArrayList())

        fun deserializeFontMap(
            buffer: ByteBuffer,
            out: MutableMap<String, Typeface>,
            outGenericFamilyMap: MutableList<String>,
        ): LongArray {
            val typefacesBytesCount = buffer.getInt()
            // The native reader expects the original page-aligned buffer.
            val nativePtrs =
                nativeReadTypefaces(buffer, buffer.position())
                    ?: throw IOException("Could not read typefaces")
            out.clear()
            buffer.position(buffer.position() + typefacesBytesCount)
            for (nativePtr in nativePtrs) {
                val name = readString(buffer)
                out[name] = Typeface(nativePtr, name)
            }
            val size = buffer.get().toInt()
            for (i in 0 until size) outGenericFamilyMap.add(readString(buffer))
            return nativePtrs
        }

        private fun readString(buffer: ByteBuffer): String =
            ByteArray(buffer.getInt()).also { buffer.get(it) }.decodeToString()

        val systemFontMap: Map<String, Typeface>
            get() {
                ensureSystemFontMap()
                return fontMap
            }

        fun initializePendingTypefaceLocked(
            pending: Typeface,
            familyName: String,
            systemFontMap: MutableMap<String, Typeface>,
        ) {
            val typeface = systemFontMap[familyName]
            if (typeface == null) {
                Log.i(TAG, "The typeface for $familyName is not installed in this device.")
                pending.completeTypefaceInitialization(checkNotNull(systemFontMap[DEFAULT_FAMILY]))
            } else {
                pending.completeTypefaceInitialization(typeface)
            }
            // Preserve reference identity for lookups of the system constants.
            systemFontMap[familyName] = pending
        }

        fun setSystemFontMap(systemFontMap: Map<String, Typeface>, genericFamilyMap: List<String>) {
            fontMap.clear()
            fontMap.putAll(systemFontMap)
            if (FrozenTextFlags.defaultFontCustomization() && genericFamilyMap.isNotEmpty()) {
                val sansSerif = genericFamilyMap.first()
                val tf = fontMap[sansSerif] ?: fontMap["roboto"] ?: fontMap.values.first()
                fontMap["sans-serif"] = tf
            }
            // Not ported: the Android fallback mutates static final fields through JNI.
            check(fontMap.containsKey(DEFAULT_FAMILY)) {
                "Missing Android default font family $DEFAULT_FAMILY"
            }
            initializePendingTypefaceLocked(pendingSansSerif, "sans-serif", fontMap)
            initializePendingTypefaceLocked(pendingSerif, "serif", fontMap)
            initializePendingTypefaceLocked(pendingMonospace, "monospace", fontMap)
            val default = checkNotNull(fontMap[DEFAULT_FAMILY])
            setDefault(default)
            pendingDefaultBold.completeTypefaceInitialization(create(default, BOLD))
            defaults =
                arrayOf(
                    pendingSansSerif,
                    pendingDefaultBold,
                    create(default, ITALIC),
                    create(default, BOLD_ITALIC),
                )
            for (genericFamily in
                arrayOf("serif", "sans-serif", "cursive", "fantasy", "monospace", "system-ui")) {
                systemFontMap[genericFamily]?.let {
                    nativeRegisterGenericFamily(genericFamily, it.nativeInstance)
                }
            }
        }

        fun changeDefaultFontForTest(
            defaults: List<Typeface>,
            genericFamilies: List<Typeface>,
        ): Pair<List<Typeface>, List<Typeface?>> {
            val oldDefaults = sDefaults.asList()
            sDefaults = defaults.toTypedArray()
            setDefault(defaults[0])
            val oldGenerics = ArrayList<Typeface?>()
            fun swapTypeface(typeface: Typeface, key: String) {
                oldGenerics.add(fontMap.put(key, typeface))
            }
            val sansSerif = genericFamilies[0]
            swapTypeface(sansSerif, "sans-serif")
            swapTypeface(create(sansSerif, 100, false), "sans-serif-thin")
            swapTypeface(create(sansSerif, 300, false), "sans-serif-light")
            swapTypeface(create(sansSerif, 500, false), "sans-serif-medium")
            swapTypeface(create(sansSerif, 700, false), "sans-serif-bold")
            swapTypeface(create(sansSerif, 900, false), "sans-serif-black")
            swapTypeface(genericFamilies[1], "serif")
            swapTypeface(genericFamilies[2], "monospace")
            return oldDefaults to oldGenerics
        }

        // Divergence: initialize on first system typeface access, after the files are available.
        private fun ensureSystemFontMap() {
            if (defaults != null) return
            loadPreinstalledSystemFontMap()
        }

        // The serialized map already includes coverage, axes, locales and the fallback order.
        // Minikin resolves the file for the selected font when it first needs a typeface.
        fun `init`() {
            ensureSystemFontMap()
        }

        fun destroySystemFontMap() {
            for (typeface in fontMap.values) typeface.releaseNativeObjectForTest()
            fontMap.clear()
            defaults = null
            defaultTypeface = null
            destroyTypefaceCacheLocked(sStyledTypefaceCache)
            destroyTypefaceCacheLocked(sWeightTypefaceCache)
        }

        private fun destroyTypefaceCacheLocked(cache: LongSparseArray<SparseArray<Typeface>>) {
            for (i in 0 until cache.size()) {
                val array = checkNotNull(cache.valueAt(i))
                for (j in 0 until array.size()) array.valueAt(j)?.releaseNativeObjectForTest()
            }
            cache.clear()
        }

        fun loadPreinstalledSystemFontMap() {
            val serialized = SystemFiles.readFontMap()
            if (serialized != null) {
                val typefaces = linkedMapOf<String, Typeface>()
                val generics = arrayListOf<String>()
                val buffer = ByteBuffer.allocateDirect(serialized.size).put(serialized).rewind()
                deserializeFontMap(buffer, typefaces, generics)
                setSystemFontMap(typefaces, generics)
                return
            }
            val fontConfig = SystemFonts.systemPreinstalledFontConfig
            val fallback = SystemFonts.buildSystemFallback(fontConfig)
            val typefaceMap = SystemFonts.buildSystemTypefaces(fontConfig, fallback)
            // Not ported: Robolectric supplies its test override through a JVM system property.
            setSystemFontMap(typefaceMap, emptyList())
        }

        fun loadNativeSystemFonts() {
            for (type in systemFontMap.values) nativeAddFontCollections(type.nativeInstance)
        }

        fun setFontRenderingBackend(type: Int): Boolean = nativeSetFontRenderingBackend(type)
    }
}
