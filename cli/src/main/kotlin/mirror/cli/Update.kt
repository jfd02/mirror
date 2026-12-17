package mirror.cli

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import java.nio.file.NoSuchFileException
import java.nio.file.Path
import kotlin.io.path.*

internal object Update {
    private const val SCHEMA = 1
    private val artifacts = listOf("shots", "trees", "thumbs", "micro")

    private fun stamps(app: App) = listOf(app.renderDir / "index.json", app.out / "live/dist/registry.json",
        app.boardDir / "manifest.json").map { file -> if (file.isRegularFile()) digest(file) else "" }

    fun watch(app: App, check: Boolean, release: Boolean, prepare: Boolean) = Serve.Workers(app, 0).use { workers ->
        val stop = Thread { workers.close() }
        Runtime.getRuntime().addShutdownHook(stop)
        try {
            var seen = emptyMap<String, String>()
            while (true) {
                val inputs = Changes.inputs(app.root)
                if (inputs != seen) {
                    Thread.sleep(150)
                    if (inputs != Changes.inputs(app.root)) continue
                    try {
                        run(app, check, release, workers, prepare)
                    } catch (_: NoSuchFileException) {
                        continue
                    } catch (failure: CliFailure) {
                        System.err.println(failure.message)
                    }
                    seen = inputs
                }
                Thread.sleep(800)
            }
        } finally {
            Runtime.getRuntime().removeShutdownHook(stop)
        }
    }

    fun run(app: App, check: Boolean = false, release: Boolean = false, workers: Serve.Workers? = null,
            prepare: Boolean = false) = buildLock(app, "update") {
        Render.ensureLocalProperties(app)
        val state = app.out / "update.json"
        val started = tick()
        val inputs = Changes.inputs(app.root)
        val platform = listOf("render", "live", "board/static").map { area ->
            Changes.inputs(REPO / area).filterKeys { path -> !path.endsWith(".md") && !path.startsWith("test/") }
        }
        val settings = digest(json(listOf(SCHEMA, app.toString(), release, platform)))
        val old = state.takeIf { it.isRegularFile() }?.readJson()?.obj
        val current = stamps(app)
        val valid = old != null && old.str("settings") == settings &&
            old.arr("outputs").strings.take(2) == current.take(2) && current.take(2).none(String::isEmpty)
        val previous = if (valid) old.obj("inputs").mapValues { it.value.str } else emptyMap()
        val changed = Changes.between(previous, inputs)
        if (valid && changed.isEmpty()) {
            val published = current.last().isNotEmpty() && old.arr("outputs").strings == current
            if (check || !prepare && !published && old.bool("checkPending")) {
                check(app, release)
                Board.publish(state, old + ("checkPending" to JsonPrimitive(false)))
            }
            if (!prepare && !published) {
                val registry = (app.out / "live/dist/registry.json").readJson().obj
                Board.build(app, development = !release, expectedLiveBuild = registry.str("buildHash"))
                Board.publish(state, old + mapOf("checkPending" to JsonPrimitive(false),
                    "outputs" to kotlinx.serialization.json.JsonArray(stamps(app).map(::JsonPrimitive))))
            }
            println(json(mapOf("changed" to 0, "rendered" to 0, "published" to (!prepare && !published),
                "seconds" to rounded(elapsed(started), 3))))
            return@buildLock
        }

        val code = if (valid) Changes.code(old.obj("code")) else emptyMap()
        val strings = if (valid) Changes.strings(old.obj("strings")) else emptyMap()
        val source = inputs.keys.filter { it.endsWith(".kt") || it.endsWith(".java") }
            .associateWith { path -> (app.root / path).readText() }
        val newCode = source.mapValues { (path, text) ->
            code[path]?.takeIf { it.hash == inputs.getValue(path) } ?: Changes.code(text, inputs.getValue(path))
        }
        val newStrings = inputs.keys.filter(::valuesXml).mapNotNull { path ->
            val data = strings[path]?.takeIf { inputs[path] == previous[path] }
                ?: Changes.strings((app.root / path).readText())
            data?.let { path to it }
        }.toMap()
        val selection = if (valid) select(app, source, code, newCode, strings, newStrings, changed, inputs.keys) else null
        val metadata = Changes.metadata(app.root, inputs.keys)
        val rebuild = valid && changed.any { path -> metadata[path] != null && old.obj("metadata").str(path) == metadata[path] }

        // A failed or interrupted attempt must not be mistaken for a completed publication.
        state.deleteIfExists()
        val renderStarted = tick()
        if (rebuild) {
            workers?.close()
            println("Input bytes changed with the same size and timestamp. Rebuilding JVM Gradle tasks.")
        }
        val rendered = if (rebuild) render(app, selection, rebuild = true)
            else workers?.refresh(selection, changed) ?: render(app, selection)
        val renderSeconds = seconds(renderStarted)
        val liveStarted = tick()
        val refreshGraph = valid && changed.any { path ->
            path.endsWith(".gradle") || path.endsWith(".gradle.kts") || path.endsWith(".toml") ||
                path.startsWith("buildSrc/") || path.startsWith("build-logic/") || path == "gradle.properties"
        }
        val liveBuild = Live.build(app, fresh = refreshGraph, release = release)
        val liveSeconds = seconds(liveStarted)
        if (Changes.inputs(app.root) != inputs) fail("App inputs changed during the build. Run mirror update again.")
        val manifest = mapOf("settings" to settings, "inputs" to inputs, "metadata" to metadata,
            "code" to newCode.mapValues { it.value.json() }, "strings" to newStrings.mapValues { it.value.json() })
        val prepared = manifest + ("outputs" to (stamps(app).take(2) + ""))
        // A check or recording failure leaves the render and live build available for a retry.
        Board.publish(state, prepared + ("checkPending" to check))
        val checkStarted = tick()
        if (check) {
            check(app, release)
            Board.publish(state, prepared + ("checkPending" to false))
        }
        val checkSeconds = if (check) seconds(checkStarted) else 0
        val boardStarted = tick()
        if (!prepare) {
            Board.build(app, development = !release, expectedLiveBuild = liveBuild)
            Board.publish(state, manifest + ("outputs" to stamps(app)))
        }
        val boardSeconds = if (prepare) 0 else seconds(boardStarted)
        println(json(linkedMapOf("changed" to changed.size, "rendered" to rendered,
            "renderSeconds" to renderSeconds, "liveSeconds" to liveSeconds, "boardSeconds" to boardSeconds,
            "checkSeconds" to checkSeconds, "seconds" to seconds(started))))
    }

    private fun valuesXml(path: String) = path.endsWith(".xml") && path.substringBeforeLast('/')
        .substringAfterLast('/').substringBefore('-') == "values"

    internal fun select(app: App, source: Map<String, String>, before: Map<String, Changes.Code>,
                       after: Map<String, Changes.Code>, oldStrings: Map<String, Changes.Strings>,
                       newStrings: Map<String, Changes.Strings>, changed: Set<String>, files: Set<String> = emptySet()): Set<String>? {
        val changedCode = linkedSetOf<String>()
        val resourceNames = linkedSetOf<String>()
        for (path in changed) {
            if (path.endsWith(".kt") && after[path] != null && before[path]?.catalog == after[path]?.catalog) {
                changedCode += path
            } else if (oldStrings[path] != null && oldStrings[path]?.structure == newStrings[path]?.structure) {
                resourceNames += Changes.between(oldStrings.getValue(path).values, newStrings.getValue(path).values)
            } else return null
        }
        if (resourceNames.isNotEmpty()) {
            val reference = Regex("""@(?:[\w.]+:)?string/([\w.]+)""")
            if (files.any { path -> path.endsWith(".xml") &&
                    (app.root / path).useLines { lines -> lines.any { line -> reference.findAll(line).any {
                        it.groupValues[1].replace('.', '_') in resourceNames
                    } } }
                }) return null
        }
        val declarations = Changes.previewReach(source, changedCode, before, after, resourceNames) ?: return null
        if (declarations.any { it.provider }) return null
        val affected = declarations.groupBy { it.path }
        val result = linkedSetOf<String>()
        for (file in Render.trees(app)) {
            val tree = file.readJson().obj
            val declared = Render.declaration(app, tree)
            if (declared == null || affected[declared.first].orEmpty().any { declared.second in it.lines } ||
                tree.arr("composables").any { call ->
                    val site = call.obj
                    site.str("file") in changedCode || affected[site.str("file")].orEmpty().any { site.int("line") in it.lines }
                }) {
                result += "${tree.str("class")}.${tree.str("method")}"
            }
        }
        return result
    }

    internal fun filter(selection: Set<String>): String = selection.sorted().joinToString("|", "^(?:", ")(?:\\.\\d+)?$", transform = Regex::escape)

    internal fun render(app: App, selection: Set<String>?, rebuild: Boolean = false): Int {
        if (selection?.isEmpty() == true) return 0
        app.out.createDirectories()
        val folder = createTempDirectory(app.out, "update-render-")
        val staged = app.copy(renderOutput = folder)
        try {
            var partial = selection?.let(::filter)?.takeIf { it.length <= 30_000 }
            Render.run(staged, only = partial.orEmpty(), rebuild = rebuild)
            if (partial != null) {
                val matches = partial.toRegex()
                val expected = Render.trees(app).map { it.nameWithoutExtension }.filter(matches::matches).toSet()
                val completed = Render.trees(staged).map { it.nameWithoutExtension }.toSet()
                if (!completed.containsAll(expected)) {
                    println("Partial render omitted ${expected.minus(completed).size} previous IDs. Retrying the full catalog.")
                    Render.run(staged, rebuild = rebuild)
                    partial = null
                }
            }
            val matches = partial?.toRegex()
            val count = Render.trees(staged).size
            val target = app.renderDir
            if (target.isSymbolicLink()) target.deleteExisting()
            target.createDirectories()
            for (name in artifacts) {
                val directory = (target / name).createDirectories()
                for (file in directory.children()) {
                    if (matches == null || matches.matches(file.name.substringBeforeLast('.'))) file.deleteExisting()
                }
                for (file in (folder / name).children()) file.copyFile(directory / file.name)
            }
            for (name in listOf("variants.json", "sources.txt", "gradle.log")) (folder / name).copyFile(target / name)
            Render.index(app)
            return count
        } finally {
            folder.removeTree()
        }
    }

    private fun check(app: App, release: Boolean) {
        val started = tick()
        val folder = createTempDirectory(app.out, "update-check-")
        val clean = app.copy(version = BoardVersion("", "", folder), renderOutput = folder / "render")
        try {
            Render.run(clean, rebuild = true)
            Live.build(clean, fresh = true, release = release)
            val differences = mutableListOf<String>()
            fun compare(label: String, actual: Set<String>, expected: Set<String>) {
                for (id in actual - expected) differences += "$label only in update: $id"
                for (id in expected - actual) differences += "$label only in clean: $id"
            }
            fun members(dir: Path) = dir.children().filter { it.isRegularFile() }.associateBy { it.name }
            for (name in listOf("shots", "trees")) {
                val actual = members(app.renderDir / name)
                val expected = members(clean.renderDir / name)
                compare(name, actual.keys, expected.keys)
                for (id in actual.keys.intersect(expected.keys)) {
                    if (name == "trees") {
                        val shot = id.removeSuffix(".json") + ".png"
                        val first = app.renderDir / "shots/$shot"
                        val second = clean.renderDir / "shots/$shot"
                        val samePixels = first.isRegularFile() && second.isRegularFile() && digest(first) == digest(second)
                        val fields = treeDifferences(actual.getValue(id).readJson().obj, expected.getValue(id).readJson().obj, samePixels)
                        if (fields.isNotEmpty()) differences += "$name content: $id (${fields.joinToString()})"
                    } else if (digest(actual.getValue(id)) != digest(expected.getValue(id))) differences += "$name content: $id"
                }
            }
            fun ids(target: App) = (target.renderDir / "index.json").readJson().obj.arr("previews")
                .map { it.obj.str("id") }.toSet()
            fun live(target: App) = (target.out / "live/dist/registry.json").readJson().obj.arr("ids").strings.toSet()
            compare("preview", ids(app), ids(clean))
            compare("live", live(app), live(clean))
            println(json(mapOf("check" to differences.size, "seconds" to seconds(started))))
            if (differences.isNotEmpty()) fail(differences.joinToString("\n", prefix = "Clean rebuild differs:\n"))
        } finally {
            folder.removeTree()
        }
    }

    private data class Tree(val metadata: Map<String, JsonElement>, val calls: List<String>,
                            val semantics: List<Map<String, JsonElement>>, val stops: Map<String, List<String>>,
                            val siblingOrder: Map<String, List<List<String>>>)

    private fun canonical(tree: JsonObject, samePixels: Boolean): Tree {
        val ids = mutableListOf<String>()
        val stops = mutableMapOf<String, MutableList<String>>()
        val orders = mutableMapOf<String, MutableMap<Int, MutableList<String>>>()
        val dialog = tree.bool("dialog") && samePixels
        val optional = setOf("borderStops", "fillStops")
        for (value in tree.arr("composables")) {
            val node = value.obj.toMutableMap()
            val parent = node.remove("parent")?.int?.let { ids.getOrNull(it) ?: "unresolved:$it" }
            if (parent != null) node["parent"] = JsonPrimitive(parent)
            // In a dialog capture, independent windows can receive different global draw-order offsets.
            val order = if (dialog) node.remove("order")?.int else null
            val paint = (node["paint"] as? JsonObject).orEmpty()
            if (samePixels && paint.keys.any { it in optional }) node["paint"] = JsonObject(paint - optional)
            val identity = digest(json(node, compact = true, sort = true))
            ids += identity
            if (order != null && parent != null) {
                orders.getOrPut(parent) { sortedMapOf() }.getOrPut(order) { mutableListOf() } += identity
            }
            if (samePixels) for (key in optional) paint[key]?.let { value ->
                stops.getOrPut("$identity/$key") { mutableListOf() } += value.toString()
            }
        }
        val semantics = tree.arr("semantics").map { value ->
            val node = value.obj.toMutableMap()
            val owner = node.remove("owner")?.int
            if (owner != null) node["owner"] = JsonPrimitive(ids.getOrNull(owner) ?: "unresolved:$owner")
            node
        }
        return Tree(tree - setOf("ms", "composables", "semantics"), ids.sorted(), semantics,
            stops.mapValues { it.value.sorted() }, orders.mapValues { it.value.values.map { siblings -> siblings.sorted() } })
    }

    // Compose enumerates independent slot tables by identity, so flat indexes are not stable across JVMs.
    internal fun treeDifferences(actual: JsonObject, expected: JsonObject, samePixels: Boolean): List<String> {
        val a = canonical(actual, samePixels)
        val b = canonical(expected, samePixels)
        val fields = (a.metadata.keys + b.metadata.keys).filterTo(mutableListOf()) { a.metadata[it] != b.metadata[it] }
        if (a.calls != b.calls) fields += "composables"
        if (a.semantics != b.semantics) fields += "semantics"
        if (a.siblingOrder != b.siblingOrder) fields += "sibling draw order"
        // Reflection can omit stops in some workers. When both sampled the same brush, compare the samples.
        if (a.stops.keys.intersect(b.stops.keys).any { a.stops[it] != b.stops[it] }) fields += "gradient stops"
        return fields
    }
}
