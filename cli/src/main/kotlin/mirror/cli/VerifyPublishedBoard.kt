package mirror.cli

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.io.path.*

internal object VerifyPublishedBoard {
    private data class Source(val name: String, val assets: JsonObject, val alternate: Boolean = false,
                              val still: Boolean = false, val screen: Pair<Int, Int>? = null)

    fun run(app: App, only: String, timeout: Double, threshold: Double, saveImages: Boolean, development: Boolean) {
        val current = app.boardDir / ".current"
        val site = when {
            current.isDirectory() -> current.toRealPath()
            (app.boardDir / "manifest.json").isRegularFile() -> app.boardDir
            development -> Board.build(app, development = true)
            else -> fail("No published board. Run mirror board ${app.name}")
        }
        val manifest = (site / "manifest.json").readJson().obj
        val previews = manifest.obj("previews")
        val filter = only.takeIf { it.isNotEmpty() }?.toRegex()
        val ref = app.renderOutput?.let { render ->
            (render / "index.json").readJson().obj.arr("previews").associate { it.obj.str("id") to it.obj }
        } ?: previews.mapValues { it.value.obj }
        val shots = app.renderOutput?.resolve("shots") ?: site / "shots"
        val out = (app.out / "verify-board").createDirectories()
        val imageDir = out / "saved"
        if (imageDir.isDirectory()) imageDir.removeTree()
        val sources = listOf(
            Source("picture", manifest.obj("pictures")),
            Source("display-picture", manifest.obj("displayPictures")),
            Source("display-still", manifest.obj("displayStills"), still = true),
            Source("alternate-picture", manifest.obj("alternatePictures"), alternate = true),
            Source("alternate-still", manifest.obj("alternateStills"), alternate = true, still = true),
        ) + manifest.obj("devices").flatMap { (device, value) ->
            val index = value.obj.str("index")
            if (index.isEmpty()) return@flatMap emptyList()
            val size = value.obj.arr("screen")
            val screen = size[0].str.toInt() to size[1].str.toInt()
            val records = (site / index).readJson().obj
            listOf(Source("$device-picture", JsonObject(records.filterKeys { !it.startsWith("~") }), screen = screen),
                Source("$device-alternate", JsonObject(records.filterKeys { it.startsWith("~") }), alternate = true, screen = screen))
        }
        val pairs = manifest.arr("tiles").flatMap { tile ->
            val variants = tile.obj.obj("variants")
            if (variants.size != 2) emptyList()
            else variants.values.map { id -> id.str to variants.values.first { it != id }.str }
        }.toMap()
        val pictureDir = site / "pictures" / manifest.str("pictureBuild")
        val rows = sources.flatMap { source ->
            val assets = source.assets.filterKeys { filter == null || filter.containsMatchIn(it.removePrefix("~")) }
            if (assets.isEmpty()) return@flatMap emptyList()
            val comparable = assets.keys.filter { key ->
                val id = key.removePrefix("~")
                val match = if (source.alternate) pairs[id] else id
                val metadata = match?.let(ref::get)
                metadata != null && metadata.str("error").isEmpty() && (shots / "$match.png").isRegularFile() &&
                    (source.screen == null || BoardDevices.matches(metadata, source.screen.first, source.screen.second))
            }.toSet()
            fun audit(key: String, asset: JsonObject, capture: (() -> Verify.BoardImages)?): Map<String, Any?> {
                val id = key.removePrefix("~")
                val reference = if (source.alternate) pairs[id] else id
                val meta = previews[id]?.obj
                val night = (meta?.bool("night") == true) xor source.alternate
                val row = linkedMapOf<String, Any?>("id" to id, "source" to source.name, "theme" to if (night) "dark" else "light")
                if (key !in comparable) return row + ("status" to "no-jvm-render")
                val background = if (night) 0x18181b else 0xededf0
                return try {
                    val freshCapture = capture?.let { runCatching(it) }
                    val images = if (source.still) freshCapture?.getOrNull() else freshCapture?.getOrThrow()
                    val saved = if (source.still) {
                        val png = (pictureDir / asset.str("full")).normalize()
                        check(png.startsWith(pictureDir) && png.isRegularFile()) { "Published PNG is missing" }
                        Png.read(png)
                    } else {
                        Png.read(checkNotNull(images?.saved) { "Published picture could not be decoded" })
                    }
                    val composed = Png.over(saved, background)
                    val jvm = Png.over(Png.read(shots / "$reference.png"), background)
                    val cmp = Png.compare(jvm, composed, Verify.TOLERANCE)
                    val changed = ref[reference]?.bool("nondeterministic") == true
                    row += mapOf("jvm" to cmp.size, "live" to cmp.other, "ratio" to cmp.ratio, "max" to cmp.max,
                        "status" to when {
                            changed -> "nondeterministic"
                            cmp.ratio > threshold -> "differs"
                            else -> "match"
                        })
                    if (images != null) {
                        val fresh = Png.over(Png.read(images.direct), background)
                        row["freshRatio"] = Png.compare(fresh, composed, Verify.TOLERANCE).ratio
                    }
                    freshCapture?.exceptionOrNull()?.let { row["freshError"] = it.message }
                    if (source.still) row["deferredPhotos"] = asset.arr("photos").size
                    if (cmp.ratio > threshold && saveImages) {
                        val folder = (imageDir / source.name).createDirectories()
                        Png.write(folder / "$id.png", composed)
                        Png.write(folder / "$id-diff.png", Png.diffImage(jvm, cmp))
                    }
                    row
                } catch (failure: Exception) {
                    row + mapOf("status" to "live-error", "note" to failure.message)
                }
            }

            if (comparable.isEmpty()) assets.map { (id, asset) -> audit(id, asset.obj, null) }
            else {
                val ids = assets.keys.map { it.removePrefix("~") }
                val pictures = if (source.still) emptyMap() else assets.mapKeys { it.key.removePrefix("~") }
                val metadata = if (!source.alternate) previews else previews.mapValues { (id, value) ->
                    if (id !in ids) value else JsonObject(value.obj + ("night" to JsonPrimitive(!value.obj.bool("night"))))
                }
                val auditManifest = manifest + mapOf("pictures" to pictures, "previews" to metadata,
                    "packedCheck" to true, "transparentChecks" to ids)
                Verify.StaticServer(site, manifestData = json(auditManifest, compact = true).encodeToByteArray()).use { server ->
                    Verify.Browser().use { browser ->
                        val board = Verify.BoardCapture(browser, server.base, timeout, source.name != "picture")
                        assets.map { (id, asset) -> audit(id, asset.obj) { board.capture(browser, id.removePrefix("~"), timeout) } }
                    }
                }
            }
        }
        val ordered = rows.sortedWith(compareBy({ rank(it["status"]) }, { -(it["ratio"] as? Double ?: 0.0) }))
        val counts = ordered.groupingBy { it.getValue("status") }.eachCount()
        val summary = ordered.distinctBy { it["id"] }
        (out / "verify.json").writeText(json(mapOf("app" to app.name, "publication" to site.name, "threshold" to threshold,
            "tolerance" to Verify.TOLERANCE, "counts" to counts, "previews" to summary, "frames" to ordered), indent = 1))
        (out / "verify.md").writeText(buildString {
            appendLine("# Published board vs JVM")
            appendLine()
            appendLine("${app.name} · ${site.name} · threshold ${percent(threshold, 2)}")
            appendLine()
            appendLine(counts.entries.joinToString(" · ") { "${it.key}: ${it.value}" })
            appendLine()
            appendLine("| Preview | Asset | Theme | JVM difference | Fresh draw difference | Status |")
            appendLine("|---|---|---|---:|---:|---|")
            for (row in ordered) {
                fun ratio(key: String) = (row[key] as? Double)?.let { percent(it, 3) }.orEmpty()
                appendLine("| `${row["id"]}` | ${row["source"]} | ${row["theme"]} | ${ratio("ratio")} | ${ratio("freshRatio")} | ${row["status"]} |")
            }
        })
        ordered.filter { (it["ratio"] as? Double ?: 0.0) > threshold }.forEach {
            println("${percent(it["ratio"] as Double, 3)}  ${it["id"]}  ${it["source"]}  ${it["theme"]}")
        }
        println(json(counts))
    }

    private fun rank(status: Any?) = listOf("differs", "live-error", "nondeterministic", "no-jvm-render", "match").indexOf(status)
}
