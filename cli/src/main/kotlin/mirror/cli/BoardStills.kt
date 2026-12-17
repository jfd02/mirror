package mirror.cli

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.net.URI
import java.nio.file.Path
import java.security.MessageDigest
import java.util.HexFormat
import javax.imageio.ImageIO
import kotlin.io.path.*

// Direct Compose draws for previews with deferred photos or without a replayable picture.
internal object BoardStills {
    fun build(out: Path, manifest: Path, original: JsonObject, dest: Path, recordings: JsonObject): Map<String, Any> {
        val pictures = recordings.obj("displayPictures")
        val items = mutableMapOf<String, Any>()
        for ((id, path) in recordings.obj("stills")) {
            if (id !in pictures) items[id] = save(dest, (out / "pictures" / path.str).readBytes())
        }
        val remote = (recordings.obj("pictures") + pictures).filterValues { it.obj.bool("remote") }.keys
        if (remote.isNotEmpty()) {
            val cache = (out.parent / "board-cache").createDirectories() / (dest.name + "-display-photos-v2.json")
            val cached = cache.takeIf { it.isRegularFile() }?.readJson()?.obj
            if (cached != null && cached.values.all {
                    (dest / it.obj.str("full")).isRegularFile() && (dest / it.obj.str("small")).isRegularFile()
                }) {
                items.putAll(cached)
            } else {
                manifest.writeText(json(original, compact = true))
                val assets = Verify.StaticServer(out, manifest).use { probe(it.base, remote, dest) }
                Board.publish(cache, assets)
                items.putAll(assets)
            }
        }
        return mapOf("displayStills" to items)
    }

    private fun probe(base: String, ids: Set<String>, dest: Path): Map<String, Any> = buildMap {
        for (batch in ids.chunked(Verify.PICTURE_BATCH)) Verify.Browser().use { browser ->
            browser.call("Page.addScriptToEvaluateOnNewDocument", true, mapOf("source" to """
                globalThis.photoUrls = [];
                globalThis.boardPhotoMarker = url => (0xff12ed00 + photoUrls.push(url) - 1) | 0;
            """.trimIndent()))
            val checker = Verify.BoardCapture(browser, base, 30.0, true)
            for (id in batch) try {
                // Find the clipped photo regions without fetching remote images at build time.
                browser.eval("photoUrls.length = 0; globalThis.__canvasBoardPhoto = boardPhotoMarker")
                val mask = try {
                    ImageIO.read(checker.capture(browser, id, 30.0).direct.inputStream())
                } finally {
                    browser.eval("globalThis.__canvasBoardPhoto = null")
                }
                val urls = Json.parseToJsonElement(browser.eval("JSON.stringify(photoUrls)")).jsonArray.strings
                // A legacy live bundle has no probe. Never publish the
                // capture server's temporary resource URLs or credentials.
                if (urls.isEmpty() || urls.any { url ->
                        url.startsWith(base) || runCatching { URI(url).userInfo != null }.getOrDefault(true)
                    }) continue
                val regions = regions(mask, urls)
                if (regions.isEmpty()) continue
                // Draw the saved still with the usual inspection painters. The canvas replaces
                // each placeholder when its deferred photo finishes loading.
                val still = save(dest, checker.capture(browser, id, 30.0).direct)
                put(id, if (still["width"] == mask.width && still["height"] == mask.height) {
                    still + ("photos" to regions)
                } else still)
            } catch (error: IllegalStateException) {
                println("pictures: keeping live images for $id ($error)")
            }
        }
    }

    // Keep the clip (including rounded corners) as runs of identical scanlines.
    private fun regions(image: BufferedImage, urls: List<String>): List<Map<String, Any>> {
        val rects = urls.map { mutableListOf<IntArray>() }
        val row = IntArray(image.width)
        for (y in 0 until image.height) {
            image.getRGB(0, y, row.size, 1, row, 0, row.size)
            var x = 0
            while (x < row.size) {
                val start = x++
                val color = row[start]
                val runs = rects.getOrNull(color - 0xff12ed00.toInt()) ?: continue
                while (x < row.size && row[x] == color) x++
                if (x - start < 3) continue
                val last = runs.lastOrNull()
                if (last != null && last[0] == start && last[2] == x - start && last[1] + last[3] == y) last[3]++
                else runs += intArrayOf(start, y, x - start, 1)
            }
        }
        return rects.mapIndexedNotNull { i, runs ->
            if (runs.isEmpty()) null else mapOf("url" to urls[i], "clip" to runs.map { it.toList() })
        }
    }

    private fun save(dest: Path, bytes: ByteArray): Map<String, Any> {
        val name = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)) + ".png"
        val full = dest / name
        if (!full.exists()) full.writeBytes(bytes)
        val image = ImageIO.read(bytes.inputStream())
        val small = dest / ("small-" + name)
        if (!small.exists()) {
            val reduced = BufferedImage(maxOf(1, image.width / 4), maxOf(1, image.height / 4), BufferedImage.TYPE_INT_ARGB)
            val g = reduced.createGraphics()
            try {
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR)
                g.drawImage(image, 0, 0, reduced.width, reduced.height, null)
            } finally {
                g.dispose()
            }
            ImageIO.write(reduced, "png", small.toFile())
        }
        return mapOf("full" to full.name, "small" to small.name, "width" to image.width, "height" to image.height)
    }
}
