package mirror.cli

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import java.awt.Rectangle
import java.net.InetSocketAddress
import java.net.URI
import java.net.http.HttpClient
import java.net.http.WebSocket
import java.nio.ByteBuffer
import java.nio.file.Path
import java.util.Base64
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ExecutorCompletionService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import java.util.concurrent.atomic.AtomicInteger
import kotlin.io.path.*
import kotlin.math.ceil
import kotlin.math.roundToInt

internal object Verify {
    private val chromePaths = listOf(
        "/Applications/Google Chrome.app/Contents/MacOS/Google Chrome",
        "/Applications/Chromium.app/Contents/MacOS/Chromium",
        "/usr/bin/google-chrome", "/usr/bin/chromium", "/usr/bin/chromium-browser",
    )
    internal const val TOLERANCE = 8
    private const val MATCH = 0.005
    private const val CLOSE = 0.03
    const val DEFAULT_WORKERS = 4
    private const val CAPTURES_PER_BROWSER = 256
    const val PICTURE_BATCH = 128
    val screen = Regex("""-w(\d+)dp-h(\d+)dp-""")

    fun density(meta: JsonObject?): Double = meta?.str("qualifiers")?.split('-')?.firstNotNullOfOrNull { qualifier ->
        when (qualifier) {
            "ldpi" -> .75
            "mdpi" -> 1.0
            "tvdpi" -> 213.0 / 160
            "hdpi" -> 1.5
            "xhdpi" -> 2.0
            "xxhdpi" -> 3.0
            "xxxhdpi" -> 4.0
            else -> if (qualifier.endsWith("dpi")) qualifier.removeSuffix("dpi").toIntOrNull()?.div(160.0) else null
        }
    } ?: 2.0

    private fun findChrome(): String? {
        val paths = listOfNotNull(System.getenv("MIRROR_CHROME") ?: System.getenv("CANVAS_CHROME")) + chromePaths
        paths.firstOrNull { it.isNotEmpty() && Path(it).exists() }?.let { return it }
        val search = System.getenv("PATH").orEmpty().split(java.io.File.pathSeparator)
        for (name in listOf("google-chrome", "chromium")) for (dir in search) {
            val candidate = Path(dir) / name
            if (candidate.isRegularFile() && candidate.isExecutable()) return candidate.toString()
        }
        return null
    }

    class Browser(scale: Double = 2.0, width: Int = 411, height: Int = 891) : AutoCloseable {
        private val chrome = findChrome() ?: fail("Chrome not found; set MIRROR_CHROME")
        private val profile = createTempDirectory("mirror-chrome-")
        private val client = HttpClient.newHttpClient()
        private val pending = ConcurrentHashMap<Int, CompletableFuture<JsonObject>>()
        private val messageId = AtomicInteger()
        @Volatile private var disconnected: Throwable? = null
        private var socket: WebSocket? = null
        private lateinit var session: String
        private var connected = false
        private val child = process(listOf(
            chrome, "--headless=new", "--remote-debugging-port=0", "--user-data-dir=$profile",
            "--use-mock-keychain", "--password-store=basic",
            "--no-first-run", "--no-default-browser-check", "--hide-scrollbars", "--mute-audio",
            "--force-device-scale-factor=${general(scale)}", "--window-size=$width,$height",
            "--use-angle=swiftshader", "--enable-unsafe-swiftshader", "--font-render-hinting=none", "about:blank",
        )).redirectOutput(ProcessBuilder.Redirect.DISCARD).redirectError(ProcessBuilder.Redirect.DISCARD).start()
        private val shutdown = Thread { closeBrowser() }

        init {
            Runtime.getRuntime().addShutdownHook(shutdown)
            try {
                val endpoint = profile / "DevToolsActivePort"
                val start = tick()
                while (socket == null && elapsed(start) < 60.0) {
                    check(child.isAlive) { "Chrome exited" }
                    val lines = if (endpoint.exists()) endpoint.readLines() else emptyList()
                    if (lines.size >= 2 && lines[1].startsWith('/')) {
                        val uri = URI.create("ws://127.0.0.1:${lines[0]}${lines[1]}")
                        socket = client.newWebSocketBuilder().connectTimeout(java.time.Duration.ofSeconds(10))
                            .buildAsync(uri, Listener()).get(10, TimeUnit.SECONDS)
                    } else Thread.sleep(25)
                }
                check(socket != null) { "Chrome did not open its DevTools endpoint" }
                val target = call("Target.createTarget", params = mapOf("url" to "about:blank")).str("targetId")
                session = call("Target.attachToTarget", params = mapOf("targetId" to target, "flatten" to true)).str("sessionId")
                call("Page.enable", true)
                metrics(width, height, scale)
                // Match the JVM preview's timezone for Intl and JavaScript date formatting.
                call("Emulation.setTimezoneOverride", true, mapOf("timezoneId" to "UTC"))
                call("Emulation.setDefaultBackgroundColorOverride", true,
                    mapOf("color" to mapOf("r" to 0, "g" to 0, "b" to 0, "a" to 0)))
                connected = true
            } catch (failure: Throwable) {
                close()
                throw failure
            }
        }

        private inner class Listener : WebSocket.Listener {
            private var fragments = StringBuilder()
            override fun onOpen(webSocket: WebSocket) {
                webSocket.request(1)
            }
            override fun onText(webSocket: WebSocket, data: CharSequence, last: Boolean): CompletableFuture<*>? {
                fragments.append(data)
                if (last) {
                    val response = Json.parseToJsonElement(fragments.toString()).obj
                    // A large encoded frame can arrive in many fragments. Release that buffer
                    // after delivery instead of keeping the largest frame alive for the session.
                    if (fragments.capacity() > 64 * 1024) fragments = StringBuilder()
                    else fragments.setLength(0)
                    val id = response["id"]?.int
                    if (id != null) pending[id]?.complete(response)
                }
                webSocket.request(1)
                return null
            }
            override fun onError(webSocket: WebSocket, error: Throwable) {
                disconnected = error
                pending.values.forEach { it.completeExceptionally(error) }
            }
            override fun onClose(webSocket: WebSocket, statusCode: Int, reason: String): CompletableFuture<*>? {
                onError(webSocket, IllegalStateException("Chrome exited"))
                return null
            }
        }

        fun call(method: String, inSession: Boolean = false, params: Map<String, Any> = emptyMap(), timeout: Long = 60): JsonObject {
            val id = messageId.incrementAndGet()
            val msg = linkedMapOf<String, Any>("id" to id, "method" to method, "params" to params)
            if (inSession) msg["sessionId"] = session
            val result = CompletableFuture<JsonObject>()
            pending[id] = result
            try {
                disconnected?.let { throw it }
                socket!!.sendText(json(msg), true).get(timeout, TimeUnit.SECONDS)
                val response = result.get(timeout, TimeUnit.SECONDS)
                if ("error" in response) error("$method: ${response.obj("error").str("message")}")
                return response.obj("result")
            } finally {
                pending.remove(id)
            }
        }

        fun eval(expression: String, timeout: Long = 60): String =
            call("Runtime.evaluate", true, mapOf("expression" to expression, "returnByValue" to true), timeout = timeout)
                .obj("result").str("value")

        fun navigate(url: String) = call("Page.navigate", true, mapOf("url" to url))

        fun metrics(width: Int, height: Int, scale: Double = 2.0) {
            call("Emulation.setDeviceMetricsOverride", true, mapOf(
                "width" to width, "height" to height, "deviceScaleFactor" to scale, "mobile" to false,
            ))
        }

        override fun close() {
            Runtime.getRuntime().removeShutdownHook(shutdown)
            closeBrowser()
        }

        private fun closeBrowser() {
            if (connected && child.isAlive) runCatching { call("Browser.close", timeout = 2) }
            else child.destroy()
            socket?.abort()
            if (!child.waitFor(2, TimeUnit.SECONDS)) {
                // Chrome can keep its disposable profile open after the DevTools connection closes.
                child.destroy()
                if (!child.waitFor(2, TimeUnit.SECONDS)) child.destroyForcibly().waitFor()
            }
            client.close()
            runCatching { profile.removeTree() }
        }
    }

    class StaticServer(private val directory: Path, private val manifest: Path? = null,
                       private val manifestData: ByteArray? = null,
                       record: ((HttpExchange) -> Unit)? = null) : AutoCloseable {
        private val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        private val executor = Executors.newCachedThreadPool { task -> Thread(task, "mirror-http").apply { isDaemon = true } }
        val base = "http://127.0.0.1:${server.address.port}"

        init {
            server.executor = executor
            server.createContext("/", ::serve)
            if (record != null) server.createContext("/__record", record)
            server.start()
        }

        private fun serve(exchange: HttpExchange) = exchange.use {
            val relative = exchange.requestURI.path.trimStart('/')
            if (relative == "manifest.json" && manifestData != null) {
                exchange.responseHeaders.set("Content-Type", "application/json")
                exchange.sendResponseHeaders(200, manifestData.size.toLong())
                exchange.responseBody.write(manifestData)
                return@use
            }
            val requested = if (relative == "manifest.json" && manifest != null) manifest
                else directory.resolve(relative).normalize()
            val file = if (requested.isDirectory()) requested / "index.html" else requested
            if (!file.startsWith(directory) || !file.isRegularFile()) {
                exchange.sendResponseHeaders(404, -1)
                return@use
            }
            val type = when (file.extension.lowercase()) {
                "html" -> "text/html"
                "wasm" -> "application/wasm"
                "mjs", "js" -> "text/javascript"
                "json", "map" -> "application/json"
                "png" -> "image/png"
                "xml" -> "application/xml"
                "jpg", "jpeg" -> "image/jpeg"
                "webp" -> "image/webp"
                "ttf" -> "font/ttf"
                "otf" -> "font/otf"
                "css" -> "text/css"
                else -> "application/octet-stream"
            }
            exchange.responseHeaders.set("Content-Type", type)
            // The distribution is fixed for the lifetime of this server. Reuse the Wasm and fonts across navigations.
            exchange.responseHeaders.set("Cache-Control", "private, max-age=3600")
            if (exchange.requestMethod == "HEAD") {
                exchange.responseHeaders.set("Content-Length", file.fileSize().toString())
                exchange.sendResponseHeaders(200, -1)
            } else {
                exchange.sendResponseHeaders(200, file.fileSize())
                file.inputStream().use { it.copyTo(exchange.responseBody) }
            }
        }

        override fun close() {
            server.stop(0)
            executor.shutdownNow()
        }
    }

    private data class Capture(
        val png: ByteArray? = null, val raster: Png.Image? = null, val error: String? = null, val retried: Boolean = false,
        val placeholders: JsonArray? = null,
    )

    private class CaptureWorker(
        private val base: String, private val settle: Double, private val timeout: Double,
        private val query: String, private val reusePage: Boolean, private val markersOnly: Boolean = false,
    ) : AutoCloseable {
        private var browser: Browser? = null
        private var captured = 0

        fun capture(id: String, meta: JsonObject): Capture {
            val alreadyUsed = captured > 0
            val result = attempt(id, meta, reusePage)
            val clean = result.error == null || (markersOnly && result.error.startsWith("Live preview failed: "))
            if (clean && captured < CAPTURES_PER_BROWSER) return result
            close()
            if (clean || !alreadyUsed) return result
            // A stuck page or renderer must not affect subsequent previews. Give this preview
            // the same readiness budget in a new browser with the standalone page.
            return try {
                attempt(id, meta, reusable = false).copy(retried = true)
            } finally {
                close()
            }
        }

        private fun attempt(id: String, meta: JsonObject, reusable: Boolean): Capture {
            val active = browser ?: Browser().also { browser = it }
            val screenSize = screen.find(meta.str("qualifiers"))
            val width = screenSize?.groupValues?.get(1)?.toInt() ?: 411
            val height = screenSize?.groupValues?.get(2)?.toInt() ?: 891
            val density = density(meta)
            return try {
                active.metrics(width, height, density)
                val start: Long
                if (reusable && captured > 0) {
                    start = tick()
                    check(active.eval("window.__canvasVerifyPreview(${json(id)})", timeout = ceil(timeout).toLong().coerceAtLeast(1)) == "started") {
                        "Verification page could not start $id"
                    }
                } else {
                    val url = "$base/index.html?id=$id&clock=1000" +
                        when {
                            markersOnly -> "&__canvasVerify=1&__canvasMarkers=1"
                            reusable -> "&__canvasVerify=1"
                            query.isEmpty() -> ""
                            else -> "&$query"
                        }
                    active.navigate(url)
                    start = tick()
                }
                readCapture(active, settle, timeout, density, start, markersOnly)
            } catch (error: InterruptedException) {
                throw error
            } catch (error: Exception) {
                Capture(error = error.message ?: error.toString())
            } finally {
                captured++
            }
        }

        override fun close() {
            val active = browser
            browser = null
            captured = 0
            active?.close()
        }
    }

    private fun readCapture(browser: Browser, settle: Double, timeout: Double, density: Double, start: Long,
                            markersOnly: Boolean): Capture {
        var state = ""
        while (elapsed(start) < timeout) {
            val remaining = ceil(timeout - elapsed(start)).toLong().coerceAtLeast(1)
            state = try {
                browser.eval("""
                    (() => {
                        const ready = document.body && document.body.dataset.ready;
                        if (ready) return document.body.dataset.bounds || 'none';
                        const status = document.getElementById('status')?.textContent || '';
                        return status.startsWith('Live preview failed: ') ? status : '';
                    })()
                """.trimIndent(), timeout = remaining)
            } catch (_: TimeoutException) {
                break
            }
            if (state.isNotEmpty()) break
            Thread.sleep(100)
        }
        if (state.startsWith("Live preview failed: ")) return Capture(error = state)
        if (state.isEmpty()) {
            val err = runCatching {
                browser.eval("(document.getElementById('status') || {}).textContent || ''", timeout = 2)
            }.getOrDefault("")
            return Capture(error = "not ready after ${general(timeout)}s" + if (err.isNotEmpty()) ": $err" else "")
        }
        if (markersOnly) {
            val markers = browser.eval("document.body.dataset.placeholders || '[]'")
            return Capture(placeholders = Json.parseToJsonElement(markers) as JsonArray)
        }
        Thread.sleep((settle * 1000).toLong())
        val bounds = browser.eval("document.body.dataset.bounds || ''")
        if (bounds.isEmpty()) return Capture(error = "no content bounds")
        val (x, y, w, h) = bounds.split(',').map { it.toDouble() }
        if (w <= 0 || h <= 0) return Capture(error = "empty content (${general(w)}×${general(h)})")
        // Android verification displays Skia's encoded frame in an img. Read those pixels
        // directly so Chrome's compositing and premultiplication cannot change the sample.
        val encoded = browser.eval("""document.querySelector('#root > img[src^="data:image/png;base64,"]')?.src || ''""")
        if (encoded.startsWith("data:image/png;base64,")) {
            val source = Base64.getDecoder().decode(encoded.substringAfter(','))
            val region = Rectangle((x * density).roundToInt(), (y * density).roundToInt(),
                (w * density).roundToInt(), (h * density).roundToInt())
            val raster = runCatching { Png.read(source, region) }.getOrNull()
            if (raster != null) return Capture(raster = raster)
        }
        val shot = browser.call("Page.captureScreenshot", true, mapOf(
            "format" to "png", "captureBeyondViewport" to true,
            "clip" to mapOf("x" to x, "y" to y, "width" to w, "height" to h, "scale" to 1),
        ))
        return Capture(png = Base64.getDecoder().decode(shot.str("data")))
    }

    internal data class BoardImages(val direct: ByteArray, val tile: ByteArray, val gpu: ByteArray,
                                   val saved: ByteArray?, val gpuOnly: Boolean)

    internal class BoardCapture(browser: Browser, base: String, timeout: Double, packaged: Boolean = false) {
        init {
            browser.navigate(base + "/live/index.html?board=1&check=1" + if (packaged) "&images=packaged" else "")
            val started = tick()
            // A large app's WASM can hold the page's main thread past one poll on a busy machine; that is still loading.
            val limit = maxOf(timeout, 120.0)
            while (runCatching { browser.eval("String(!!window.boardRenderer?.check)", timeout = 5) }
                    .getOrElse { if (it is TimeoutException) "" else throw it } != "true") {
                if (elapsed(started) > limit) fail("WASM board did not load")
                Thread.sleep(50)
            }
        }

        fun capture(browser: Browser, id: String, timeout: Double): BoardImages {
            val result = browser.call("Runtime.evaluate", true, mapOf(
                "expression" to """
                    new Promise((resolve) => {
                        const id = ${json(id)};
                        const timer = setTimeout(() => resolve("error: board capture timed out"), ${(timeout * 1000).toLong()});
                        window.boardNotice = (received, state, value) => {
                            if (received !== id) return;
                            clearTimeout(timer);
                            resolve(state.startsWith("verified") ? state + "," + value : "error: " + value);
                        };
                        window.boardRenderer.check(id);
                    })
                """.trimIndent(), "awaitPromise" to true, "returnByValue" to true,
            ), timeout = ceil(timeout).toLong() + 5).obj("result").str("value")
            check(!result.startsWith("error: ")) { result.removePrefix("error: ") }
            val captures = result.split(",")
            check(captures.size in 4..5) { "Incomplete board capture" }
            val (direct, tile, gpu) = captures.drop(1).map(Base64.getDecoder()::decode)
            val saved = captures.getOrNull(4)?.takeIf(String::isNotEmpty)?.let(Base64.getDecoder()::decode)
            return BoardImages(direct, tile, gpu, saved, captures.first() == "verified-gpu")
        }
    }

    fun checkRecordings(base: String, pictures: JsonObject, packaged: Boolean = false,
                        stills: Set<String> = emptySet(), save: (String, ByteArray) -> Unit = { _, _ -> }): Map<String, String> {
        val batches = (pictures.keys + stills).chunked(PICTURE_BATCH)
        // Validation runs in independent browsers. Merge in submission order
        // so parallel checks cannot affect the manifest or pack layout.
        return Executors.newVirtualThreadPerTaskExecutor().use { pool ->
            batches.map { batch ->
                pool.submit<Map<String,String>> {
                    BoardPictures.withBrowserSlot { checkBatch(base, pictures, packaged, stills, save, batch) }
                }
            }.flatMap { it.get().entries }.associate { it.toPair() }
        }
    }

    private fun checkBatch(base: String, pictures: JsonObject, packaged: Boolean, stills: Set<String>,
                           save: (String, ByteArray) -> Unit, batch: List<String>): Map<String,String> {
        val rejected = linkedMapOf<String, String>()
        Browser().use { browser ->
            val checker = BoardCapture(browser, base, 30.0, packaged)
            for (id in batch) {
                val reason = try {
                    val images = checker.capture(browser, id, 30.0)
                    if (id in stills) save(id, images.direct)
                    pictures[id]?.let { replayMismatch(images, it.obj) }
                } catch (error: IllegalStateException) {
                    "Fresh draw or replay failed: ${error.message}"
                }
                if (reason != null) rejected[id] = reason
            }
        }
        return rejected
    }

    private fun replayMismatch(images: BoardImages, meta: JsonObject): String? {
        val saved = images.saved ?: return "Packed picture could not be decoded"
        val density = meta["density"].double
        val w = (meta["w"].double * density).roundToInt()
        val h = (meta["h"].double * density).roundToInt()
        // Both captures use the fresh crop, so a larger saved tile could otherwise
        // pass by clipping. Compare its own extent with the fresh PNG's IHDR first.
        val png = ByteBuffer.wrap(images.direct)
        val width = png.getInt(16)
        val height = png.getInt(20)
        if (width != w || height != h) return "Recorded ${w}×$h, fresh draw ${width}×$height"
        if (saved.contentEquals(images.direct)) return null
        val changed = Png.compare(Png.read(images.direct), Png.read(saved), 0).different
        return if (changed == 0) null else "Replay differs from fresh draw at $changed pixels"
    }

    fun run(
        app: App, only: String = "", settle: Double = 1.0, timeout: Double = 30.0, query: String = "",
        quiet: Boolean = false, saveImages: Boolean = true, board: Boolean = false, repeatReference: Path? = null,
        development: Boolean = false,
        workers: Int = DEFAULT_WORKERS, freshPage: Boolean = false,
    ) {
        val dist = app.out / "live/dist"
        val site = if (board) Board.build(app, development = development) else dist
        val registry = (if (board) site / "live" else site) / "registry.json"
        if (!registry.exists()) fail("No live build; run: mirror live ${app.name}")
        val ids = registry.readJson().obj.arr("ids").strings
        val index = renderIndex(app.renderDir)
        val repeatIndex = repeatReference?.let(::renderIndex).orEmpty()
        val out = app.out / if (board) "verify-board" else "verify"
        out.removeTree()
        out.createDirectories()
        if (saveImages) {
            (out / "live").createDirectory()
            (out / "diff").createDirectory()
        }
        val filter = only.takeIf { it.isNotEmpty() }?.toRegex()
        fun verify(id: String, capture: (String, JsonObject) -> Pair<Capture, BoardImages?>): Map<String, Any?> {
            val meta = index[id]
            val row = linkedMapOf<String, Any?>("id" to id, "file" to meta?.get("file"), "line" to meta?.get("line"))
            val jvmFile = app.renderDir / "shots/$id.png"
            if (meta == null || meta.bool("error") || !jvmFile.exists()) {
                row["status"] = "no-jvm-render"
                row["note"] = if (meta?.bool("error") == true) "JVM: ${meta.str("error")}".takeChars(200) else "not in render index"
                return row
            }
            val started = tick()
            val (got, boardImages) = capture(id, meta)
            if (got.retried) row["retried"] = true
            row["ms"] = (elapsed(started) * 1000).toInt()
            if (got.error != null) {
                row["status"] = "live-error"
                row["note"] = got.error
                return row
            }
            val a = Png.read(jvmFile)
            val b = got.raster ?: Png.read(checkNotNull(got.png))
            if (saveImages) {
                val liveFile = out / "live/$id.png"
                if (got.png == null) Png.write(liveFile, b) else liveFile.writeBytes(got.png)
            }
            val cmp = Png.compare(a, b, TOLERANCE)
            if (boardImages != null) {
                val standalone = app.out / "verify/live/$id.png"
                val direct = Png.read(boardImages.direct)
                val picture = b
                val gpu = if (boardImages.gpuOnly) b else Png.read(boardImages.gpu)
                row["backend"] = if (boardImages.gpuOnly) "GPU" else "raster"
                row["recordingPixelsDifferent"] = Png.compare(direct, picture, 0).different
                row["serializedPixelsDifferent"] = boardImages.saved?.let { Png.compare(picture, Png.read(it), 0).different }
                if (standalone.isRegularFile()) {
                    val single = Png.read(standalone)
                    row["standalonePixelsDifferent"] = Png.compare(single, picture, 0).different
                    row["standaloneGpuPixelsDifferent"] = Png.compare(single, gpu, 0).different
                }
                row["gpuPixelsDifferent"] = Png.compare(direct, gpu, 0).different
                row["gpuRatio"] = rounded(Png.compare(direct, gpu, TOLERANCE).ratio, 5)
                row["directJvmRatio"] = rounded(Png.compare(a, direct, TOLERANCE).ratio, 5)
            }
            val ratio = rounded(cmp.ratio, 5)
            val status = when {
                meta.bool("nondeterministic") || changedOnRepeat(meta, repeatIndex[id]) -> "nondeterministic"
                cmp.ratio <= MATCH -> "match"
                cmp.ratio <= CLOSE -> "close"
                else -> "differs"
            }
            row.putAll(linkedMapOf("jvm" to cmp.size, "live" to cmp.other, "ratio" to ratio, "max" to cmp.max, "status" to status))
            if (status == "nondeterministic") {
                row["note"] = "JVM pixels changed between captures"
            } else if (meta.bool("repeatError")) {
                row["note"] = "JVM repeat: ${meta.str("repeatError")}".takeChars(200)
            }
            if (saveImages && cmp.different != 0) Png.write(out / "diff/$id.png", Png.diffImage(a, cmp))
            if (!quiet) println("${status.padEnd(16)} ${fixed(ratio, 4).padStart(8)}  $id")
            return row
        }

        val start = tick()
        val selected = ids.filter { filter == null || filter.containsMatchIn(it) }
        val rows = StaticServer(site).use { server ->
            if (board) {
                Browser().use { browser ->
                    val boardCapture = BoardCapture(browser, server.base, timeout)
                    selected.map { id ->
                        verify(id) { previewId, _ ->
                            try {
                                val images = boardCapture.capture(browser, previewId, timeout)
                                Capture(png = images.tile) to images
                            } catch (error: Exception) {
                                Capture(error = error.message ?: error.toString()) to null
                            }
                        }
                    }
                }
            } else {
                val page = dist / "index.html"
                val reusePage = !freshPage && query.isEmpty() && page.isRegularFile() &&
                    """<meta name="canvas-verify-worker" content="1">""" in page.readText()
                captureInParallel(selected, workers, { CaptureWorker(server.base, settle, timeout, query, reusePage) }) { id, worker ->
                    verify(id) { previewId, meta -> worker.capture(previewId, meta) to null }
                }
            }
        }
        val counts = rows.groupingBy { it["status"] as String }.eachCount()
        val report = linkedMapOf("app" to app.name, "when" to now(), "seconds" to seconds(start), "tolerance" to TOLERANCE,
            "thresholds" to linkedMapOf("match" to MATCH, "close" to CLOSE), "counts" to counts, "previews" to rows)
        (out / "verify.json").writeText(json(report, indent = 1))
        (out / "verify.md").writeText(markdown(app.name, counts, rows, board))
        println(json(counts))
    }

    fun placeholders(app: App, dist: Path, ids: List<String>): Map<String, JsonArray>? {
        if (findChrome() == null) {
            System.err.println("Warning: Chrome unavailable for detecting partial live frames. Set MIRROR_CHROME and rebuild live.")
            return null
        }
        val index = if ((app.renderDir / "index.json").isRegularFile()) renderIndex(app.renderDir) else emptyMap()
        println("Checking ${ids.size} live frames for placeholders")
        return StaticServer(dist).use { server ->
            val captures = captureInParallel(ids, DEFAULT_WORKERS, {
                CaptureWorker(server.base, settle = 0.0, timeout = 30.0, query = "", reusePage = true, markersOnly = true)
            }) { id, worker -> worker.capture(id, index[id] ?: JsonObject(emptyMap())) }
            val unavailable = captures.count { it.placeholders == null && it.error?.startsWith("Live preview failed: ") != true }
            if (unavailable > 0) System.err.println("Warning: could not check $unavailable live frames for placeholders")
            ids.zip(captures).mapNotNull { (id, capture) ->
                capture.placeholders?.takeIf { it.isNotEmpty() }?.let { id to it }
            }.toMap()
        }
    }

    private fun <T : Any> captureInParallel(
        ids: List<String>, workers: Int, newWorker: () -> CaptureWorker,
        capture: (String, CaptureWorker) -> T,
    ): List<T> {
        if (ids.isEmpty()) return emptyList()
        val next = AtomicInteger()
        val rows = MutableList<T?>(ids.size) { null }
        val count = minOf(workers, ids.size)
        Executors.newFixedThreadPool(count).use { executor ->
            val completed = ExecutorCompletionService<Unit>(executor)
            repeat(count) {
                completed.submit {
                    newWorker().use { worker ->
                        while (true) {
                            val position = next.getAndIncrement()
                            if (position >= ids.size) break
                            rows[position] = capture(ids[position], worker)
                        }
                    }
                }
            }
            try {
                repeat(count) { completed.take().get() }
            } finally {
                executor.shutdownNow()
            }
        }
        return rows.map { checkNotNull(it) }
    }

    private fun renderIndex(directory: Path): Map<String, JsonObject> {
        val index = directory / "index.json"
        if (!index.isRegularFile()) fail("No render index in $directory")
        return index.readJson().obj.arr("previews").map { it.obj }.associateBy { it.str("id") }
    }

    private fun changedOnRepeat(first: JsonObject, second: JsonObject?): Boolean {
        if (second == null || second.bool("error")) return false
        val sameConfig = listOf("qualifiers", "fontScale", "widthDp", "heightDp", "previewIndex",
            "showBackground", "backgroundColor", "showSystemUi").all { first[it] == second[it] }
        return sameConfig && first.bool("hash") && second.bool("hash") && first["hash"] != second["hash"]
    }

    private fun markdown(app: String, counts: Map<String, Int>, rows: List<Map<String, Any?>>, board: Boolean): String = buildString {
        appendLine("# ${if (board) "Board" else "Live"} vs JVM: $app")
        appendLine()
        appendLine("Pixels differ when any channel moves more than $TOLERANCE/255. match ≤ ${percent(MATCH, 1)}, close ≤ ${percent(CLOSE, 0)}.")
        appendLine()
        if (board) {
            val captured = rows.count { it["gpuPixelsDifferent"] != null }
            val pictureExact = rows.count { it["recordingPixelsDifferent"] == 0 }
            val gpuExact = rows.count { it["gpuPixelsDifferent"] == 0 }
            appendLine("Exact pixels against the settled direct draw — 1× board $pictureExact/$captured, GPU replay $gpuExact/$captured.")
            val serialized = rows.count { it["serializedPixelsDifferent"] != null }
            val serializedExact = rows.count { it["serializedPixelsDifferent"] == 0 }
            appendLine("Saved pictures pixel-identical to the live recording — $serializedExact/$serialized ($captured compared previews).")
            val paired = rows.count { it["standalonePixelsDifferent"] != null }
            if (paired > 0) {
                val exact = rows.count { it["standalonePixelsDifferent"] == 0 }
                appendLine("Exact pixels against saved single-preview captures — $exact/$paired.")
            }
            appendLine()
        }
        appendLine(counts.toSortedMap().entries.joinToString(" · ") { "${it.key}: ${it.value}" })
        appendLine()
        appendLine("| status | differs | JVM px | live px | preview | note |")
        appendLine("|---|---:|---|---|---|---|")
        val order = listOf("differs", "live-error", "nondeterministic", "close", "no-jvm-render", "match")
        fun size(value: Any?) = (value as? List<*>)?.joinToString("×").orEmpty()
        for (r in rows.sortedWith(compareBy({ order.indexOf(it["status"]) }, { -(it["ratio"] as? Double ?: 0.0) }))) {
            appendLine("| ${r["status"]} | ${percent(r["ratio"] as? Double ?: 0.0, 2)} | ${size(r["jvm"])} | " +
                "${size(r["live"])} | `${shortId(r["id"].toString())}` | ${r["note"] ?: ""} |")
        }
    }

    fun shortId(id: String): String {
        val parts = id.split('.')
        return parts.drop(parts.indexOfFirst { it.firstOrNull()?.isUpperCase() == true }.coerceAtLeast(0)).joinToString(".")
    }
}
