package mirror.cli

import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.security.MessageDigest
import java.time.Duration
import java.util.zip.ZipInputStream
import kotlin.io.path.*

/** Ports can compile the published Kotlin sources when a dependency has no Wasm binary. */
internal class LiveSourceArtifact(private val url: String, private val hash: String, private val cache: Path) {
    fun extract(dest: Path, entryPath: (String) -> String?, adapt: (String, String) -> String = { _, text -> text }) {
        val name = url.substringAfterLast('/')
        val file = cache / name
        file.parent.createDirectories()
        val bytes = if (file.isRegularFile()) file.readBytes() else download()
        check(MessageDigest.getInstance("SHA-256").digest(bytes).toHexString() == hash) {
            "Unexpected checksum for $name"
        }
        if (!file.isRegularFile()) {
            val temporary = createTempFile(file.parent, name)
            try {
                temporary.writeBytes(bytes)
                temporary.moveTo(file, ATOMIC_MOVE)
            } finally {
                temporary.deleteIfExists()
            }
        }
        ZipInputStream(bytes.inputStream()).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                if (entry.isDirectory) continue
                val path = entryPath(entry.name) ?: continue
                val output = dest.resolve(path).normalize()
                check(output.startsWith(dest)) { "Invalid archive path ${entry.name}" }
                output.parent.createDirectories()
                val content = zip.readAllBytes()
                if (output.extension == "kt") output.writeText(adapt(entry.name, content.decodeToString()))
                else output.writeBytes(content)
            }
        }
    }

    private fun download(): ByteArray = HttpClient.newHttpClient().use { client ->
        val request = HttpRequest.newBuilder(URI(url)).timeout(Duration.ofSeconds(30)).build()
        val response = client.send(request, HttpResponse.BodyHandlers.ofByteArray())
        if (response.statusCode() != 200) fail("Could not download $url: HTTP ${response.statusCode()}")
        response.body()
    }
}
