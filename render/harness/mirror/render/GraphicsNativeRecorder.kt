package mirror.render

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Path as AndroidPath
import android.graphics.Typeface
import mirror.graphics.GraphicsFixtures
import java.io.DataOutputStream
import java.nio.ByteBuffer
import java.nio.file.Files
import java.nio.file.Path
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class GraphicsNativeRecorder {
    @Test
    fun record() {
        val out = System.getProperty("canvas.graphicsFixtures")?.takeIf(String::isNotEmpty)?.let { Path.of(it) } ?: return
        Files.createDirectories(out)
        val bitmap = Bitmap.createBitmap(96, 72, Bitmap.Config.ARGB_8888)
        try {
            // save(int) is hidden from the current Android SDK stubs but still part of native Canvas.
            val save = Canvas::class.java.getDeclaredMethod("save", Int::class.javaPrimitiveType)
            // The fixture uses the reference SDK's Path methods on projects compiling against older SDKs too.
            val canInterpolate = AndroidPath::class.java.getMethod("isInterpolatable", AndroidPath::class.java)
            val interpolate = AndroidPath::class.java.getMethod("interpolate", AndroidPath::class.java, Float::class.javaPrimitiveType, AndroidPath::class.java)
            val fixtures = GraphicsFixtures.run(
                { Canvas(bitmap) },
                { canvas, flags -> save.invoke(canvas, flags) as Int },
                { start, end, fraction, result ->
                    (canInterpolate.invoke(start, end) as Boolean) to (interpolate.invoke(start, end, fraction, result) as Boolean)
                },
            )
            Files.write(out.resolve("graphics.txt"), fixtures.map { (key, value) -> "$key\t$value" })
        } finally {
            bitmap.recycle()
        }
        recordFontMap(out.resolve("font-map.bin"))
    }

    private fun recordFontMap(out: Path) {
        @Suppress("UNCHECKED_CAST")
        val map = (Typeface::class.java.getMethod("getSystemFontMap").invoke(null) as Map<String, Typeface>).toSortedMap()
        val nativeInstance = Typeface::class.java.getMethod("getNativeInstance")
        val faces = map.values.map { nativeInstance.invoke(it) as Long }.toLongArray()
        val writeTypefaces = Typeface::class.java.getDeclaredMethod(
            "nativeWriteTypefaces", ByteBuffer::class.java, Int::class.javaPrimitiveType, LongArray::class.java,
        ).apply { isAccessible = true }
        val size = writeTypefaces.invoke(null, null, Int.SIZE_BYTES, faces) as Int
        val buffer = ByteBuffer.allocateDirect(Int.SIZE_BYTES + size)
        buffer.putInt(size)
        check(writeTypefaces.invoke(null, buffer, Int.SIZE_BYTES, faces) == size)
        val bytes = ByteArray(buffer.capacity()).also { buffer.position(0); buffer.get(it) }
        // Keep the recorded field length and alignment while replacing the JVM's asset directory.
        val paths = bytes.toString(Charsets.ISO_8859_1)
        val directory = Regex("""/[\w/.-]*robolectric-nativeruntime-assets/fonts-[0-9a-f]+/fonts/""")
        for (match in directory.findAll(paths)) {
            val system = "/system/fonts/".padStart(match.value.length, '/')
            system.toByteArray().copyInto(bytes, match.range.first)
        }
        DataOutputStream(Files.newOutputStream(out)).use { stream ->
            stream.write(bytes)
            for (name in map.keys) {
                val utf8 = name.toByteArray()
                stream.writeInt(utf8.size)
                stream.write(utf8)
            }
            stream.writeByte(0)
        }
    }
}
