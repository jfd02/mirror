package mirror.cli

import com.sun.net.httpserver.HttpExchange
import kotlinx.serialization.json.Json
import java.net.URLDecoder
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import kotlin.io.path.*

internal object BoardPictures {
    // Change this when recordings or their packaging are no longer compatible with a previous build.
    private const val FORMAT = 13
    fun cacheKey(buildHash: String) = "$buildHash-$FORMAT"

    // Recording and independent replay validation share the browser budget.
    private val slots = java.util.concurrent.Semaphore(Verify.DEFAULT_WORKERS, true)
    internal fun <T> withBrowserSlot(block: () -> T): T {
        slots.acquire()
        try { return block() } finally { slots.release() }
    }

    fun build(out: Path, manifest: Path, page: Map<String, Any?>, tiles: List<Board.Tile>,
              ids: List<String>, buildHash: String, groups: List<Pair<List<String>, List<String>>>): Map<String, Any?> {
        val original = manifest.readJson().obj
        val singles = tiles.filter { it.entries.size == 1 }.map { it.p.str("id") }.toSet()
        val sources = declared(out, manifest, page, tiles, ids, buildHash)
        val key = sources.getValue("key") as String
        val dest = out / "pictures" / key
        val checked = (dest / "index.json").readJson().obj
        val planText = json(sources + mapOf("groups" to groups.map { it.toList() }, "single" to singles.toList()), compact = true)
        val packed = dest / ("features-" + digest(planText.encodeToByteArray()) + ".json")
        if (!packed.isRegularFile()) {
            val plan = Files.createTempFile(out, ".packs-", ".json")
            try {
                plan.writeText(planText)
                val previous = previousPictures(out)
                runChecked(listOf("node", (REPO / "tools/board-assets.mjs").toString(), "features", dest.toString(), plan.toString()) +
                    listOfNotNull(previous?.toString()))
                Files.move(plan, packed, StandardCopyOption.ATOMIC_MOVE)
                packed.toFile().setReadable(true, false)
            } finally {
                plan.deleteIfExists()
            }
        }
        val recordings = packed.readJson().obj
        val pictures = recordings.obj("pictures")
        val errors = recordings.obj("errors")
        val fallback = recordings.obj("unrecorded")
        println("pictures: ${pictures.size} saved, ${errors.size} failed, ${fallback.size} require a direct draw")
        return mapOf("pictureBuild" to key, "onDemandPictures" to true, "pictures" to pictures, "recordingErrors" to errors,
            "imageDependent" to checked.arr("imageDependent").strings, "recordingFallbacks" to fallback, "alternatePictures" to recordings.obj("alternatePictures"),
            "displayPictures" to recordings.obj("displayPictures"), "stills" to recordings.obj("stills"),
            "captureFallbacks" to checked.obj("stills").mapValues { (_, file) -> "$key/${file.str}" },
            "devicePictures" to recordings.obj("devices")) +
            BoardStills.build(out, manifest, original, dest, recordings)
    }

    private fun declared(out: Path, manifest: Path, page: Map<String, Any?>, tiles: List<Board.Tile>,
                         ids: List<String>, buildHash: String): Map<String, Any?> {
        val key = record(out, manifest, ids, buildHash)
        val dest = out / "pictures" / key
        val checked = (dest / "index.json").readJson().obj
        val live = ids.toSet()
        fun display(subset: List<Board.Tile>): String? {
            if (subset.isEmpty()) return null
            val metadata = subset.flatMap { it.entries }.filter { it.str("id") in live }.associate { p ->
                p.str("id") to p
            }
            val digest = digest(metadata.keys.joinToString("\n").encodeToByteArray())
            val start = tick()
            manifest.writeText(json(page + mapOf("tiles" to subset.map { it.fields }, "previews" to metadata,
                "live" to metadata.keys.toList()), compact = true))
            val result = record(out, manifest, metadata.keys.toList(), "$buildHash-display-$digest", true)
            println("pictures: display ${metadata.size} in ${elapsed(start)}s")
            return result
        }
        // Coil can return the inspection placeholder before its drawable
        // resolves. Wait for these local models in the display pass only.
        // A placeholder may itself fail the serialization check. Give the
        // resolved drawable the same independent, zero-tolerance check.
        // A live-only preview without a serializable picture has no JVM
        // thumbnail either. Include its direct draw in the overview atlas
        // so fitting the sheet doesn't boot the app for a single tiny tile.
        val displayIds = checked.obj("pictures").filterValues { it.obj.bool("localModel") }.keys +
            checked.obj("unrecorded").keys
        val display = display(tiles.mapNotNull { original ->
            val entries = original.entries.filter { it.str("id") in displayIds }
            if (entries.isEmpty()) null else Board.Tile(entries).also { tile ->
                for (field in listOf("x", "y", "w", "h")) tile.fields[field] = original.fields[field]
            }
        })
        return mapOf("key" to key, "display" to display)
    }

    private fun digest(data: ByteArray): String = java.util.HexFormat.of().formatHex(
        java.security.MessageDigest.getInstance("SHA-256").digest(data))

    private fun previousPictures(out: Path, packaged: Boolean = false): Path? {
        val board = out.parent / "board/.current"
        val hash = (board / "live/registry.json").takeIf { it.isRegularFile() }?.readJson()?.obj?.str("buildHash")
            ?: return null
        return if (packaged) (out.parent / "board-cache").children().firstOrNull {
            it.name.startsWith("$hash-display-") && it.name.endsWith("-$FORMAT") && (it / "index.json").isRegularFile()
        } else board / "pictures" / cacheKey(hash)
    }

    internal fun record(out: Path, manifest: Path, ids: List<String>, buildHash: String, packaged: Boolean = false): String {
        val key = cacheKey(buildHash)
        val root = (out / "pictures").createDirectories()
        // Only the final per-theme packs, shared assets and overview atlases
        // belong in a portable board. Cache staging pictures and PNGs outside.
        val dest = if (packaged) (out.parent / "board-cache").createDirectories() / key else root / key
        val index = dest / "index.json"
        val original = manifest.readJson().obj
        val selected = ids.toSet()
        val metadata = original.obj("previews").filterKeys { it in selected }.mapValues { (_, preview) ->
            preview.obj.filterKeys { it !in setOf("atlas", "hash", "ms", "line", "calls", "elements", "error") }
        }
        val input = digest(json(listOf(ids, metadata, ids.filter { (out / "shots/$it.png").isRegularFile() }),
            compact = true).encodeToByteArray())
        if (index.isRegularFile() && (dest / "input").takeIf { it.isRegularFile() }?.readText() != input) dest.removeTree()
        if (!index.isRegularFile()) {
            val stage = Files.createTempDirectory(root, ".record-")
            try {
                val raw = (stage / "raw").createDirectory()
                val idsByName = ids.withIndex().associate { it.value to it.index.toString() }
                val results = ConcurrentHashMap<String, Map<String, Any?>>()
                val imageDependent = mutableSetOf<String>()
                val errors = linkedMapOf<String, Any?>()
                val unrecorded = linkedMapOf<String, Any?>()
                // Bound Skia's Wasm heap while serializing large pictures. Each browser
                // sees only its assigned variants. The final pack still follows tile order.
                fun capture(batch: List<String>) {
                    val inputFile = Files.createTempFile(out, ".capture-", ".json")
                    val report = try {
                        val selectedIds = batch.toSet()
                        val tiles = original.arr("tiles").mapNotNull { tile ->
                            val variants = tile.obj.obj("variants").filterValues { it.str in selectedIds }
                            if (variants.isEmpty()) null else tile.obj + ("variants" to variants)
                        }
                        val previews = original.obj("previews").filterKeys { it in selectedIds }
                        inputFile.writeText(json(original + mapOf("tiles" to tiles, "previews" to previews, "live" to batch),
                            compact = true))
                        withBrowserSlot {
                            Verify.StaticServer(out, inputFile) { exchange -> save(exchange, raw, idsByName, results) }.use { server ->
                                recordBatch(server.base, packaged)
                            }
                        }
                    } catch (failure: Exception) {
                        // Bitmap-heavy batches can exhaust the browser heap. Retry
                        // their previews in fresh, smaller browsers before failing.
                        if (batch.size <= 1 || Thread.currentThread().isInterrupted) throw failure
                        println("pictures: splitting ${batch.size} after ${failure.message}")
                        for (id in batch) results.remove(id)
                        batch.chunked((batch.size + 1) / 2).forEach(::capture)
                        return
                    } finally {
                        inputFile.deleteIfExists()
                    }
                    synchronized(errors) {
                        imageDependent += report.arr("imageDependent").strings
                        errors += report.obj("errors")
                        unrecorded += report.obj("unrecorded")
                        println("pictures: processed ${results.size + errors.size + unrecorded.size}/${ids.size} previews")
                    }
                }
                Executors.newVirtualThreadPerTaskExecutor().use { workers ->
                    ids.chunked(Verify.PICTURE_BATCH).map { batch -> workers.submit { capture(batch) } }.forEach { it.get() }
                }
                check(ids.all { results.containsKey(it) || it in errors || it in unrecorded }) { "Board recorder omitted preview IDs" }
                val captures = ids.mapNotNull { results[it] }
                (stage / "captures.json").writeText(json(mapOf(
                    "imageDependent" to imageDependent.sorted(), "pictures" to captures,
                    "errors" to errors, "unrecorded" to unrecorded,
                ), compact = true))
                val previous = previousPictures(out, packaged)
                runChecked(listOf("node", (REPO / "tools/board-assets.mjs").toString(), "pack", stage.toString()) +
                    listOfNotNull(previous?.toString()))
                raw.removeTree()
                (stage / "captures.json").deleteExisting()
                validate(out, manifest, stage, packaged)
                (stage / "input").writeText(input)
                stage.toFile().setReadable(true, false)
                stage.toFile().setExecutable(true, false)
                if (!dest.exists()) Files.move(stage, dest, StandardCopyOption.ATOMIC_MOVE)
            } finally {
                stage.removeTree()
            }
        }
        return dest.relativeTo(root).toString()
    }

    private fun recordBatch(base: String, packaged: Boolean) = Verify.Browser().use { browser ->
        browser.call("Page.addScriptToEvaluateOnNewDocument", true, mapOf("source" to """
            window.boardExport = { errors: {}, unrecorded: {}, imageDependent: [] };
            window.addEventListener("error", e => {
                if (e.error instanceof WebAssembly.RuntimeError) window.boardExport.errors[""] = e.message;
            });
            window.boardNotice = (id, state, message) => {
                // A native allocation failure poisons subsequent captures in this browser.
                if (message.startsWith("Aborted(")) window.boardExport.errors[""] = message;
                if (state === "image-dependent") window.boardExport.imageDependent.push(id);
                if (state === "error") window.boardExport.errors[id] = message;
                if (state === "unrecorded") window.boardExport.unrecorded[id] = message;
            };
        """.trimIndent()))
        browser.navigate(base + "/live/index.html?board=1&record=1&images=" + if (packaged) "packaged" else "off")
        val started = tick()
        while (browser.eval("String(window.boardExportDone === true)", timeout = 30) != "true") {
            val fatal = browser.eval("window.boardExport?.errors[''] || ''", timeout = 10)
            if (fatal.isNotEmpty()) fail("Board recorder: $fatal")
            if (elapsed(started) > 900) fail("Timed out recording the board")
            Thread.sleep(100)
        }
        val report = Json.parseToJsonElement(browser.eval("JSON.stringify(window.boardExport)")).obj
        check("" !in report.obj("errors")) { "Board recorder: ${report.obj("errors").str("")}" }
        report
    }

    // Use a different browser and the real pack reader. The exporter's round trip alone
    // cannot catch a scene that settles differently when composed on its own.
    private fun validate(out: Path, manifest: Path, stage: Path, packaged: Boolean) {
        val index = stage / "index.json"
        val packed = index.readJson().obj
        val pictures = packed.obj("pictures")
        // The validator already draws these. Keep a capture for comparisons when a reference is missing.
        val stills = (pictures.keys + packed.obj("unrecorded").keys).filterTo(mutableSetOf()) {
            packaged || !(out / "shots/$it.png").isRegularFile()
        }
        if (pictures.isEmpty() && stills.isEmpty()) return
        val paths = ConcurrentHashMap<String, String>()
        val checkManifest = manifest.readJson().obj + mapOf("pictures" to pictures, "pictureBuild" to stage.name, "packedCheck" to true,
            "transparentChecks" to stills.sorted())
        manifest.writeText(json(checkManifest, compact = true))
        println("pictures: checking ${pictures.size} packed replays against fresh draws")
        val rejected = Verify.StaticServer(out, manifest).use { server ->
            Verify.checkRecordings(server.base, pictures, packaged, stills) { id, png ->
                val hash = java.security.MessageDigest.getInstance("SHA-256").digest(png)
                val name = java.util.HexFormat.of().formatHex(hash) + ".png"
                (stage / name).writeBytes(png)
                paths[id] = name
            }
        }
        if (rejected.isNotEmpty() || paths.isNotEmpty()) {
            val checked = packed + mapOf("stills" to paths.toSortedMap(), "pictures" to pictures - rejected.keys,
                "unrecorded" to packed.obj("unrecorded") + rejected)
            index.writeText(json(checked, compact = true))
        }
    }

    private fun save(exchange: HttpExchange, raw: Path, ids: Map<String, String>,
                     results: MutableMap<String, Map<String, Any?>>) = exchange.use {
        val args = exchange.requestURI.rawQuery.orEmpty().split('&').associate {
            it.substringBefore('=') to URLDecoder.decode(it.substringAfter('=', ""), Charsets.UTF_8)
        }
        val id = args["id"].orEmpty()
        val file = ids[id]
        if (exchange.requestMethod != "POST" || file == null) {
            exchange.sendResponseHeaders(400, -1)
            return@use
        }
        try {
            val entry = linkedMapOf<String, Any?>("id" to id, "file" to file,
                "w" to args.getValue("w").toDouble(), "h" to args.getValue("h").toDouble(),
                "density" to args.getValue("density").toDouble(), "gpu" to args.getValue("gpu").toBooleanStrict(),
                "fonts" to args.getValue("fonts"),
                "drawables" to args["drawables"].orEmpty().split(',').filter { it.startsWith("drawable") },
                "localModel" to args["localModel"].toBoolean(),
                "remote" to args["remote"].toBoolean(),
                "settle" to args.getValue("settle").toDouble(), "draw" to args.getValue("draw").toDouble(),
                "serialize" to args.getValue("serialize").toDouble())
            (raw / file).outputStream().use { exchange.requestBody.copyTo(it) }
            results[id] = entry
            exchange.sendResponseHeaders(204, -1)
        } catch (_: Exception) {
            exchange.sendResponseHeaders(500, -1)
        }
    }
}
