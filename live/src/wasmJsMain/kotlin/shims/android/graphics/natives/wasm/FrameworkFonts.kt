package android.graphics.natives.wasm

import android.graphics.fonts.FontVariationAxis
import java.nio.ByteBuffer

internal object FrameworkFonts {
    private data class Axis(val tag: Int, val value: Float)
    private class LegacyFamily(val locales: String?, val variant: Int) {
        val fonts = ArrayList<Int>()
        val axes = ArrayList<Axis>()
    }

    private var nextBuilder = 1L
    private val fontBuilders = HashMap<Long, MutableList<Axis>>()
    private val familyBuilders = HashMap<Long, MutableList<Int>>()
    private val legacyBuilders = HashMap<Long, LegacyFamily>()

    fun newFontBuilder(): Long = nextBuilder++.also { fontBuilders[it] = ArrayList() }

    fun addFontAxis(builder: Long, tag: Int, value: Float) {
        fontBuilders.getValue(builder).add(Axis(tag, value))
    }

    fun applyPaintAxes(paint: Long, builder: Long) = NativeMemory().use { memory ->
        val axes = if (builder == 0L) emptyList() else checkNotNull(fontBuilders.remove(builder))
        val data = memory.alloc(axes.size * 8)
        axes.forEachIndexed { i, axis ->
            skia_memSetInt(data + i * 8, axis.tag)
            skia_memSetFloat(data + i * 8 + 4, axis.value)
        }
        at_paint_variations(paint.toInt(), data, axes.size)
    }

    fun buildFont(builder: Long, buffer: ByteBuffer, path: String?, locales: String?, weight: Int,
        italic: Boolean, index: Int): Long = NativeMemory().use { memory ->
        val axes = checkNotNull(fontBuilders.remove(builder))
        register(memory, memory.buffer(buffer), buffer.capacity(), index, weight, italic, memory.nullableUtf8(locales),
            memory.nullableUtf8(path), axes)
    }

    fun cloneFont(font: Long, builder: Long, weight: Int, italic: Boolean, index: Int): Long =
        NativeMemory().use { memory ->
            val axes = checkNotNull(fontBuilders.remove(builder))
            val id = font.toInt()
            register(memory, at_font_data(id), at_font_size(id), index, weight, italic, at_font_locales(id),
                at_font_path(id), axes)
        }

    fun fontBuffer(font: Long): ByteBuffer {
        val handle = font.toInt()
        val bytes = readNativeBytes(at_font_data(handle), at_font_size(handle))
        return ByteBuffer.allocateDirect(bytes.size).put(bytes).rewind()
    }

    fun newFamilyBuilder(): Long = nextBuilder++.also { familyBuilders[it] = ArrayList() }

    fun addFamilyFont(builder: Long, font: Long) {
        familyBuilders.getValue(builder).add(font.toInt())
    }

    fun buildFamily(builder: Long, locales: String?, variant: Int, custom: Boolean, fallback: Boolean,
        variable: Int): Long = NativeMemory().use { memory ->
        val fonts = checkNotNull(familyBuilders.remove(builder)).toIntArray()
        at_family_extended(memory.ints(fonts), fonts.size, memory.nullableUtf8(locales), variant,
            custom.native(), fallback.native(), variable).toLong()
    }

    fun newLegacyFamily(locales: String?, variant: Int): Long =
        nextBuilder++.also { legacyBuilders[it] = LegacyFamily(locales, variant) }

    fun addLegacyAxis(builder: Long, tag: Int, value: Float) {
        legacyBuilders.getValue(builder).axes.add(Axis(tag, value))
    }

    fun addLegacyFont(builder: Long, buffer: ByteBuffer, index: Int, weight: Int, italic: Int): Boolean =
        NativeMemory().use { memory ->
            val family = legacyBuilders.getValue(builder)
            val font = register(memory, memory.buffer(buffer), buffer.capacity(), index, weight, italic == 1,
                memory.nullableUtf8(family.locales), 0, family.axes)
            family.axes.clear()
            if (font == 0L) return false
            family.fonts += font.toInt()
            true
        }

    fun buildLegacyFamily(builder: Long): Long = NativeMemory().use { memory ->
        val family = checkNotNull(legacyBuilders.remove(builder))
        try {
            at_family(memory.ints(family.fonts.toIntArray()), family.fonts.size, memory.nullableUtf8(family.locales),
                family.variant, 1, 0).toLong()
        } finally {
            family.fonts.forEach(::at_font_release)
        }
    }

    fun releaseLegacyFamilyBuilder(builder: Long) {
        legacyBuilders.remove(builder)?.fonts?.forEach(::at_font_release)
    }

    fun typefaceVariation(typeface: Long, axes: List<FontVariationAxis>?): Long = NativeMemory().use { memory ->
        val values = axes.orEmpty()
        at_typeface_variation(typeface.toInt(), memory.ints(IntArray(values.size) { values[it].openTypeTagValue }),
            memory.floats(FloatArray(values.size) { values[it].styleValue }), values.size).toLong()
    }

    private fun register(memory: NativeMemory, bytes: Int, size: Int, index: Int, weight: Int, italic: Boolean,
        locales: Int, path: Int, axes: List<Axis>): Long =
        at_font_build(bytes, size, index, weight.coerceAtLeast(0), italic.native(), locales, path,
            memory.ints(IntArray(axes.size) { axes[it].tag }), memory.floats(FloatArray(axes.size) { axes[it].value }),
            axes.size).toLong()
}
