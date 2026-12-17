package mirror.cli

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import sun.misc.Signal
import java.net.URI
import java.net.URLEncoder
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.file.NoSuchFileException
import java.nio.file.Path
import java.time.Duration
import java.util.concurrent.TimeUnit
import kotlin.io.path.*

internal object Serve {
    fun run(app: App, port: Int = 8738) {
        Render.ensureLocalProperties(app)
        if (app.renderDir.isSymbolicLink() || Render.trees(app).isEmpty()) Update.render(app, null)
        val service = Workers(app, port)
        val hook = Thread { service.close() }
        Runtime.getRuntime().addShutdownHook(hook)
        val interrupt = Signal("INT")
        val thread = Thread.currentThread()
        val previous = Signal.handle(interrupt) { thread.interrupt() }
        try {
            try {
                service.start()
            } catch (failure: CliFailure) {
                println("Starting with batch rendering: ${failure.message}")
            }
            var seen = Changes.inputs(app.root)
            var metadata = Changes.metadata(app.root, seen.keys)
            var sources = sources(app, seen)
            println("watching for changes (Ctrl-C to stop)")
            while (true) {
                Thread.sleep(600)
                val current = Changes.inputs(app.root)
                if (current == seen) continue
                Thread.sleep(150)
                if (current != Changes.inputs(app.root)) continue
                val changed = Changes.between(seen, current)
                val started = tick()
                try {
                    val next = sources(app, current)
                    val nextMetadata = Changes.metadata(app.root, current.keys)
                    val selected = Update.select(app, next, summarize(sources, seen), summarize(next, current),
                        emptyMap(), emptyMap(), changed)
                    val rendered = if (changed.any { nextMetadata[it] != null && metadata[it] == nextMetadata[it] }) {
                        service.close()
                        Update.render(app, selected, rebuild = true)
                    } else service.refresh(selected, changed)
                    seen = current
                    metadata = nextMetadata
                    sources = next
                    println(json(mapOf("changed" to changed.size, "rendered" to rendered, "seconds" to seconds(started))))
                } catch (_: NoSuchFileException) {
                    continue
                } catch (failure: CliFailure) {
                    System.err.println(failure.message)
                    // Wait for another edit instead of compiling a broken snapshot repeatedly.
                    while (Changes.inputs(app.root) == current) Thread.sleep(600)
                }
            }
        } catch (_: InterruptedException) {
            Thread.interrupted()
        } finally {
            Signal.handle(interrupt, previous)
            service.close()
            Runtime.getRuntime().removeShutdownHook(hook)
        }
    }

    private fun sources(app: App, inputs: Map<String, String>) = inputs.keys.filter { it.endsWith(".kt") || it.endsWith(".java") }
        .associateWith { (app.root / it).readText() }

    private fun summarize(source: Map<String, String>, hashes: Map<String, String>) =
        source.mapValues { (path, text) -> Changes.code(text, hashes.getValue(path)) }

    internal class Workers(private val app: App, private val port: Int) : AutoCloseable {
        private val workers = mutableMapOf<String, Worker>()
        private val directory = (app.out / "render-service").createDirectories()
        private val session = app.copy(renderOutput = directory)
        private val variants = app.modules.associateWith(app::renderVariant)

        private fun command() = Render.command(session, Render.gradleProperties(session) + mapOf("serve" to "true") +
            variants.mapKeys { (module, _) -> "variant.$module" })

        private fun compile(tasks: List<String>, log: Path) {
            val child = process(command() + tasks, env = gradleEnv()).logged(log)
            if (withChild(child) { child.waitFor() } != 0) gradleFailure(log)
        }

        fun start() { get(app.modules.first()) }

        private fun get(module: String): Worker = workers.getOrPut(module) {
            val prefix = module.takeUnless { it == ":" }.orEmpty()
            val index = app.modules.indexOf(module)
            compile(listOf("$prefix:mirrorServeSpec", "$prefix:compile${variants.getValue(module)}UnitTestKotlin"),
                directory / "gradle-$index.log")
            Worker((directory / "serve-$index.json").readJson().obj, directory, index, if (index == 0) port else 0)
        }

        fun refresh(selected: Set<String>?, changed: Set<String>): Int {
            if (selected?.isEmpty() == true) return 0
            // Only the module's class directories can be hot-reloaded. Resource tables, another
            // module's classpath, and the preview catalog require a new sandbox.
            val owner = app.modules.singleOrNull { module ->
                val dir = app.moduleDir(module)
                changed.all { (app.root / it).startsWith(dir) } && changed.all { it.endsWith(".kt") }
            }
            if (selected == null || owner == null || changed.any { path ->
                    KotlinScan.items((app.root / path).readText()).any { it.keyword in setOf("class", "object", "interface") }
                }) {
                close()
                return Update.render(app, selected)
            }
            val ids = Render.trees(app).map { it.readJson().obj }.filter { "${it.str("class")}.${it.str("method")}" in selected }
            if (ids.any { tree -> Render.declaration(app, tree)?.first?.let { (app.root / it).startsWith(app.moduleDir(owner)) } != true }) {
                close()
                return Update.render(app, selected)
            }
            return try {
                refreshWorker(owner, ids)
            } catch (failure: Exception) {
                if (failure is InterruptedException) throw failure
                close()
                println("Render service retrying in a clean sandbox: ${failure.message}")
                Update.render(app, selected)
            }
        }

        private fun refreshWorker(owner: String, ids: List<JsonObject>): Int {
            val existing = workers[owner]
            val worker = get(owner)
            if (existing != null) {
                compile(listOf(worker.spec.str("compile")), directory / "compile.log")
                worker.call("POST", "/reload")
            }
            for (tree in ids) {
                val id = tree.str("id")
                val response = worker.call("GET", "/render?id=" + URLEncoder.encode(id, Charsets.UTF_8))
                if (response.str("id") != id) fail("Render service omitted $id")
            }
            for (tree in ids) {
                val id = tree.str("id")
                for (name in listOf("shots", "trees", "thumbs", "micro")) {
                    val targetDir = (app.renderDir / name).createDirectories()
                    targetDir.children().filter { it.name.substringBeforeLast('.') == id }.forEach { it.deleteExisting() }
                    for (entry in (directory / name).children().filter { it.name.substringBeforeLast('.') == id }) {
                        entry.copyFile(targetDir / entry.name)
                    }
                }
            }
            Render.index(app)
            return ids.size
        }

        override fun close() {
            workers.values.forEach(Worker::close)
            workers.clear()
        }
    }

    private class Worker(val spec: JsonObject, directory: Path, index: Int, requestedPort: Int) : AutoCloseable {
        private val client = HttpClient.newHttpClient()
        private val log = directory / "service-$index.log"
        private val child: Process
        private val port: Int

        init {
            val args = spec.arr("jvmArgs").strings + listOf("-Dcanvas.serve.port=$requestedPort",
                "-Dcanvas.serve.classes=" + spec.arr("classes").strings.joinToString(java.io.File.pathSeparator),
                "-cp", spec.arr("classpath").strings.joinToString(java.io.File.pathSeparator),
                "org.junit.runner.JUnitCore", "mirror.render.Serve")
            val argfile = directory / "service-$index.args"
            argfile.writeText(args.joinToString("\n", postfix = "\n") { arg ->
                "\"" + arg.replace("\\", "\\\\").replace("\"", "\\\"") + "\""
            })
            child = process(listOf(spec.str("java"), "@$argfile"), Path(spec.str("workingDir")),
                spec.obj("environment").mapValues { it.value.str }).logged(log)
            try {
                port = ready()
                println("render service ready on 127.0.0.1:$port")
            } catch (failure: Exception) {
                child.destroyForcibly()
                client.close()
                throw failure
            }
        }

        private fun ready(): Int {
            val started = tick()
            val pattern = Regex("mirror-serve ready on (\\d+)")
            while (child.isAlive && elapsed(started) < 180) {
                pattern.find(log.readText())?.let { return it.groupValues[1].toInt() }
                Thread.sleep(200)
            }
            fail("Render service did not start: $log\n${log.logTail(20)}")
        }

        fun call(method: String, path: String, timeout: Long = 120): JsonObject {
            val request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:$port$path"))
                .timeout(Duration.ofSeconds(timeout)).method(method, HttpRequest.BodyPublishers.noBody()).build()
            val response = client.send(request, HttpResponse.BodyHandlers.ofString())
            val data = Json.parseToJsonElement(response.body()).obj
            if (response.statusCode() >= 400) fail("Render service: ${data.str("error")}")
            return data
        }

        override fun close() {
            try {
                if (child.isAlive) call("POST", "/quit", 5)
            } catch (_: Exception) {
                child.destroy()
            }
            if (!child.waitFor(10, TimeUnit.SECONDS)) child.destroyForcibly()
            client.close()
        }
    }
}
