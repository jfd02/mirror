package mirror.cli

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import kotlin.io.path.*

internal class LiveModule(data: JsonObject) {
    val path = data.str("path")
    val variant = data.str("name")
    val namespace = data.str("namespace")
    val applicationId = data.str("applicationId")
    val manifests = data.arr("manifests").strings.map(::Path)
    val buildDirectory = Path(data.str("buildDirectory"))
    val sources = data.arr("sources").strings.map(::Path)
    val previewSources = data.arr("previewSources").strings.map(::Path).toSet()
    val res = data.arr("res").strings.map(::Path)
    val resValues = data.arr("resValues").map { it.obj }
    val optIns = data.arr("optIns").strings
    val assets = data.arr("assets").strings.map(::Path)
    val dependencies = data.arr("dependencies").map { it.obj.str("path") }.distinct()
    val nonTransitiveRClass = data.bool("nonTransitiveRClass")
    val buildConfig = data.obj("buildConfig")
    val buildConfigByRoot = data.obj("buildConfigByRoot").mapValues { it.value.obj }
}

internal class LiveModules(val modules: List<LiveModule>, val refreshed: Boolean) {
    private val byPath = modules.associateBy { it.path }
    val sharedNamespaces = modules.filter { it.namespace.isNotEmpty() }.groupBy { it.namespace }
        .filterValues { it.size > 1 }.values.flatten().mapIndexed { index, module -> module.path to index }.toMap()

    fun dependenciesOf(module: LiveModule): List<LiveModule> {
        val seen = mutableSetOf(module.path)
        val queue = ArrayDeque(module.dependencies)
        return buildList {
            while (queue.isNotEmpty()) {
                val path = queue.removeFirst()
                if (!seen.add(path)) continue
                val dependency = byPath.getValue(path)
                add(dependency)
                queue.addAll(dependency.dependencies)
            }
        }
    }

    companion object {
        private val script = REPO / "render/modules.gradle"

        private fun directories(variant: JsonObject, kind: String): List<String> = variant.arr(kind).strings.filter { dir ->
            Path(dir).walk().any { file ->
                file.isRegularFile() && (kind != "sources" || file.extension == "kt" || file.extension == "java")
            }
        }

        // Android KMP can select release for a library also rendered in debug. Debug may add preview sources.
        private fun compatibleVariants(first: JsonObject, second: JsonObject): Boolean {
            for (key in listOf("namespace", "resValues")) {
                if (first[key] != second[key]) return false
            }
            fun fieldTypes(variant: JsonObject) = variant.obj("buildConfig").mapValues { it.value.obj.str("type") }
            if (fieldTypes(first) != fieldTypes(second)) return false
            fun edges(variant: JsonObject) = variant.arr("dependencies").map { it.obj.str("path") }
            if (edges(first) != edges(second)) return false
            if (!directories(first, "sources").containsAll(directories(second, "sources"))) return false
            for (kind in listOf("res", "assets")) {
                if (directories(first, kind) != directories(second, kind)) return false
            }
            return true
        }

        private fun requestedVariants(app: App): Map<String, String> {
            val metadata = app.renderDir / "variants.json"
            val log = app.renderDir / "gradle.log"
            val recorded = if (metadata.exists()) metadata.readJson().obj else emptyMap()
            // Older renders could write Debug in variants.json even when Gradle ran a flavored test task.
            val task = Regex("""^> Task (:[^ ]*:|:)test(\w+)UnitTest(?: |$)""")
            val logged = if (!log.exists()) emptyMap() else log.useLines { lines ->
                lines.mapNotNull { line -> task.find(line)?.let {
                    it.groupValues[1].removeSuffix(":").ifEmpty { ":" } to it.groupValues[2]
                } }.toMap()
            }
            val overrides = app.live.obj("variants")
            return app.modules.associateWith { path ->
                overrides.str(path).ifEmpty { logged[path] ?: recorded[path].str.ifEmpty { app.renderVariant(path) } }
            }
        }

        fun load(app: App, liveDir: Path, fresh: Boolean): LiveModules {
            val requests = requestedVariants(app)
            val localMaven = LocalMaven.gradleArgs(app)
            val cache = liveDir / "modules.json"
            val state = json(buildMap {
                put("schema", 5)
                put("root", app.root.toString())
                put("script", digest(script))
                put("variants", requests)
                if (localMaven.isNotEmpty()) put("localMaven", localMaven)
            })
            if (!fresh && cache.exists()) {
                val cached = cache.readJson().obj
                val inputs = cached.obj("inputs")
                if (cached.str("state") == state && inputs.all { (name, modified) ->
                    val file = Path(name)
                    file.isRegularFile() && digest(file) == modified.str
                }) return LiveModules(cached.arr("modules").map { LiveModule(it.obj) }, false)
            }

            Render.ensureLocalProperties(app)
            val temp = createTempDirectory(liveDir, "module-graph-")
            val log = liveDir / "modules.log"
            try {
                val cmd = gradleCmd(app.root) + listOf("--no-configuration-cache", "--no-configure-on-demand", "--no-parallel", "--no-scan",
                    "-Dorg.gradle.unsafe.isolated-projects=false", "--init-script", script.toString(),
                    "-Dcanvas.modules.dir=$temp", "-Dcanvas.modules.variants=${json(requests)}", ":mirrorModules") + localMaven
                println("Reading Gradle modules for ${app.name}")
                val child = process(cmd, env = gradleEnv()).logged(log)
                if (withChild(child) { child.waitFor() } != 0) gradleFailure(log)

                val projects = temp.children().flatMap { it.readJson().arr }.map { it.obj }.associateBy { it.str("path") }
                val selected = linkedMapOf<Pair<String, String>, JsonObject>()
                data class Request(val path: String, val variant: String, val from: String? = null)
                fun select(request: Request): Pair<String, String> {
                    val (path, requested, from) = request
                    val project = projects[path] ?: fail("Gradle did not describe module $path (requested by ${from ?: app.name})")
                    val variants = project.arr("variants").map { it.obj }
                    val name = if (from == null) requested else requested.substringBefore("ApiElements")
                        .substringBefore("RuntimeElements")
                    val variant = variants.firstOrNull { it.str("name").equals(name, ignoreCase = true) }
                        ?: variants.singleOrNull()?.takeIf { from != null }
                        ?: variants.singleOrNull {
                            name.equals("Debug", true) && it.str("platform") == "androidJvm" && it.str("buildType").isEmpty()
                        }
                        ?: fail("Gradle selected $path ($requested) for ${from ?: app.name}. Available variants: " +
                            variants.joinToString { it.str("name") })
                    val key = path to variant.str("name")
                    selected.getOrPut(key) {
                        val java = variant.arr("sources").strings.flatMap { root ->
                            Path(root).walk().filter { it.extension == "java" && it.isRegularFile() }
                        }.distinct().sorted().map { it.toString() }
                        JsonObject(project.filterKeys { it != "variants" } + variant +
                            ("java" to JsonArray(java.map(::JsonPrimitive))))
                    }
                    return key
                }
                val variantsByRoot = requests.mapValues { (root, variant) ->
                    val queue = ArrayDeque(listOf(Request(root, variant)))
                    val visited = mutableSetOf<Pair<String, String>>()
                    val nearest = linkedMapOf<String, String>()
                    while (queue.isNotEmpty()) {
                        val key = select(queue.removeFirst())
                        if (!visited.add(key)) continue
                        nearest.putIfAbsent(key.first, key.second)
                        for (dep in selected.getValue(key).arr("dependencies").map { it.obj }) {
                            queue.add(Request(dep.str("path"), dep.str("variant"), key.first))
                        }
                    }
                    nearest
                }
                val modules = selected.values.groupBy { it.str("path") }.map { (path, variants) ->
                    val previewVariant = variantsByRoot[path]?.get(path)?.let { selected.getValue(path to it) }
                    // Java-only edges can select a KMP JVM target even when the Android target is also in the graph.
                    // Compile the Android source sets in that case, retaining edges from both targets.
                    val targetVariants = variants.filter { it.str("platform") == "androidJvm" }.ifEmpty { variants }
                    val first = if (targetVariants.size == 1) targetVariants.single() else targetVariants.maxBy {
                        directories(it, "sources").size
                    }
                    val others = targetVariants.filter { it !== first }
                    for (variant in others) {
                        if (!compatibleVariants(first, variant)) {
                            fail("The live build needs different variants of $path: ${first.str("name")} and ${variant.str("name")}")
                        }
                    }
                    val fields = first.obj("buildConfig")
                    val profiles = variantsByRoot.mapNotNull { (root, choices) ->
                        val name = choices[path] ?: return@mapNotNull null
                        val config = selected.getValue(path to name).obj("buildConfig")
                        if (config == fields) null else root to config
                    }.toMap()
                    JsonObject(first + mapOf(
                        "selectedVariants" to JsonArray(variants.map { JsonPrimitive(it.str("name")) }),
                        "buildConfigByRoot" to JsonObject(profiles),
                        "dependencies" to JsonArray(variants.flatMap { it.arr("dependencies") }.distinct()),
                        "previewSources" to (previewVariant?.arr("sources") ?: JsonArray(emptyList())),
                        "optIns" to JsonArray(variants.flatMap { it.arr("optIns") }.distinct()),
                    ))
                }
                val inputs = (projects.values.map { Path(it.str("buildFile")) } +
                    listOf("settings.gradle", "settings.gradle.kts", "gradle.properties", "gradle/libs.versions.toml").map { app.root / it })
                    .distinct().filter { it.isRegularFile() }.associate { it.toString() to digest(it) }
                val data = temp / "cache"
                data.writeText(json(mapOf("state" to state, "inputs" to inputs, "modules" to modules), indent = 2))
                Files.move(data, cache, ATOMIC_MOVE, REPLACE_EXISTING)
                return LiveModules(modules.map(::LiveModule), true)
            } finally {
                temp.removeTree()
            }
        }
    }
}
