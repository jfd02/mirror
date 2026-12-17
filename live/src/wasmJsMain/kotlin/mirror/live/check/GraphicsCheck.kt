package mirror.live.check

import android.graphics.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import mirror.graphics.GraphicsFixtures
import mirror.live.fetchText
import mirror.live.publishTextCheck
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.ImageInfo
import org.jetbrains.skia.impl.use
import kotlin.math.abs
import kotlin.math.max

/** Load the JVM recorder output from graphics.txt and publish the browser comparison. */
@Composable
fun GraphicsCheck() {
    LaunchedEffect(Unit) {
        val result = runCatching {
            val expected = checkNotNull(fetchText("graphics.txt")) { "Missing Robolectric graphics.txt" }
                .lineSequence().filter(String::isNotEmpty).associate { it.substringBefore('\t') to it.substringAfter('\t') }
            val actual = Bitmap().use { bitmap ->
                check(bitmap.allocPixels(ImageInfo(96, 72, ColorType.RGBA_8888, ColorAlphaType.PREMUL)))
                val canvas = Canvas(bitmap)
                try {
                    GraphicsFixtures.run(
                        { canvas },
                        { target, flags -> target.save(flags) },
                        { start, end, fraction, result ->
                            start.isInterpolatable(end) to start.interpolate(end, fraction, result)
                        },
                    )
                } finally {
                    canvas.release()
                }
            }
            val mismatches = (expected.keys union actual.keys).filter { key -> !matches(expected[key], actual[key]) }
            buildJsonObject {
                put("cases", expected.size)
                put("passed", expected.size - mismatches.size)
                put("mismatches", buildJsonArray {
                    for (key in mismatches) add(buildJsonObject {
                        put("case", key)
                        put("expected", expected[key])
                        put("actual", actual[key])
                    })
                })
            }
        }.getOrElse { failure -> buildJsonObject { put("error", failure.stackTraceToString()) } }
        publishTextCheck(result.toString())
    }
}

private fun matches(expected: String?, actual: String?): Boolean {
    if (expected == actual) return true
    if (expected == null || actual == null) return false
    val left = expected.split(',')
    val right = actual.split(',')
    return left.size == right.size && left.indices.all { index ->
        val a = left[index]
        val b = right[index]
        if (a == b) true else {
            val x = a.toFloatOrNull()
            val y = b.toFloatOrNull()
            x != null && y != null && abs(x - y) <= max(0.00001f, abs(x) * 0.000001f)
        }
    }
}
