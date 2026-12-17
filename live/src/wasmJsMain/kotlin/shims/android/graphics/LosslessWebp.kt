package android.graphics

import java.io.ByteArrayOutputStream
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.ImageInfo

/**
 * The Skiko binding only selects lossy WebP. Write a VP8L literal stream from Skia's straight
 * RGBA pixels for the lossless Android formats. The format uses one canonical tree per channel.
 */
internal object LosslessWebp {
    private val channels = intArrayOf(1, 0, 2, 3)
    private val codeLengthOrder = intArrayOf(17, 18, 0, 1, 2, 3, 4, 5, 16, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15)

    fun encode(bitmap: Bitmap, quality: Int): ByteArray? {
        val width = bitmap.width
        val height = bitmap.height
        if (width !in 1..16384 || height !in 1..16384) return null
        val info = ImageInfo(width, height, ColorType.RGBA_8888, ColorAlphaType.UNPREMUL)
        val pixels = bitmap.readPixels(info, width * 4) ?: return null
        val alpha = (3 until pixels.size step 4).any { pixels[it].toInt() != -1 }
        val plain = encodePixels(pixels, width, height, alpha, false, quality)
        val best = if (quality < 75) plain else {
            val transformed = encodePixels(pixels, width, height, alpha, true, quality)
            if (transformed.size < plain.size) transformed else plain
        }
        val pad = best.size and 1
        return ByteArrayOutputStream(20 + best.size + pad).apply {
            write("RIFF".encodeToByteArray())
            writeInt(12 + best.size + pad)
            write("WEBPVP8L".encodeToByteArray())
            writeInt(best.size)
            write(best)
            if (pad != 0) write(0)
        }.toByteArray()
    }

    private fun encodePixels(
        pixels: ByteArray, width: Int, height: Int, alpha: Boolean, subtractGreen: Boolean, quality: Int,
    ): ByteArray {
        fun symbol(offset: Int, channel: Int): Int {
            val color = pixels[offset + channel].toInt()
            val green = if (subtractGreen && (channel == 0 || channel == 2)) pixels[offset + 1].toInt() else 0
            return (color - green) and 255
        }

        val counts = Array(4) { IntArray(256) }
        for (offset in pixels.indices step 4) {
            for (channel in channels) counts[channel][symbol(offset, channel)]++
        }
        val trees = Array(4) { channel ->
            val symbols = counts[channel].indices.filter { counts[channel][it] != 0 }
            val ordered = if (quality == 0) symbols else symbols.sortedByDescending { counts[channel][it] }
            val lengths = balancedLengths(ordered, if (channel == 1) 280 else 256)
            Codes(lengths)
        }

        return Bits().apply {
            write(0x2f, 8)
            write(width - 1, 14)
            write(height - 1, 14)
            write(if (alpha) 1 else 0, 1)
            write(0, 3) // VP8L version
            if (subtractGreen) {
                write(1, 1)
                write(2, 2) // subtract-green transform
            }
            write(0, 1) // end of transforms
            write(0, 1) // no color cache
            write(0, 1) // one prefix-code group
            for (channel in channels) writeTree(trees[channel])
            writeSimpleTree(listOf(0)) // no backward references
            for (offset in pixels.indices step 4) {
                for (channel in channels) trees[channel].emit(this, symbol(offset, channel))
            }
        }.toByteArray()
    }

    private fun Bits.writeTree(tree: Codes) {
        val symbols = tree.lengths.indices.filter { tree.lengths[it] != 0 }
        if (symbols.size <= 2) {
            writeSimpleTree(symbols)
            return
        }

        write(0, 1)
        val lengthsUsed = tree.lengths.distinct().sorted()
        val codeLengths = balancedLengths(lengthsUsed, 19)
        val count = maxOf(4, codeLengthOrder.indexOfLast { codeLengths[it] != 0 } + 1)
        write(count - 4, 4)
        for (i in 0 until count) write(codeLengths[codeLengthOrder[i]], 3)
        write(0, 1) // full alphabet
        val lengthCodes = Codes(codeLengths)
        for (length in tree.lengths) lengthCodes.emit(this, length)
    }

    private fun Bits.writeSimpleTree(symbols: List<Int>) {
        write(1, 1)
        write(symbols.size - 1, 1)
        val first = symbols.first()
        val wide = first > 1
        write(if (wide) 1 else 0, 1)
        write(first, if (wide) 8 else 1)
        if (symbols.size == 2) write(symbols[1], 8)
    }

    private fun balancedLengths(symbols: List<Int>, alphabetSize: Int): IntArray {
        val lengths = IntArray(alphabetSize)
        if (symbols.size == 1) {
            lengths[symbols.single()] = 1
            return lengths
        }
        val depth = Int.SIZE_BITS - (symbols.size - 1).countLeadingZeroBits()
        val shortCount = (1 shl depth) - symbols.size
        for ((index, symbol) in symbols.withIndex()) {
            lengths[symbol] = if (index < shortCount) depth - 1 else depth
        }
        return lengths
    }

    private class Codes(val lengths: IntArray) {
        private val onlyOne = lengths.count { it > 0 } == 1
        private val codes = IntArray(lengths.size)

        init {
            val counts = IntArray(16)
            for (length in lengths) if (length != 0) counts[length]++
            val next = IntArray(16)
            for (length in 1..15) next[length] = (next[length - 1] + counts[length - 1]) shl 1
            for ((symbol, length) in lengths.withIndex()) {
                if (length == 0) continue
                var code = next[length]++
                repeat(length) {
                    codes[symbol] = (codes[symbol] shl 1) or (code and 1)
                    code = code ushr 1
                }
            }
        }

        fun emit(bits: Bits, symbol: Int) {
            if (!onlyOne) bits.write(codes[symbol], lengths[symbol])
        }
    }

    private class Bits {
        private val bytes = ByteArrayOutputStream()
        private var pending = 0
        private var size = 0

        fun write(value: Int, count: Int) {
            pending = pending or (value shl size)
            size += count
            while (size >= 8) {
                bytes.write(pending)
                pending = pending ushr 8
                size -= 8
            }
        }

        fun toByteArray(): ByteArray {
            if (size > 0) bytes.write(pending)
            return bytes.toByteArray()
        }
    }

    private fun ByteArrayOutputStream.writeInt(value: Int) {
        for (shift in 0..24 step 8) write(value ushr shift)
    }
}
