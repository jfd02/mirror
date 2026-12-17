package mirror.cli

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.nio.file.Path
import kotlin.io.path.*

internal object Render {
    val HARNESS = REPO / "render/harness"
    val INIT_SCRIPT = REPO / "render/init.gradle"
    private val packagePattern = Regex("""(?m)^\s*package\s+([\w.`]+)""", setOf(RegexOption.MULTILINE))

    fun sources(app: App) = app.modules.flatMap { app.sourceRoots(it) }.flatMap { root ->
        root.walk().filter { it.extension == "kt" }
    }

    // The harness maps Compose's package hash and file name back to source paths.
    private fun sourceListing(app: App, props: MutableMap<String, String>): Path {
        val lines = mutableListOf<String>()
        for ((index, module) in app.modules.withIndex()) {
            val host = NavigationHost()
            for (root in app.sourceRoots(module)) for (file in root.walk().filter { it.extension == "kt" }) {
                val text = file.readText()
                val pkg = packagePattern.find(text)?.groupValues?.get(1).orEmpty()
                if ("SharedTransitionScope" in text || "AnimatedVisibilityScope" in text) {
                    host.scan(text, pkg, KotlinScan.items(text))
                }
                // The harness bypasses app startup, including the Compose media-query opt-in.
                if ("androidx.compose.ui.ComposeUiFlags" in text && "isMediaQueryIntegrationEnabled" in text &&
                    Regex("""\bComposeUiFlags\.isMediaQueryIntegrationEnabled\s*=\s*true\b""").containsMatchIn(KotlinScan.codeMask(text))) {
                    props["mediaQuery.$module"] = "true"
                }
                lines += "${file.relativeTo(app.root)}\t${pkg.replace("`", "")}"
            }
            host.generate(app.renderDir / "hosts/$index")?.let { props["host.$module"] = it.toString() }
        }
        val listing = app.renderDir / "sources.txt"
        listing.parent.createDirectories()
        listing.writeText(lines.sorted().joinToString("\n") + "\n")
        return listing
    }

    fun ensureLocalProperties(app: App) {
        val properties = app.root / "local.properties"
        if (!properties.exists()) properties.writeText("sdk.dir=${androidHome()}\n")
    }

    fun gradleProperties(app: App) = linkedMapOf(
        "modules" to app.modules.joinToString(","),
        "harness" to HARNESS.toString(),
        "out" to app.renderDir.toString(),
        "packages" to app.packages.joinToString(","),
        "theme" to app.previewTheme,
        "themeNight" to app.previewThemeNight,
        "testSourceExcludes" to app.renderTestSourceExcludes.joinToString(","),
    ).apply {
        put("sources", sourceListing(app, this).toString())
        val dependencies = app.render.arr("testDependencies").strings
        if (dependencies.isNotEmpty()) put("testDependencies", dependencies.joinToString(","))
        val compileVersions = app.render.arr("testCompileVersions").strings
        if (compileVersions.isNotEmpty()) put("testCompileVersions", compileVersions.joinToString(","))
        app.render.str("previewScanner").takeIf { it.isNotEmpty() }?.let { put("previewScanner", it) }
        if (app.isolatedApplication.isNotEmpty()) put("isolatedApplication", app.isolatedApplication.joinToString(","))
        if (app.render.bool("useDefaultApplication")) put("useDefaultApplication", "true")
        val receivers = app.render.arr("excludeReceivers").strings
        if (receivers.isNotEmpty()) put("excludeReceivers", receivers.joinToString(","))
        if (app.render.bool("lenientDependencyLocks")) put("lenientDependencyLocks", "1")
        val testRuntimeVersions = app.render.arr("testRuntimeVersions").strings
        if (testRuntimeVersions.isNotEmpty()) put("testRuntimeVersions", testRuntimeVersions.joinToString(","))
        for ((module, application) in app.render.obj("applications")) put("application.$module", application.str)
    }

    fun manifestFixtureArgs(app: App): List<String> {
        val fixtures = app.render.obj("googleServicesJson")
        if (fixtures.isEmpty()) return emptyList()
        return listOf("--init-script", (REPO / "render/google-services.gradle").toString()) + fixtures.map { (module, entry) ->
            val fixture = app.root / entry.str
            if (!fixture.isRegularFile()) fail("Google Services fixture is missing: $fixture")
            "-Pcanvas.googleServicesJson.$module=$fixture"
        }
    }

    fun gradleCommand(app: App, properties: Map<String, String> = emptyMap()) =
        gradleCmd(app.root) + app.render["gradleArgs"].strings +
            app.renderMaxWorkers?.let { listOf("--max-workers=$it") }.orEmpty() +
            (app.renderGradleProperties + properties).map { (key, value) -> "-P$key=$value" }

    fun command(app: App, props: Map<String, String>) =
        gradleCommand(app, props.mapKeys { (key, _) -> "canvas.$key" }) + listOf("--init-script", INIT_SCRIPT.toString()) +
            LocalMaven.gradleArgs(app) + manifestFixtureArgs(app)

    fun run(app: App, only: String = "", shards: Int = 4, keep: Boolean = false, text: Boolean = false,
            rebuild: Boolean = false) {
        val out = app.renderDir
        out.createDirectories()
        ensureLocalProperties(app)
        val variants = app.modules.associateWith(app::renderVariant)
        val props = gradleProperties(app) + mapOf(
            "shards" to shards.toString(), "only" to only, "text" to if (text) "1" else "0",
            "textSamples" to app.textSamplesDir.toString(),
        ) + variants.values.distinct().singleOrNull()?.let { mapOf("variant" to it) }
            .orEmpty() + variants.mapKeys { (module, _) -> "variant.$module" }
        val tasks = variants.map { (module, variant) ->
            "${module.takeUnless { it == ":" }.orEmpty()}:test${variant}UnitTest"
        }
        val rebuildArgs = if (rebuild) listOf("--rerun-tasks", "--no-build-cache",
            "-Pksp.incremental=false", "-Pkotlin.incremental=false") else emptyList()
        val cmd = command(app, props) + rebuildArgs + tasks
        if (!keep) {
            for (name in listOf("trees", "shots", "thumbs", "micro")) (out / name).removeTree()
            if (text) app.textSamplesDir.removeTree()
        }
        val start = tick()
        println("\$ ${tasks.joinToString(" ")}")
        val log = out / "gradle.log"
        fun render(command: List<String>): Int {
            val child = process(command, env = gradleEnv()).logged(log)
            return withChild(child) { child.waitFor() }
        }
        if (render(cmd) != 0) {
            val staleKsp = !rebuild && log.useLines { lines -> lines.any { "Number of loaded files in snapshots differs" in it } }
            if (!staleKsp) gradleFailure(log)
            println("Retrying the JVM render without KSP's incremental classpath snapshot.")
            if (render(cmd + "-Pksp.incremental=false") != 0) gradleFailure(log)
        }
        (out / "variants.json").writeText(json(variants, indent = 2))
        println(json(index(app) + ("seconds" to JsonPrimitive(seconds(start)))))
    }

    fun index(app: App): JsonObject {
        sourceFiles.remove(app)
        declarations.keys.removeIf { it.first == app }
        val out = app.renderDir
        val light = linkedMapOf<String, JsonElement>()
        val dark = linkedMapOf<String, JsonElement>()
        var errors = 0
        val entries = trees(app).map { file ->
            val tree = file.readJson().obj
            val section = if (tree.bool("night")) dark else light
            tree.obj("tokens").forEach { (key, value) -> section.putIfAbsent(key, value) }
            val micro = out / "micro/${tree.str("id")}.size"
            val entry = tree.filterKeys { it !in setOf("semantics", "composables", "tokens", "trace") }.toMutableMap<String, Any?>()
            entry["elements"] = tree.arr("semantics").size
            entry["calls"] = tree.arr("composables").size
            if (micro.exists()) entry["micro"] = micro.readText().split('x').map { it.trim().toInt() }
            val hint = declaration(app, tree)
            val firstCall = tree.arr("composables").firstOrNull().obj
            if (hint != null) {
                entry["file"] = hint.first
                entry["line"] = hint.second
            } else if (firstCall.isNotEmpty()) {
                entry["file"] = firstCall["file"]
                entry["line"] = firstCall["line"]
            }
            if ("error" in tree) errors++
            entry
        }
        (out / "index.json").writeText(json(linkedMapOf(
            "app" to app.name, "title" to app.title, "targetSdk" to app.targetSdk(), "previews" to entries,
        ), indent = 1))
        (out / "tokens.json").writeText(json(linkedMapOf("light" to light, "dark" to dark), indent = 1))
        return JsonObject(linkedMapOf(
            "previews" to JsonPrimitive(entries.size), "errors" to JsonPrimitive(errors),
            "dialogs" to JsonPrimitive(entries.count { (it["dialog"] as? JsonElement).truth() }),
        ))
    }

    fun trees(app: App) = (app.renderDir / "trees").children().filter { it.extension == "json" }.sorted()

    private val sourceFiles = mutableMapOf<App, Map<String, List<Path>>>()
    private val declarations = mutableMapOf<Triple<App, String, String>, Pair<String, Int>?>()

    fun declaration(app: App, tree: JsonObject): Pair<String, Int>? {
        val cls = tree.str("class")
        val method = tree.str("method")
        val key = Triple(app, cls, method)
        if (key in declarations) return declarations[key]
        val pkg = cls.substringBeforeLast('.', "")
        val simple = cls.substringAfterLast('.')
        val fileName = (if (simple.endsWith("Kt")) simple.dropLast(2) else simple.substringBefore('$')) + ".kt"
        // JVM class names use Kotlin's declared package. The source directory may have a different path.
        val candidates = sourceFiles.getOrPut(app) { sources(app).distinct().groupBy { it.name } }
        val hint = candidates[fileName].orEmpty().mapNotNull { file ->
            val text = file.readText()
            val declaredPackage = packagePattern.find(text)?.groupValues?.get(1).orEmpty().replace("`", "")
            if (declaredPackage != pkg) return@mapNotNull null
            val line = text.lineSequence().indexOfFirst { "fun $method(" in it }
            if (line < 0) null else file.relativeTo(app.root).toString() to line + 1
        }.singleOrNull()
        declarations[key] = hint
        return hint
    }
}
