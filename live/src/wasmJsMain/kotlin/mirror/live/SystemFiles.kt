package mirror.live

import android.os.VirtualFiles
import kotlinx.coroutines.await
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Robolectric's font metadata and on-demand system font files at their Android paths. */
object SystemFiles {
    private const val MANIFEST = "system/font-files.txt"
    private const val FONT_MAP = "system/font-map.bin"
    private val loadLock = Mutex()
    private var packagedPaths: Set<String>? = null
    private var fontMap: ByteArray? = null

    internal fun exists(path: String): Boolean {
        if (VirtualFiles.exists(path)) return true
        if (!path.startsWith("/system/")) return false
        return path in (packagedPaths ?: readSystemFile(MANIFEST)?.let(::installPaths).orEmpty())
    }

    @OptIn(org.jetbrains.skiko.InternalSkikoApi::class)
    suspend fun load() = loadLock.withLock {
        if (packagedPaths == null) fetchText(MANIFEST)?.let(::installPaths)
        if (fontMap == null) fontMap = fetchBytes(FONT_MAP)
        // Board and raster scenes bypass ComposeViewport's Skia readiness gate.
        // Small production builds can finish fetching fonts before Skiko exports at_alloc.
        org.jetbrains.skiko.wasm.awaitSkiko.await<JsAny?>()
        installFontReader()
    }

    internal fun readFontMap(): ByteArray? {
        installFontReader()
        return fontMap ?: readSystemFile(FONT_MAP)?.bytes()?.also { fontMap = it }
    }

    private fun installPaths(manifest: String): Set<String> =
        manifest.lineSequence().filter { it.isNotEmpty() }.map { "/$it" }.toSet().also { packagedPaths = it }

    // Android's API is synchronous. Read the same-origin static file at first use.
    internal fun read(path: String): ByteArray? {
        VirtualFiles.read(path)?.let { return it }
        if (path != "/system/etc/fonts.xml" && !path.startsWith("/system/fonts/")) return null
        val bytes = readSystemFile(path.removePrefix("/"))?.bytes() ?: return null
        VirtualFiles.put(path, bytes)
        return bytes
    }

    private fun String.bytes(): ByteArray = ByteArray(length) { this[it].code.toByte() }
}

// A synchronous XHR cannot set responseType on the browser's main thread.
// x-user-defined maps each byte to a code unit with that byte in its low eight bits.
private fun readSystemFile(path: String): String? {
    installFontReader()
    return readSystemFileJs("/$path")
}

private fun readSystemFileJs(path: String): String? = js("globalThis.__canvasReadSystemFont(path)")

private fun installFontReader(): Unit = js("""{
    globalThis.__canvasReadSystemFont ??= (() => {
        const cache = new Map();
        return (path) => {
            const url = path.slice(1);
            if (cache.has(url)) return cache.get(url);
            const request = new XMLHttpRequest();
            request.open("GET", url, false);
            request.overrideMimeType("text/plain; charset=x-user-defined");
            request.send();
            if (request.status !== 200) return null;
            cache.set(url, request.responseText);
            return request.responseText;
        };
    })();
}""")
