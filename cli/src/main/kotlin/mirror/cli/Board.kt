package mirror.cli

import kotlinx.serialization.json.JsonObject
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.nio.file.Path
import java.util.UUID
import kotlin.io.path.*

internal object Board {
    private val STATIC = REPO / "board/static"
    private val SERVER = REPO / "board/server"
    private const val ATLAS_SIZE = 2048
    private const val PAD = 56.0
    private const val GAP = 144.0
    private const val HEADER = 128.0

    internal class Tile(val entries: List<JsonObject>) {
        val p = entries.first()
        val variants = entries.associate { (if (it.bool("night")) "dark" else "light") to it.str("id") }
        val fields = linkedMapOf<String, Any?>("variants" to variants, "class" to p["class"],
            "method" to p["method"], "file" to p["file"], "line" to p["line"], "label" to p.str("name"))
    }

    // Match configuration, not bitmap size or hash. Pair by occurrence so even
    // repeated annotations contribute exactly one ID per declared configuration.
    private val themeWords = Regex("""(?i)\b(?:day|night|light|dark|default)(?:[ _-]*(?:theme|mode))?\b""")
    private val emptyQualifier = Regex("""\(\s*\)|\[\s*]""")
    private fun pairLabel(label: String) = emptyQualifier.replace(themeWords.replace(label, ""), "").trim()
    // Android resolves an undefined UI mode type (0) as UI_MODE_TYPE_NORMAL (1), so @Preview without a uiMode pairs with
    // one that sets UI_MODE_NIGHT_YES or UI_MODE_TYPE_NORMAL.
    private fun pairMode(uiMode: Int) = (uiMode and 0x30.inv()).let { if (it and 0x0F == 0) it or 1 else it }
    private fun pairKey(p: JsonObject): List<Any?> =
        listOf("class", "method", "previewIndex", "fontScale", "widthDp", "heightDp", "locale", "device",
            "showBackground", "backgroundColor", "showSystemUi", "wallpaper", "apiLevel").map { p[it] } +
            listOf(pairMode(p.int("uiMode")), pairLabel(p.str("group")), pairLabel(p.str("name")))

    // Preview id to the diagnostic of a stub that replaced the preview function itself. Stub keys end in
    // "fun <method>(<parameters>)@<line>", and preview functions take no parameters.
    internal fun wholePreviewStubs(previews: List<JsonObject>, stubbed: JsonObject?): Map<String, String> {
        if (stubbed.isNullOrEmpty()) return emptyMap()
        return previews.mapNotNull { p ->
            val stubs = stubbed[p.str("file")] as? JsonObject ?: return@mapNotNull null
            val own = "fun ${p.str("method")}("
            stubs.entries.firstOrNull { (key) -> key.substringAfterLast(" › ").startsWith(own) }
                ?.let { (_, why) -> p.str("id") to why.str }
        }.toMap()
    }

    internal fun buildTiles(previews: List<JsonObject>) = previews.sortedWith(compareBy(
        { it.str("file").ifEmpty { it.str("class") }.lowercase() }, { it.str("class") },
        { it.int("line") }, { it.str("method") }, { it.int("previewIndex") }, { it.str("locale") }, { it.str("device") },
        { it.int("widthDp") }, { it.int("heightDp") }, { it.str("fontScale").toDoubleOrNull() ?: 1.0 },
        { it.bool("night") }, { it.str("id") }
    )).groupBy(::pairKey).values.flatMap { group ->
        val (dark, light) = group.partition { it.bool("night") }
        List(maxOf(light.size, dark.size)) { i -> Tile(listOfNotNull(light.getOrNull(i), dark.getOrNull(i))) }
    }

    // Each function gets one row. Compute local offsets before shelving whole sections.
    internal fun layout(tiles: List<Tile>, live: Set<String>): List<Map<String, Any?>> {
        val files = tiles.groupBy { it.p.str("file").ifEmpty { it.p.str("class") } }
        val sizes = files.mapValues { (_, items) ->
            var y = HEADER + PAD
            var width = 620.0
            // Each parameter value is a distinct invocation. Keep all of its device,
            // scale and theme variants together, even when a provider has 50+ samples.
            val rows = items.groupBy { it.p.str("class") to it.p.str("method") }.values.flatMap { function ->
                val samples = function.groupBy { it.p.int("previewIndex") }.values
                val perLine = maxOf(1, 12 / samples.maxOf { it.size })
                samples.chunked(perLine).map { it.flatten() }
            }
            for (row in rows) {
                var x = PAD
                var height = 0.0
                for (tile in row) {
                    fun extent(i: Int, key: String, fallback: Int) = tile.entries.maxOf { p ->
                        val size = p.arr("size")
                        val screen = if (size.isEmpty() && p.str("id") in live) Verify.screen.find(p.str("qualifiers")) else null
                        size.getOrNull(i).str.toDoubleOrNull()?.takeIf { it > 0 }
                            ?: p.int(key).takeIf { it > 0 }?.toDouble()
                            ?: screen?.groupValues?.get(i + 1)?.toDoubleOrNull() ?: fallback.toDouble()
                    }
                    val w = extent(0, "widthDp", 200)
                    val h = extent(1, "heightDp", 120)
                    tile.fields.putAll(mapOf("x" to x, "y" to y, "w" to w, "h" to h))
                    x += w + PAD
                    height = maxOf(height, h)
                }
                width = maxOf(width, x)
                y += height + 96
            }
            width to y - 96 + PAD
        }
        // Try a fixed range of shelf widths. A single very tall sheet can make
        // the area estimate too narrow, especially on All. Preserve source order.
        val area = sizes.values.sumOf { (w, h) -> (w + GAP) * (h + GAP) }
        val wrap = (5..36).map { kotlin.math.sqrt(area * it / 4) }.minBy { limit ->
            var width = 0.0
            var height = 0.0
            var row = 0.0
            var widest = 0.0
            for ((w, h) in sizes.values) {
                if (width > 0 && width + w > limit) {
                    height += row + GAP
                    row = 0.0
                    width = 0.0
                }
                widest = maxOf(widest, width + w)
                width += w + GAP
                row = maxOf(row, h)
            }
            maxOf(widest / 1.6, height + row)
        }
        var x = 0.0
        var y = 0.0
        var rowHeight = 0.0
        var row = 0
        var col = 0
        return files.map { (key, items) ->
            val (w, h) = sizes.getValue(key)
            if (x > 0 && x + w > wrap) {
                x = 0.0
                y += rowHeight + GAP
                rowHeight = 0.0
                col = 0
                row++
            }
            val title = key.substringAfterLast("/src/main/java/").substringAfterLast("/src/main/kotlin/")
            val section = linkedMapOf("title" to title, "file" to key.takeIf { '/' in it },
                "x" to x, "y" to y, "w" to w, "h" to h, "header" to HEADER, "color" to (row * 3 + col) % 8)
            for (tile in items) {
                tile.fields["x"] = x + (tile.fields["x"] as Double)
                tile.fields["y"] = y + (tile.fields["y"] as Double)
            }
            x += w + GAP
            col++
            rowHeight = maxOf(rowHeight, h)
            section
        }
    }

    private data class Micro(val id: String, val width: Int, val height: Int, val pixels: ByteArray)
    private class Atlas {
        val pixels = ByteArray(ATLAS_SIZE * ATLAS_SIZE * 4)
        var used = 0
    }

    private fun packAtlases(previews: List<JsonObject>, renderDir: Path, out: Path,
                            placements: MutableMap<String, Map<String, Int>>) {
        val items = previews.mapNotNull { preview ->
            val size = preview.arr("micro")
            val id = preview.str("id")
            val file = renderDir / "micro/$id.rgba"
            if (size.isNotEmpty() && file.exists()) Micro(id, size[0].int, size[1].int, file.readBytes()) else null
        }
        packMicros(items, out, placements)
    }

    private fun packMicros(items: List<Micro>, out: Path, placements: MutableMap<String, Map<String, Int>>) {
        if (items.isEmpty()) return
        val base = (placements.values.maxOfOrNull { it.getValue("i") } ?: -1) + 1
        val atlases = mutableListOf<Atlas>()
        var x = 0
        var y = 0
        var shelf = 0
        for ((id, w, h, pixels) in items.sortedByDescending { it.height }) {
            if (x + w > ATLAS_SIZE) {
                x = 0
                y += shelf + 1
                shelf = 0
            }
            if (atlases.isEmpty() || y + h > ATLAS_SIZE) {
                atlases += Atlas()
                x = 0
                y = 0
                shelf = 0
            }
            val atlas = atlases.last()
            for (row in 0 until h) {
                val offset = ((y + row) * ATLAS_SIZE + x) * 4
                pixels.copyInto(atlas.pixels, offset, row * w * 4, (row + 1) * w * 4)
            }
            placements[id] = linkedMapOf("i" to base + atlases.lastIndex, "x" to x, "y" to y, "w" to w, "h" to h)
            x += w + 1
            shelf = maxOf(shelf, h)
            atlas.used = maxOf(atlas.used, y + h)
        }
        atlases.forEachIndexed { index, atlas ->
            val h = maxOf(1, atlas.used)
            Png.write(out / "atlas-${base + index}.png", Png.Image(ATLAS_SIZE, h, atlas.pixels))
        }
    }

    // At fitted scale a page may show hundreds of screens. Reuse the
    // checker's fresh draws at the same 1/8 dp resolution as render/micro.
    private fun micro(id: String, path: Path): Micro {
        // Read only the samples required for the overview. Allocating a full
        // 2560×1600 BufferedImage per tablet frame dominates large board builds.
        val source = javax.imageio.ImageIO.createImageInputStream(path.toFile()).use { input ->
            val reader = javax.imageio.ImageIO.getImageReaders(input).next()
            try {
                reader.input = input
                val step = if ('/' in id) 4 else 1
                reader.read(0, reader.defaultReadParam.apply { setSourceSubsampling(step,step,0,0) })
            } finally { reader.dispose() }
        }
        val factor = if ('/' in id) 4 else 16
        val w = maxOf(1, (source.width + factor/2) / factor)
        val h = maxOf(1, (source.height + factor/2) / factor)
        val scaled = java.awt.image.BufferedImage(w, h, java.awt.image.BufferedImage.TYPE_INT_ARGB)
        val g = scaled.createGraphics()
        try {
            g.drawImage(source.getScaledInstance(w, h, java.awt.Image.SCALE_AREA_AVERAGING), 0, 0, null)
        } finally {
            g.dispose()
        }
        val rgba = java.nio.ByteBuffer.allocate(w * h * 4)
        for (pixel in scaled.getRGB(0, 0, w, h, null, 0, w)) rgba.putInt(Integer.rotateLeft(pixel, 8))
        return Micro(id, w, h, rgba.array())
    }

    fun prepareReplay(directory: Path): JsonObject {
        if (!(directory / "replay-runtime.json").isRegularFile()) fail("Missing replay runtime. Rebuild the live distribution.")
        runChecked(listOf("node", (REPO / "native/replay-runtime.mjs").toString(), directory.toString()))
        val replay = (directory / "board-replay-runtime.json").readJson().obj
        for (key in listOf("wasm", "loader", "text")) {
            if (key == "text" && key !in replay) continue
            val asset = directory / replay.str(key)
            if (!asset.isRegularFile() || asset.fileSize() == 0L) fail("Missing replay asset: ${asset.name}")
        }
        return replay
    }

    fun build(app: App, development: Boolean = false, buildProduction: Boolean = false,
              expectedLiveBuild: String? = null): Path = buildLock(app, "board") {
        val publication = BoardPublication(app)
        val stage = app.out / ".board-stage"
        stage.removeTree()
        stage.createDirectory()
        val id = UUID.randomUUID().toString()
        try {
            buildStage(app, stage, id, publication, development, buildProduction, expectedLiveBuild)
            publication.publish(stage, id)
        } finally {
            stage.removeTree()
            publication.trim()
        }
    }

    private fun snapshotLive(app: App, live: Path, development: Boolean, buildProduction: Boolean,
                             publication: BoardPublication, expectedLiveBuild: String?): JsonObject? = buildLock(app, "live") {
        publication.protectLegacy()
        val developmentRegistry = app.out / "live/dist/registry.json"
        val productionRegistry = app.out / "live/production/registry.json"
        val dev = developmentRegistry.takeIf { it.isRegularFile() }?.readJson()?.obj
        val hash = dev?.str("buildHash").orEmpty()
        fun productionReady() = productionRegistry.isRegularFile() &&
            productionRegistry.readJson().obj.str("boardSourceHash") == hash
        if (buildProduction && !development && hash.isNotEmpty() && dev?.bool("release") != true &&
            (developmentRegistry.parent / "replay-runtime.json").isRegularFile() && !productionReady()) {
            Live.buildLocked(app, release = true, boardSourceHash = hash)
        }
        val registry = if (!development && hash.isNotEmpty() && dev?.bool("release") != true && productionReady()) {
            productionRegistry
        } else developmentRegistry
        val selected = registry.takeIf { it.isRegularFile() }?.readJson()?.obj
        if (expectedLiveBuild != null && selected?.str("buildHash") != expectedLiveBuild) {
            fail("The live distribution changed before publication. Run mirror update again.")
        }
        if (selected != null) {
            publication.snapshotLive(registry.parent, live, selected.str("buildHash"))
        }
        selected
    }

    private fun buildStage(app: App, out: Path, id: String, publication: BoardPublication,
                           development: Boolean, buildProduction: Boolean, expectedLiveBuild: String?) {
        val renderDir = app.renderDir
        val index = renderDir / "index.json"
        if (!index.exists()) fail("No render yet: run `mirror render ${app.name}` first.")
        val live = out / "live"
        val liveRegistry = snapshotLive(app, live, development, buildProduction, publication, expectedLiveBuild)
        val refs = index.readJson().obj.arr("previews").map { it.obj }
        // A preview whose own function was stubbed is a single placeholder, which shows less than its JVM render.
        // Keep it static, with the stub's diagnostic as the reason.
        val wholeStubs = wholePreviewStubs(refs, liveRegistry?.obj("stubbed"))
        val liveIds = liveRegistry?.arr("ids")?.strings.orEmpty().filter { it !in wholeStubs }
        val liveSet = liveIds.toSet()
        val partial = liveRegistry?.arr("partial")?.strings.orEmpty().toSet() - wholeStubs.keys
        val previews = (refs + liveRegistry?.arr("standalone").orEmpty().map { it.obj }).distinctBy { it.str("id") }
        val placements = linkedMapOf<String, Map<String, Int>>()
        // JVM, Diff and unavailable previews share the same small reference atlases.
        refs.groupBy { it.bool("night") }.values.forEach { theme ->
            packAtlases(theme, renderDir, out, placements)
        }
        val groups = Features.group(previews, app.modules, app.features, app.packages)
        val byId = previews.associateBy { it.str("id") }
        val tiles = buildTiles(previews)
        val sections = layout(tiles, liveSet)

        for (name in listOf("shots", "trees")) {
            BoardPublication.snapshot(renderDir / name, out / name)
        }

        val tokens = renderDir / "tokens.json"
        val verify = listOf(app.out / "verify/verify.json", app.out / "verify-board/verify.json")
            .filter { it.isRegularFile() }.maxByOrNull { it.getLastModifiedTime() }
        val verified = if (verify != null) verify.readJson().obj.arr("previews").map { it.obj }.associate { row ->
            row.str("id") to listOf("status", "ratio", "note").filter { it in row }.associateWith { row[it] }
        } else emptyMap()
        val catalog = groups.map { group ->
            val grades = group.ids.mapNotNull { verified[it]?.get("status")?.str }
            mapOf("slug" to group.slug, "name" to group.name, "count" to group.ids.size,
                "grades" to grades.groupingBy { it }.eachCount(),
                "search" to group.ids.map { id ->
                    val p = byId.getValue(id)
                    listOf(id, p.str("method"), p.str("name"), p.bool("night"))
                })
        }
        val manifest = linkedMapOf<String, Any?>(
            "app" to app.name, "title" to app.title, "packages" to app.packages, "root" to app.root.toString(), "built" to now(),
            "scheme" to app.scheme?.module, "schemes" to app.schemes.map { it.fields(app.name, app.version?.ref.orEmpty()) },
            "source" to boardSource(app),
            "ref" to app.version?.ref.orEmpty(), "commit" to (app.version?.commit ?: app.fetch.str("commit")),
            "sections" to sections, "tiles" to tiles.map { it.fields },
            "previews" to previews.associate { p ->
                val fields = p.filterKeys { it != "id" && it != "micro" }.toMutableMap<String, Any?>()
                placements[p.str("id")]?.let { fields["atlas"] = it }
                p.str("id") to fields
            },
            "tokens" to if (tokens.exists()) tokens.readJson() else emptyMap<String, Any>(),
            "live" to liveIds, "liveNotes" to liveRegistry?.let {
                LiveCoverage.notes(app, it.obj("pruned"), previews.filterNot { p -> p.str("id") in liveSet || p.str("id") in wholeStubs }) +
                    wholeStubs
            }.orEmpty(),
            "partial" to partial,
            "placeholders" to liveRegistry?.obj("placeholders").orEmpty(),
            "liveBuild" to (liveRegistry != null),
            "verify" to verified,
        )
        installProjectLicense(REPO, out / "licenses")
        for (file in STATIC.walk().filter { it.isRegularFile() }) {
            val target = out.resolve(file.relativeTo(STATIC))
            target.parent.createDirectories()
            file.copyFile(target)
        }
        val devices = (out / "devices").createDirectories()
        var devicePictures = JsonObject(emptyMap())
        val staged = Files.createTempFile(out, ".manifest-", ".json")
        val captures = BoardCaptures(out)
        try {
            if (liveRegistry != null) {
                val replay = prepareReplay(live)
                publication.recordCache(out, BoardPictures.cacheKey(liveRegistry.str("buildHash")))
                staged.writeText(json(manifest, compact = true))
                val orderedIds = tiles.sortedWith(compareBy({ (it.fields["y"] as Number).toDouble() }, { (it.fields["x"] as Number).toDouble() }))
                    .flatMap { it.variants.values }.distinct().filter { it in liveSet }
                manifest.putAll(BoardPictures.build(out, staged, manifest, tiles, orderedIds, liveRegistry.str("buildHash"),
                    groups.map { group -> group.ids.partition { !byId.getValue(it).bool("night") } }))
                devicePictures = manifest.remove("devicePictures") as JsonObject
                val stills = manifest.remove("stills") as JsonObject
                captures.collect(stills, manifest.remove("captureFallbacks") as Map<*, *>)
                val additional = stills.entries.groupBy { (id, _) ->
                    val variant = id.substringAfter('/')
                    id.substringBefore('/', "") to (byId.getValue(variant.removePrefix("~")).bool("night") xor variant.startsWith("~"))
                }
                for (theme in additional.values) {
                    packMicros(theme.map { (id, path) -> micro(id, out / "pictures" / path.str) }, out, placements)
                }
                for ((name, prefix) in listOf("alternateAtlas" to "~", "displayAtlas" to "")) {
                    manifest[name] = byId.keys.mapNotNull { id ->
                        val key = prefix + id
                        if (key in stills) id to placements.getValue(key) else null
                    }.toMap()
                }
                manifest["replayRuntime"] = replay
                val html = out / "index.html"
                html.writeText(html.readText().replace("<!-- replay -->", """
                    <script>
                    if (WebAssembly.compileStreaming) {
                      const name = "${replay.str("wasm")}";
                      const module = WebAssembly.compileStreaming(fetch("live/" + name, {priority:"high"})).catch(() => null);
                      window.boardWasm = {name, module};
                    }
                    </script>
                    <link rel="modulepreload" href="live/${replay.str("loader")}">
                """.trimIndent()))
            }
            // All remains the recorder and verifier input. A feature's own layout and
            // metadata are the only tiles passed to either renderer on that page.
            val directory = (out / "features").createDirectories()
            val indexed = listOf("previews", "liveNotes", "verify", "pictures", "alternatePictures", "placeholders",
                "alternateAtlas", "displayAtlas", "displayStills", "alternateStills", "displayPictures", "recordingErrors", "recordingFallbacks")
            val imageDependent = (manifest["imageDependent"] as? List<*>)?.toSet().orEmpty()
            manifest["locales"] = BoardDevices.locales(live)
            manifest["liveLayouts"] = BoardDevices.liveLayouts(tiles, liveSet)
            manifest["devices"] = BoardDevices.layouts(out, "all", tiles, liveSet, devicePictures, placements)
            for (group in groups) {
                val local = buildTiles(group.ids.map(byId::getValue))
                val page = manifest.toMutableMap()
                page["sections"] = layout(local, liveSet)
                page["tiles"] = local.map { it.fields }
                page["live"] = group.ids.filter { it in liveSet }
                page["partial"] = group.ids.filter { it in partial }
                page["liveLayouts"] = BoardDevices.liveLayouts(local, liveSet)
                page["devices"] = BoardDevices.layouts(out, group.slug, local, liveSet, devicePictures, placements)
                page["feature"] = group.slug
                page["imageDependent"] = group.ids.filter { it in imageDependent }
                for (key in indexed) {
                    val values = manifest[key] as? Map<*, *> ?: continue
                    page[key] = group.ids.filter { it in values }.associateWith { values[it] }
                }
                publish(directory / "${group.slug}.json", page)
            }
            val names = groups.map { it.slug }.toSet()
            directory.children().filter { it.name.substringBefore('.') !in names && it.name.contains(".json") }
                .forEach { it.deleteIfExists() }
            publish(out / "compare.json", captures.index(groups, tiles, manifest))
            publish(out / "features.json", catalog)
            runChecked(listOf("node", (REPO / "tools/board-inspect.mjs").toString(), out.toString(),
                app.root.toString(), app.version?.commit ?: app.fetch.str("commit").ifBlank { "HEAD" }))
            publish(out / "manifest.json", manifest)
        } finally {
            staged.deleteIfExists()
        }
        // The canonical HTML URL stays reloadable. Its assets stay on this generation.
        (out / "entry.html").writeText((out / "index.html").readText().replaceFirst("<head>",
            "<head>\n<base href=\"_builds/$id/\">"))
        val compress = listOf(out, devices, out / "collab", out / "features", live.takeIf { it.isDirectory() },
            (manifest["pictureBuild"] as? String)?.let { out / "pictures/$it" }).filterNotNull()
        runChecked(listOf("node", (REPO / "tools/board-assets.mjs").toString(), "compress") + compress.map(Path::toString))
        println("board: ${tiles.size} tiles in ${sections.size} sections, ${liveIds.size} live → ${app.boardDir}")
    }

    internal fun publish(target: Path, data: Any) {
        val temp = Files.createTempFile(target.parent, ".feature-", ".tmp")
        try {
            temp.writeText(json(data, compact = true))
            temp.toFile().setReadable(true, false)
            Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
        } finally {
            temp.deleteIfExists()
        }
    }

    fun serve(app: App, addr: String, origin: String) {
        val binary = SERVER / "bin/mirror-server"
        val sources = SERVER.walk().filter { it.extension == "go" } + listOf(SERVER / "go.mod", SERVER / "go.sum")
        if (!binary.exists() || sources.any { it.getLastModifiedTime() > binary.getLastModifiedTime() }) {
            binary.parent.createDirectories()
            runChecked(listOf("go", "build", "-o", binary.toString(), "./cmd/mirror-server"), SERVER)
        }
        val args = mutableListOf(binary.toString(), "-addr", addr, "-dir", app.boardDir.toString())
        val appDir = app.appOut
        if (app.schemes.size > 1 || (appDir / "versions").isDirectory()) args += listOf("-versions", appDir.toString())
        if (origin.isNotEmpty()) args += listOf("-origin", origin)
        val child = process(args).inheritIO().start()
        val code = withChild(child) { child.waitFor() }
        if (code != 0) throw CliFailure(status = code)
    }
}
