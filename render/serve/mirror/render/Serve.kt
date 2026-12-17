package mirror.render

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Composer
import androidx.compose.runtime.currentComposer
import androidx.compose.runtime.remember
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.net.InetSocketAddress
import java.net.URLClassLoader
import java.net.URLDecoder
import java.util.concurrent.CompletableFuture
import java.util.concurrent.LinkedBlockingQueue

/**
 * The render service: one Robolectric sandbox stays loaded and renders previews on request, so a code change costs
 * a recompile, a reload and the renders, not a Gradle test run. `mirror serve` launches it directly with the unit-test
 * JVM's classpath and flags; `mirror render` never runs it (init.gradle excludes it).
 *
 * HTTP on 127.0.0.1:`canvas.serve.port`, one request at a time on the test thread (Robolectric's main thread):
 * - `GET /render?id=<preview id>` renders into `canvas.out` like a batch render and answers with a summary;
 * - `POST /reload` loads the app's classes again from `canvas.serve.classes`, so later renders run the new code;
 * - `POST /quit` ends the process.
 */
@GraphicsMode(GraphicsMode.Mode.NATIVE)
// Match the batch renderer's isolated preview application.
@Config(sdk = [Config.NEWEST_SDK], shadows = [PreviewComponentFactory::class])
@RunWith(RobolectricTestRunner::class)
class Serve {

    @get:Rule
    val compose: ComposeTestRule = createEmptyComposeRule()

    private val jobs = LinkedBlockingQueue<() -> Unit>()
    private var quit = false
    private var code: AppCode? = null

    @Test
    fun serve() {
        val port = System.getProperty("canvas.serve.port")?.toIntOrNull() ?: return
        val classDirs = (System.getProperty("canvas.serve.classes") ?: "").split(File.pathSeparator)
            .filter { it.isNotBlank() }.map(::File)
        val renderer = Renderer(compose)
        val entries = Catalog.entries.associateBy { it.id }

        val server = HttpServer.create(InetSocketAddress("127.0.0.1", port), 0)
        server.createContext("/render") { ex ->
            respond(ex) {
                val id = query(ex)["id"] ?: error("missing id")
                val entry = entries[id] ?: error("no preview $id")
                onMain {
                    val content = code?.content(entry)
                    check(code == null || content != null) { "Reloaded preview shape changed for $id" }
                    val data = renderer.render(entry, content = content, checkRepeatability = true)
                    mapOf("id" to id, "ms" to data["ms"], "hash" to data["hash"], "size" to data["size"],
                        "reloaded" to (content != null))
                }
            }
        }
        server.createContext("/reload") { ex ->
            respond(ex) {
                onMain {
                    val started = System.nanoTime()
                    code = AppCode(classDirs, Serve::class.java.classLoader!!)
                    mapOf("generation" to AppCode.generation, "ms" to (System.nanoTime() - started) / 1_000_000)
                }
            }
        }
        server.createContext("/quit") { ex -> respond(ex) { onMain { quit = true; mapOf("bye" to true) } } }
        server.start()
        println("mirror-serve ready on ${server.address.port} with ${entries.size} previews")
        System.out.flush()
        try {
            while (!quit) jobs.take().invoke()
        } finally {
            server.stop(0)
        }
    }

    /** Runs [block] on the test thread and waits for it: Compose and Robolectric only work there. */
    private fun <T> onMain(block: () -> T): T {
        val result = CompletableFuture<T>()
        jobs.put { runCatching(block).fold(result::complete, result::completeExceptionally) }
        return result.get()
    }

    private fun respond(ex: HttpExchange, block: () -> Map<String, Any?>) {
        val (status, body) = try {
            200 to Json.encode(block())
        } catch (t: Throwable) {
            val root = generateSequence(t) { it.cause?.takeIf { c -> c !== it } }.last()
            500 to Json.encode(mapOf("error" to root.toString().take(600)))
        }
        val bytes = body.toByteArray()
        ex.responseHeaders.add("Content-Type", "application/json")
        ex.sendResponseHeaders(status, bytes.size.toLong())
        ex.responseBody.use { it.write(bytes) }
    }

    private fun query(ex: HttpExchange): Map<String, String> =
        (ex.requestURI.rawQuery ?: "").split('&').filter { '=' in it }.associate {
            URLDecoder.decode(it.substringBefore('='), "UTF-8") to URLDecoder.decode(it.substringAfter('='), "UTF-8")
        }
}

/**
 * The app's own classes, loaded fresh from its compiler output. Everything else (Android, Compose, libraries, R)
 * still comes from the sandbox, so a reload swaps only the app's code and costs no Robolectric startup.
 */
class AppCode(dirs: List<File>, parent: ClassLoader) {
    private val loader = ChildFirst(dirs.map { it.toURI().toURL() }.toTypedArray(), parent)

    init {
        generation++
    }

    /**
     * The preview's function from the reloaded classes. A preview with a @PreviewParameter takes the same value index
     * from its provider, also reloaded. Null when the function is not found; the caller then renders the scanned code.
     */
    fun content(entry: Entry): (@Composable () -> Unit)? {
        val cls = loader.loadClass(entry.preview.declaringClass)
        val index = entry.preview.previewIndex
        val tail = arrayOf(Composer::class.java, Int::class.javaPrimitiveType)
        val method = cls.declaredMethods.firstOrNull { m ->
            m.name == entry.preview.methodName && m.parameterTypes.size == (if (index == null) 2 else 3) &&
                m.parameterTypes.takeLast(2).toTypedArray().contentEquals(tail)
        } ?: return null
        method.isAccessible = true
        if (index == null) return { Invoke(method, emptyArray()) }
        val param = method.parameterAnnotations[0].filterIsInstance<PreviewParameter>().firstOrNull() ?: return null
        return {
            val value = remember {
                val provider = param.provider.java.getDeclaredConstructor().apply { isAccessible = true }.newInstance()
                provider.values.elementAt(index)
            }
            Invoke(method, arrayOf(value))
        }
    }

    companion object {
        var generation = 0
    }
}

@Composable
private fun Invoke(method: java.lang.reflect.Method, args: Array<Any?>) {
    method.invoke(null, *args, currentComposer, 0)
}

/** Loads a class from its own directories first, so the app's classes are always the newly compiled ones. */
private class ChildFirst(urls: Array<java.net.URL>, parent: ClassLoader) : URLClassLoader(urls, parent) {
    override fun loadClass(name: String, resolve: Boolean): Class<*> = synchronized(this) {
        val cls = findLoadedClass(name) ?: try {
            findClass(name)
        } catch (_: ClassNotFoundException) {
            return super.loadClass(name, resolve)
        }
        if (resolve) resolveClass(cls)
        cls
    }
}
