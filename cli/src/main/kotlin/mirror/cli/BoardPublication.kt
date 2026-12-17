package mirror.cli

import java.nio.channels.FileChannel
import java.nio.file.Files
import java.nio.file.FileVisitOption.FOLLOW_LINKS
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.nio.file.StandardOpenOption.CREATE
import java.nio.file.StandardOpenOption.WRITE
import java.util.UUID
import kotlin.io.path.*

internal fun <T> buildLock(app: App, name: String, action: () -> T): T {
    app.out.createDirectories()
    return FileChannel.open(app.out / ".$name.lock", CREATE, WRITE).use { channel ->
        channel.lock().use { action() }
    }
}

/** A complete board per generation. The stable .current link is the publication point. */
internal class BoardPublication(private val app: App) {
    private val board = app.boardDir
    private val builds = board / "_builds"
    private val pointer = board / ".current"
    private val cache = app.out / "board-cache"
    private val current get() = pointer.takeIf { it.isSymbolicLink() }?.toRealPath()
    private fun previous(dir: Path?) = dir?.resolve(".previous")?.takeIf { it.isRegularFile() }
        ?.readText()?.let(builds::resolve)

    // A board produced by an earlier CLI can still link directly to dist or production.
    // Freeze it before a new live build can replace either distribution.
    fun protectLegacy() {
        if (pointer.isSymbolicLink() || !(board / "manifest.json").isRegularFile()) return
        val stage = app.out / ".board-legacy"
        stage.removeTree()
        stage.createDirectory()
        try {
            for (entry in board.children().filter { !it.name.startsWith('.') && it != builds }) {
                if (entry.isDirectory()) snapshot(entry, stage / entry.name)
                else if (entry.isRegularFile()) entry.copyFile(stage / entry.name)
            }
            publish(stage, UUID.randomUUID().toString())
        } finally {
            stage.removeTree()
        }
    }

    private fun retained() = current.let { listOfNotNull(it, previous(it)) }

    fun snapshotLive(source: Path, target: Path, buildHash: String) {
        val cached = retained().map { it / "live" }.firstOrNull { path ->
            buildHash.isNotEmpty() && (path / "registry.json").isRegularFile() &&
                (path / "registry.json").readJson().obj.str("buildHash") == buildHash
        }
        snapshot(cached ?: source, target)
        if (cached != null) (source / "registry.json").copyFile(target / "registry.json")
    }

    fun recordCache(stage: Path, key: String) {
        val cached = retained().map { it / "pictures/$key" }.firstOrNull { (it / "index.json").isRegularFile() }
        cached?.copyTree(stage / "pictures/$key")
    }

    fun publish(stage: Path, id: String): Path {
        val old = current
        val destination = builds.createDirectories() / id
        old?.let { (stage / ".previous").writeText(it.name) }
        Files.move(stage, destination, ATOMIC_MOVE)

        val pending = board / ".publish"
        pending.deleteIfExists()
        pending.createSymbolicLinkPointingTo(Path("_builds/$id"))
        try {
            Files.move(pending, pointer, ATOMIC_MOVE, REPLACE_EXISTING)
        } finally {
            pending.deleteIfExists()
        }

        // Keep the conventional paths for static servers and existing tooling.
        // The Go server opens the selected generation directly, including sidecars.
        val entries = destination.children().filter { !it.name.startsWith('.') }.map { it.name }.toSet()
        for (name in entries) {
            val path = board / name
            val target = Path(".current/$name")
            if (path.isSymbolicLink() && path.readSymbolicLink() == target) continue
            if (path.isDirectory() && !path.isSymbolicLink()) path.removeTree() else path.deleteIfExists()
            path.createSymbolicLinkPointingTo(target)
        }
        for (path in board.children()) {
            if (path.isSymbolicLink() && path.readSymbolicLink().startsWith(Path(".current")) && path.name !in entries) {
                path.deleteExisting()
            }
        }
        return destination
    }

    fun trim() {
        val retained = retained().map { it.name }.toSet()
        for (generation in builds.children()) {
            if (generation.name !in retained) generation.removeTree()
        }
        val hashes = retained.mapNotNull { name ->
            (builds / "$name/live/registry.json").takeIf { it.isRegularFile() }?.readJson()?.obj?.str("buildHash")
        }.toSet()
        for (entry in cache.children()) {
            val hash = entry.name.substringBefore('-')
            if (hash.matches(Regex("[a-f0-9]{64}")) && hash !in hashes) {
                if (entry.isDirectory()) entry.removeTree() else entry.deleteExisting()
            }
        }
    }

    companion object {
        fun snapshot(source: Path, target: Path) {
            if (!source.isDirectory()) return
            val root = source.toRealPath()
            // Live's system font link targets the pinned, read-only Robolectric cache.
            val fonts = (root / "system/fonts").takeIf { it.isSymbolicLink() }
            Files.walk(root, FOLLOW_LINKS).use { files ->
                files.forEach { file ->
                    val at = target.resolve(file.relativeTo(root))
                    when {
                        file == fonts -> at.createSymbolicLinkPointingTo(file.toRealPath())
                        fonts != null && file.startsWith(fonts) -> Unit
                        file.isDirectory() -> at.createDirectories()
                        else -> file.copyFile(at)
                    }
                }
            }
        }
    }
}
