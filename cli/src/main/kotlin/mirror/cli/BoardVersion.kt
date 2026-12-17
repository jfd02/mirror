package mirror.cli

import java.nio.channels.FileChannel
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption.*
import java.nio.file.StandardOpenOption.*
import java.security.MessageDigest
import java.util.HexFormat
import kotlin.io.path.*

/** Keep the pinned source, Gradle build, registry and picture cache out of a ref build. */
internal data class BoardVersion(val ref: String, val commit: String, val directory: Path) {
    val checkout get() = checkoutPath(directory)

    companion object {
        fun build(app: App, ref: String, development: Boolean): App {
            val start = tick()
            if (!(app.root / "gradlew").isRegularFile()) fail("Run mirror fetch ${app.name} first")
            val repo = git(app.root, "rev-parse", "--show-toplevel").let { Path.of(it).toRealPath() }
            val key = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(ref.encodeToByteArray()))
            val versions = (app.out / "versions" / key).createDirectories()
            FileChannel.open(versions / "build.lock", CREATE, WRITE).use { channel ->
                val lock = channel.tryLock() ?: fail("Already building ${app.name} @$ref")
                lock.use {
                    val commit = resolve(repo, ref, key)
                    val dir = (versions / commit).createDirectories()
                    val checkout = checkout(repo, dir, commit, app.fetch.arr("sparse").strings)
                    val source = checkout.resolve(app.root.toRealPath().relativeTo(repo))
                    if (!source.isDirectory()) fail("No app directory at $ref")
                    val version = app.copy(root = source, version = BoardVersion(ref, commit, dir))
                    println("Building ${app.name} @$ref ($commit)")
                    Render.run(version)
                    // A ref rebuild may follow library or shim updates. Retry declarations
                    // dropped by a previous compiler run in this worktree.
                    Live.build(version, fresh = true, release = !development)
                    Board.build(version, development)
                    // A moving branch only replaces its previous board after all stages succeed.
                    val tmp = Files.createTempFile(versions, "current", ".tmp")
                    tmp.writeText(commit)
                    Files.move(tmp, versions / "current", REPLACE_EXISTING, ATOMIC_MOVE)
                    println("Version @$ref built in ${elapsed(start)}s")
                    return version
                }
            }
        }

        private fun checkoutPath(dir: Path) = dir / "checkout"

        internal fun checkout(repo: Path, dir: Path, commit: String, sparse: List<String>): Path {
            val checkout = checkoutPath(dir)
            if (!checkout.exists()) {
                git(repo, "worktree", "add", "--detach", "--no-checkout", checkout.toString(), commit)
                try {
                    if (sparse.isNotEmpty()) git(checkout, "sparse-checkout", "set", "--cone", "--", *sparse.toTypedArray())
                    git(checkout, "checkout", "--detach", commit)
                } catch (error: Exception) {
                    git(repo, "worktree", "remove", "--force", checkout.toString())
                    throw error
                }
            }
            if (git(checkout, "rev-parse", "HEAD") != commit ||
                git(checkout, "status", "--porcelain", "--untracked-files=no").isNotEmpty()) {
                fail("The version worktree has local changes: $checkout")
            }
            return checkout
        }

        internal fun resolve(repo: Path, ref: String, key: String): String {
            val requested = if (ref.matches(Regex("pr/[0-9]+"))) "refs/pull/${ref.substringAfter('/')}/head" else ref
            git(repo, "check-ref-format", "--allow-onelevel", requested)
            if (requested.startsWith('-') || requested == "@") fail("Invalid version ref")
            // An abbreviated object ID is only meaningful in the local object database.
            if (requested.matches(Regex("[a-fA-F0-9]{4,64}"))) {
                val result = captureProcess(listOf("git", "-C", repo.toString(), "rev-parse", "--verify", "-q", "$requested^{commit}"))
                if (result.code == 0) return result.stdout.trim()
            }
            // FETCH_HEAD is shared by simultaneous fetches. Resolve from a private ref instead.
            val dest = "refs/canvas/$key"
            git(repo, "fetch", "--no-tags", "--no-write-fetch-head", "origin", "+$requested:$dest")
            return git(repo, "rev-parse", "--verify", "$dest^{commit}")
        }

        private fun git(repo: Path, vararg args: String): String {
            val result = captureProcess(listOf("git", "-C", repo.toString()) + args)
            if (result.code != 0) fail(result.stderr.trim().ifBlank { "Invalid Git ref or checkout" })
            return result.stdout.trim()
        }
    }
}
