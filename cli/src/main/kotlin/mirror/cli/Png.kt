package mirror.cli

import java.awt.image.IndexColorModel
import java.awt.Rectangle
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.nio.file.Path
import java.util.zip.CRC32
import java.util.zip.Deflater
import java.util.zip.DeflaterOutputStream
import javax.imageio.ImageIO
import javax.imageio.stream.ImageInputStream
import javax.imageio.stream.MemoryCacheImageInputStream
import kotlin.io.path.*
import kotlin.math.abs

internal object Png {
    data class Image(val width: Int, val height: Int, val rgba: ByteArray) {
        val size get() = listOf(width, height)
    }
    data class Comparison(val size: List<Int>, val other: List<Int>, val different: Int,
                          val ratio: Double, val max: Int, val width: Int, val height: Int, val mask: BooleanArray)

    private val signature = byteArrayOf(0x89.toByte(), 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a)

    fun read(path: Path): Image = ImageIO.createImageInputStream(path.toFile()).use { read(it, path.toString()) }

    fun read(bytes: ByteArray, region: Rectangle? = null): Image = MemoryCacheImageInputStream(ByteArrayInputStream(bytes)).use {
        read(it, "browser screenshot", region)
    }

    private fun read(stream: ImageInputStream, label: String, region: Rectangle? = null): Image {
        val header = ByteArray(29)
        stream.readFully(header)
        stream.seek(0)
        require(header.take(8) == signature.toList()) { "$label: not a PNG" }
        val depth = header[24].toInt()
        val type = header[25].toInt()
        val interlace = header[28].toInt()
        require(depth == 8 && interlace == 0) { "$label: unsupported PNG (depth $depth, interlace $interlace)" }
        // Decode the original samples, avoiding color-space conversion and premultiplication.
        val reader = ImageIO.getImageReadersByFormatName("PNG").next()
        val decoded = try {
            reader.setInput(stream, true, true)
            reader.read(0, reader.defaultReadParam.apply {
                destinationType = reader.getRawImageType(0)
                if (region != null) {
                    require(Rectangle(0, 0, reader.getWidth(0), reader.getHeight(0)).contains(region))
                    sourceRegion = region
                }
            })
        } finally {
            reader.dispose()
        }
        val width = decoded.width
        val height = decoded.height
        val raster = decoded.raster
        val rgba = ByteArray(width * height * 4)
        val pixel = IntArray(raster.numBands)
        val palette = decoded.colorModel as? IndexColorModel
        var offset = 0
        for (y in 0 until height) for (x in 0 until width) {
            raster.getPixel(x, y, pixel)
            when (type) {
                0, 4 -> {
                    repeat(3) { rgba[offset++] = pixel[0].toByte() }
                    rgba[offset++] = if (type == 4) pixel[1].toByte() else 255.toByte()
                }
                3 -> {
                    val index = pixel[0]
                    rgba[offset++] = palette!!.getRed(index).toByte()
                    rgba[offset++] = palette.getGreen(index).toByte()
                    rgba[offset++] = palette.getBlue(index).toByte()
                    rgba[offset++] = palette.getAlpha(index).toByte()
                }
                else -> {
                    repeat(3) { rgba[offset++] = pixel[it].toByte() }
                    rgba[offset++] = if (type == 6) pixel[3].toByte() else 255.toByte()
                }
            }
        }
        return Image(width, height, rgba)
    }

    // ImageIO decodes PNGs. Write the same single IDAT and zero-filter scanlines as the reference.
    fun write(path: Path, image: Image) = DataOutputStream(path.outputStream().buffered()).use { write(it, image) }

    private fun write(out: DataOutputStream, image: Image) {
        val compressed = ByteArrayOutputStream()
        val deflater = Deflater(6)
        try {
            DeflaterOutputStream(compressed, deflater, 8192).use { out ->
                val stride = image.width * 4
                for (y in 0 until image.height) {
                    out.write(0)
                    out.write(image.rgba, y * stride, stride)
                }
            }
        } finally {
            deflater.end()
        }
        out.write(signature)
        val header = ByteArrayOutputStream()
        DataOutputStream(header).use {
            it.writeInt(image.width)
            it.writeInt(image.height)
            it.write(byteArrayOf(8, 6, 0, 0, 0))
        }
        chunk(out, "IHDR", header.toByteArray())
        chunk(out, "IDAT", compressed.toByteArray())
        chunk(out, "IEND", ByteArray(0))
    }

    private fun chunk(out: DataOutputStream, kind: String, data: ByteArray) {
        val name = kind.toByteArray(Charsets.US_ASCII)
        val crc = CRC32().apply { update(name); update(data) }
        out.writeInt(data.size)
        out.write(name)
        out.write(data)
        out.writeInt(crc.value.toInt())
    }

    fun compare(a: Image, b: Image, tolerance: Int = 8): Comparison {
        val w = minOf(a.width, b.width)
        val h = minOf(a.height, b.height)
        val total = maxOf(a.width, b.width) * maxOf(a.height, b.height)
        val mask = BooleanArray(w * h)
        var different = total - w * h
        var worst = 0
        for (y in 0 until h) for (x in 0 until w) {
            val ap = (y * a.width + x) * 4
            val bp = (y * b.width + x) * 4
            var delta = 0
            for (c in 0..3) delta = maxOf(delta, abs(channel(a.rgba, ap + c) - channel(b.rgba, bp + c)))
            if (delta > tolerance) {
                different++
                mask[y * w + x] = true
                worst = maxOf(worst, delta)
            }
        }
        return Comparison(a.size, b.size, different, if (total == 0) 0.0 else different.toDouble() / total, worst, w, h, mask)
    }

    fun over(image: Image, rgb: Int): Image {
        val pixels = image.rgba.copyOf()
        val background = intArrayOf(rgb ushr 16 and 255, rgb ushr 8 and 255, rgb and 255)
        for (offset in pixels.indices step 4) {
            val alpha = channel(pixels, offset + 3)
            if (alpha == 255) continue
            for (c in 0..2) {
                pixels[offset + c] = ((channel(pixels, offset + c) * alpha + background[c] * (255 - alpha) + 127) / 255).toByte()
            }
            pixels[offset + 3] = 255.toByte()
        }
        return image.copy(rgba = pixels)
    }

    fun diffImage(a: Image, comparison: Comparison): Image {
        val (w, h) = comparison.width to comparison.height
        val out = ByteArray(w * h * 4)
        for (y in 0 until h) for (x in 0 until w) {
            val pixel = y * w + x
            val offset = pixel * 4
            if (comparison.mask[pixel]) {
                out[offset] = 255.toByte()
                out[offset + 2] = 255.toByte()
            } else {
                val i = (y * a.width + x) * 4
                val gray = (channel(a.rgba, i) * 30 + channel(a.rgba, i + 1) * 59 + channel(a.rgba, i + 2) * 11) / 100
                val dimmed = (255 - (255 - gray) / 3).toByte()
                repeat(3) { out[offset + it] = dimmed }
            }
            out[offset + 3] = 255.toByte()
        }
        return Image(w, h, out)
    }

    private fun channel(bytes: ByteArray, index: Int) = bytes[index].toInt() and 255
}
