package mirror.cli

import java.io.IOException
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.channels.FileChannel
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.nio.file.StandardOpenOption.CREATE
import java.nio.file.StandardOpenOption.WRITE
import java.time.Duration
import kotlinx.serialization.json.Json
import kotlin.io.path.*

internal object Upstream {
    private const val usage = "usage: mirror upstream status | mirror upstream diff [new-tag]"
    private const val aosp = "https://android.googlesource.com"
    private const val composeText = "androidx.compose.ui:ui-text-android"
    private val output = OUT / "upstream"
    private val cache = mirrorCache / "upstream"
    private const val tagPattern = "android-[0-9]+(?:\\.[0-9]+){2}_r[0-9]+"
    private val tag = Regex(tagPattern)
    private val sourcePrefix = Regex("""// (?:Translated from|Based on|Adapted from)""")
    private val provenance = Regex("""${sourcePrefix.pattern}\s+(\S+)\s+\(($tagPattern)\)\.""")
    private val copied = Regex("""// Copied from ui-text-android ([\d.]+(?:-[\w.]+)?): (\S+)\.""")
    private val aospPath = Regex("""(?:platform/)?((?:frameworks/libs|frameworks|external|system)/[\w.-]+|libcore)/([\w./+-]+)""")

    private data class Source(val repo: String, val path: String, val revision: String) {
        val upstream get() = if (path.isEmpty()) repo else "$repo/$path"
        val android get() = repo.startsWith("platform/")
    }

    private data class Entry(
        val local: String,
        val kind: String,
        val sources: List<Source> = emptyList(),
        val issue: String? = null,
    )

    fun run(args: List<String>) {
        if (args in listOf(listOf("-h"), listOf("--help"), listOf("status", "--help"), listOf("diff", "--help"))) {
            println(usage)
            return
        }
        try {
            when {
                args == listOf("status") -> status(inventory())
                args == listOf("diff") -> printReleases(releases(pins()))
                args.size == 2 && args[0] == "diff" && tag.matches(args[1]) -> diff(args[1], inventory())
                else -> throw CliFailure(usage, 2)
            }
        } catch (failure: IOException) {
            fail("upstream: ${failure.message}")
        }
    }

    private fun inventory(): List<Entry> {
        val trees = mapOf(
            "live/android/framework" to "framework",
            "live/android/minikin" to "minikin",
            "live/android/compose" to "compose",
            "native/androidtext" to "native adapter",
            "live/third_party/optional/android-date-format" to "framework",
        )
        return (trees.flatMap { (dir, kind) ->
            (REPO / dir).walk().filter { it.isRegularFile() && it.extension in setOf("kt", "cpp", "h") }
                .map { readHeader(it, kind) }
        } + nativeInputs() + pins()).sortedWith(compareBy({ it.kind }, { it.local }))
    }

    private fun readHeader(file: Path, kind: String): Entry {
        val local = file.relativeTo(REPO).toString()
        val lines = file.useLines { it.takeWhile { line -> line.startsWith("//") }.toList() }
        val sources = mutableListOf<Source>()
        var index = 0
        while (index < lines.size) {
            val line = lines[index++]
            val copy = copied.matchEntire(line)
            if (copy != null) {
                sources += Source(composeText, copy.groupValues[2], copy.groupValues[1])
                continue
            }
            if (!sourcePrefix.matchesAt(line, 0)) continue
            // Older headers wrap the tag onto the next comment line.
            val continuation = lines.getOrNull(index)?.takeIf { it.startsWith("// (") }
            val header = if (continuation == null) line else "$line ${lines[index++].removePrefix("// ")}"
            val match = provenance.matchEntire(header)
            val path = match?.let { aospPath.matchEntire(it.groupValues[1]) }
            if (path == null || match == null || path.groupValues[2].split('/').any { it in listOf("", ".", "..") }) {
                return Entry(local, kind, sources.distinct(), "malformed provenance header")
            }
            sources += Source("platform/${path.groupValues[1]}", path.groupValues[2], match.groupValues[2])
        }
        val issue = when {
            sources.isNotEmpty() -> null
            lines.any { it.startsWith("// Copied from") } -> "malformed provenance header"
            else -> "missing provenance header"
        }
        return Entry(local, kind, sources.distinct(), issue)
    }

    private fun readPin(file: String, pattern: Regex): String = pattern.find((REPO / file).readText())
        ?.groupValues?.get(1) ?: fail("Cannot read upstream pin from $file")

    private fun nativeInputs(): List<Entry> {
        val release = readPin("native/build.sh", Regex("""(?m)^aosp_version=($tagPattern)$"""))
        val stage = "native/.cache/androidtext"
        val copies = (REPO / "native/aosp-sources.json").readJson().arr.flatMap { group ->
            val spec = group.obj
            spec.arr("files").map { name ->
                Entry("$stage/${spec.str("to")}/${name.str}", "native input",
                    listOf(Source(spec.str("repo"), "${spec.str("from")}/${name.str}", release)))
            }
        }
        return copies + listOf(
            Entry("$stage/src/AndroidHyphenationData.cpp", "native input",
                listOf(Source("platform/frameworks/base", "core/jni/android_text_Hyphenator.cpp", release))),
            Entry("$stage/src/AndroidIcuData.cpp", "native input",
                listOf(Source("platform/external/icu", "icu4c/source/stubdata/icudt78l.dat", release))),
        )
    }

    private fun pins(): List<Entry> {
        fun pin(name: String, repo: String, file: String, pattern: Regex) =
            Entry(name, "dependency", listOf(Source(repo, "", readPin(file, pattern))))

        return listOf(
            pin("Skiko", "JetBrains/skiko", "native/build.sh", Regex("""(?m)^skiko_version=v([\d.]+)$""")),
            pin("Skia", "google/skia", "native/build.sh", Regex("""Skia pack selected by this Skiko release: (m\d+-[a-f0-9]+)""")),
            pin("Compose Multiplatform", "JetBrains/compose-multiplatform", "live/build.gradle.kts", Regex("""val cmp = "([\d.]+)"""")),
            pin("Compose UI Text", composeText, "live/android/README.md", Regex("""ui-text-android` sources jar \| `([\d.]+)`""")),
            pin("Robolectric fonts", "org.robolectric:nativeruntime-dist-compat", "live/build.gradle.kts",
                Regex("""nativeruntime-dist-compat:([\d.]+)""")),
        )
    }

    private fun status(entries: List<Entry>) {
        output.createDirectories()
        val rows = entries.flatMap { entry ->
            val sources = entry.sources.ifEmpty { listOf(null) }
            sources.map { source ->
                linkedMapOf(
                    "file" to entry.local, "kind" to entry.kind, "upstream" to source?.upstream,
                    "revision" to source?.revision, "issue" to entry.issue,
                )
            }
        }
        val tmp = Files.createTempFile(output, ".status-", ".json")
        try {
            tmp.writeText(json(rows, indent = 2) + "\n")
            Files.move(tmp, output / "status.json", ATOMIC_MOVE, REPLACE_EXISTING)
        } finally {
            tmp.deleteIfExists()
        }
        println("| Local file or dependency | Kind | Upstream | Revision | Provenance |")
        println("|---|---|---|---|---|")
        for (row in rows) {
            println(row.values.joinToString(" | ", "| ", " |") { it?.replace("|", "\\|") ?: "—" })
        }
    }

    private enum class Change(val label: String) {
        UNCHANGED("Unchanged"), CHANGED("Changed"), MOVED("Moved"), DELETED("Deleted"),
        MISSING("Missing at pinned tag"),
    }

    private data class Patch(val change: Change, val text: String = "", val detail: String = "")

    private fun diff(newTag: String, entries: List<Entry>) {
        val releaseRows = releases(entries.filter { it.kind == "dependency" })
        val sources = entries.flatMap { it.sources }.filter { it.android }.distinct()
        val pending = sources.groupBy { it.repo }
        cache.createDirectories()
        output.createDirectories()
        // The cache is shared by worktrees. Serialize fetches and publication across CLI processes.
        FileChannel.open(cache / ".lock", CREATE, WRITE).use { channel ->
            channel.lock().use {
                val patches = mutableMapOf<Source, Patch>()
                for ((repo, repoSources) in pending) {
                    System.err.println("Comparing $repo with $newTag")
                    val git = AospGit(repo)
                    git.fetchTags(repoSources.map { it.revision }.toSet() + newTag)
                    for ((oldTag, inputs) in repoSources.groupBy { it.revision }) {
                        patches.putAll(git.compare(inputs, oldTag, newTag))
                    }
                }
                publishDiff(newTag, entries, patches, releaseRows)
            }
        }
        if (releaseRows.any { it.error != null }) fail("Some release lookups failed. See the diff summary.")
    }

    private data class Blob(val mode: String, val oid: String)

    private class AospGit(private val repo: String) {
        private val dir = cache / "$repo.git"
        private val git = listOf("git", "-C", dir.toString(), "--literal-pathspecs", "-c", "protocol.version=2")

        init {
            if (!(dir / "HEAD").exists()) command(listOf("git", "init", "--bare", "--quiet", dir.toString()))
            run("config", "remote.origin.url", "$aosp/$repo")
            run("config", "remote.origin.promisor", "true")
            run("config", "remote.origin.partialclonefilter", "blob:none")
        }

        private fun command(args: List<String>): String {
            val result = captureProcess(args)
            if (result.code != 0) fail("$repo: ${result.stderr.trim().ifEmpty { args.joinToString(" ") }}")
            return result.stdout
        }

        private fun run(vararg args: String) = command(git + args)

        fun fetchTags(tags: Set<String>) {
            val local = run("for-each-ref", "--format=%(refname)", "refs/tags").lineSequence().toSet()
            val missing = tags.map { "refs/tags/$it" }.filter { it !in local }
            if (missing.isNotEmpty()) {
                run("fetch", "--no-tags", "--no-write-fetch-head", "--depth=1", "--filter=blob:none", "origin",
                    *missing.map { "$it:$it" }.toTypedArray())
            }
        }

        private fun tree(revision: String, paths: List<String> = emptyList()): Map<String, Blob> =
            run("ls-tree", "-r", "-z", "refs/tags/$revision", "--", *paths.toTypedArray())
                .splitToSequence('\u0000').filter { it.isNotEmpty() }.mapNotNull { row ->
                    val header = row.substringBefore('\t').split(' ')
                    if (header[1] != "blob") null else row.substringAfter('\t') to Blob(header[0], header[2])
                }.toMap()

        fun compare(sources: List<Source>, oldTag: String, newTag: String): Map<Source, Patch> {
            val paths = sources.map { it.path }
            val before = tree(oldTag, paths)
            val after = tree(newTag, paths)
            val removed = before.keys - after.keys
            val added = if (removed.isEmpty()) emptyMap() else {
                // Match deleted inputs against additions using tree metadata and no source payloads.
                val additions = run("diff-tree", "-r", "--no-commit-id", "--no-renames", "--diff-filter=A",
                    "--name-only", "-z", "refs/tags/$oldTag", "refs/tags/$newTag")
                    .splitToSequence('\u0000').filter { it.isNotEmpty() }.toSet()
                tree(newTag).filterKeys { it in additions }
            }
            val addedByOid = added.keys.groupBy { added.getValue(it).oid }
            val addedByName = added.keys.groupBy { it.substringAfterLast('/') }
            val candidates = removed.associateWith { path ->
                val exact = addedByOid[before.getValue(path).oid].orEmpty()
                exact.singleOrNull() ?: addedByName[path.substringAfterLast('/')]?.singleOrNull()
            }
            val changed = paths.filter { before[it] != null && before[it] != after[it] }
            val blobs = changed.filterNot(::isIcuData).flatMap { path ->
                listOfNotNull(before[path], after[path], added[candidates[path]])
            }
            fetchBlobs(blobs.map { it.oid }.toSet())

            return sources.associateWith { source ->
                val path = source.path
                val candidate = candidates[path]
                when {
                    path !in before -> Patch(Change.MISSING, detail = "Absent at $oldTag")
                    before[path] == after[path] -> Patch(Change.UNCHANGED)
                    isIcuData(path) -> {
                        val oldBlob = before.getValue(path)
                        val exactMove = candidate?.takeIf { added[it]?.oid == oldBlob.oid }
                        binaryPatch(path, oldBlob, after[path], exactMove)
                    }
                    path in after -> Patch(Change.CHANGED, patch(oldTag, newTag, path))
                    candidate == null -> Patch(Change.DELETED, patch(oldTag, newTag, path))
                    else -> {
                        val rename = patch(oldTag, newTag, path, candidate)
                        if (rename.lineSequence().any { it.startsWith("rename from ") }) {
                            Patch(Change.MOVED, rename, "Moved to `$candidate`")
                        } else {
                            Patch(Change.DELETED, patch(oldTag, newTag, path), "Possible move to `$candidate`")
                        }
                    }
                }
            }
        }

        private fun isIcuData(path: String) = repo == "platform/external/icu" && path.endsWith(".dat")

        private fun binaryPatch(path: String, before: Blob, after: Blob?, movedTo: String?): Patch {
            // ICU data is generated and large. Its tree entry records the change without fetching either blob.
            if (movedTo != null) {
                return Patch(Change.MOVED, "diff --git a/$path b/$movedTo\nsimilarity index 100%\n" +
                    "rename from $path\nrename to $movedTo\n", "Moved to `$movedTo`")
            }
            val text = buildString {
                appendLine("diff --git a/$path b/$path")
                if (after == null) appendLine("deleted file mode ${before.mode}")
                appendLine("index ${before.oid}..${after?.oid ?: "0".repeat(before.oid.length)}")
                appendLine("Binary files a/$path and ${if (after == null) "/dev/null" else "b/$path"} differ")
            }
            return Patch(if (after == null) Change.DELETED else Change.CHANGED, text, "Binary ICU data")
        }

        private fun fetchBlobs(oids: Set<String>) {
            if (oids.isEmpty()) return
            // Listing local objects avoids a separate lazy fetch for each changed file.
            val local = run("cat-file", "--batch-all-objects", "--batch-check=%(objectname)").lineSequence().toSet()
            (oids - local).chunked(200).forEach { missing ->
                // A shallow commit in the cache does not imply that its blobs are present.
                run("-c", "fetch.negotiationAlgorithm=noop", "fetch", "--no-tags", "--no-write-fetch-head",
                    "--filter=blob:none", "origin", *missing.toTypedArray())
            }
        }

        private fun patch(oldTag: String, newTag: String, path: String, candidate: String? = null): String =
            run("diff", "--no-ext-diff", "--no-textconv", "--no-color", "--src-prefix=a/", "--dst-prefix=b/",
                if (candidate == null) "--no-renames" else "--find-renames",
                "refs/tags/$oldTag", "refs/tags/$newTag", "--", *listOfNotNull(path, candidate).toTypedArray())
    }

    private fun publishDiff(newTag: String, entries: List<Entry>, patches: Map<Source, Patch>, releases: List<Release>) {
        val destination = output / newTag
        val stage = Files.createTempDirectory(output, ".$newTag-")
        try {
            val counts = mutableMapOf<Change, Int>()
            val details = buildString {
                for (entry in entries) {
                    val results = entry.sources.mapNotNull { source -> patches[source]?.let { source to it } }
                    val change = results.maxOfOrNull { it.second.change } ?: continue
                    counts.merge(change, 1, Int::plus)
                    if (change == Change.UNCHANGED) continue
                    val file = stage / "${entry.local}.diff"
                    val hasPatch = results.any { it.second.text.isNotEmpty() }
                    if (hasPatch) {
                        file.parent.createDirectories()
                        file.writeText(buildString {
                            for ((source, patch) in results.filter { it.second.text.isNotEmpty() }) {
                                appendLine("# ${source.upstream} (${source.revision} → $newTag)")
                                append(patch.text)
                            }
                        })
                    }
                    val link = if (hasPatch) " [diff](${entry.local}.diff)" else ""
                    appendLine("- `${entry.local}`$link")
                    for ((source, patch) in results.filter { it.second.change != Change.UNCHANGED }) {
                        val detail = patch.detail.takeIf { it.isNotEmpty() }?.let { " — $it" }.orEmpty()
                        appendLine("  - `${source.upstream}` (${source.revision}) — ${patch.change.label}$detail")
                    }
                }
            }
            val summary = buildString {
                appendLine("# Upstream comparison with $newTag")
                appendLine()
                appendLine("Compared ${patches.size} distinct AOSP sources across ${counts.values.sum()} local files.")
                appendLine()
                appendLine("| Local files | Count |")
                appendLine("|---|---:|")
                for (change in Change.entries) appendLine("| ${change.label} | ${counts[change] ?: 0} |")
                appendLine()
                appendLine("Files with multiple sources are counted once under their highest-impact result.")
                appendLine("Unchanged sources are omitted from patches. Files with missing or malformed provenance are listed by `mirror upstream status`.")
                appendLine()
                appendLine("## AOSP changes")
                appendLine()
                appendLine(details.ifEmpty { "All tracked AOSP files are unchanged." }.trimEnd())
                appendLine()
                appendLine("## Dependency releases")
                appendLine()
                append(releaseTable(releases))
            }
            (stage / "summary.md").writeText(summary)
            // Build the new result beside the old one so failed comparisons leave it intact.
            val backup = Files.createTempDirectory(output, ".$newTag-old-")
            try {
                if (destination.exists()) Files.move(destination, backup / newTag, ATOMIC_MOVE)
                try {
                    Files.move(stage, destination, ATOMIC_MOVE)
                } catch (failure: IOException) {
                    if ((backup / newTag).exists()) Files.move(backup / newTag, destination, ATOMIC_MOVE)
                    throw failure
                }
            } finally {
                // Keep the backup if restoration itself fails.
                if (destination.exists() || !(backup / newTag).exists()) backup.removeTree()
            }
            println(summary.substringBefore("## AOSP changes").trimEnd())
            println()
            print(releaseTable(releases))
            println("\nWrote $destination")
        } finally {
            stage.removeTree()
        }
    }

    private data class Release(val name: String, val pinned: String, val url: String, val latest: String?, val error: String?)

    private val http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10))
        .followRedirects(HttpClient.Redirect.NORMAL).build()

    private fun request(url: String): String {
        val request = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(20))
            .header("User-Agent", "mirror-upstream").build()
        val response = http.send(request, HttpResponse.BodyHandlers.ofString())
        if (response.statusCode() != 200) throw IOException("HTTP ${response.statusCode()} from ${request.uri().host}")
        return response.body()
    }

    private fun releases(pins: List<Entry>): List<Release> = pins.mapNotNull { entry ->
        val pin = entry.sources.single()
        val changelog = when (entry.local) {
            "Skiko", "Compose Multiplatform" -> "https://github.com/${pin.repo}/releases"
            "Skia" -> "https://github.com/google/skia/blob/main/RELEASE_NOTES.md"
            "Compose UI Text" -> "https://developer.android.com/jetpack/androidx/releases/compose-ui"
            else -> return@mapNotNull null
        }
        try {
            val latest = when (entry.local) {
                "Skia" -> {
                    // Skia cuts stable milestones with Chrome. Chrome's stable channel excludes branch cuts in flight.
                    val versions = request("https://versionhistory.googleapis.com/v1/chrome/platforms/linux/channels/stable/versions?page_size=1")
                    val major = Json.parseToJsonElement(versions).obj.arr("versions").firstOrNull().obj
                        .str("version").substringBefore('.').toIntOrNull()
                    major?.let { "m$it" }
                }
                "Compose UI Text" -> {
                    val metadata = request("https://dl.google.com/dl/android/maven2/androidx/compose/ui/ui-text-android/maven-metadata.xml")
                    Regex("""<version>(\d+\.\d+\.\d+)</version>""").findAll(metadata)
                        .map { it.groupValues[1] }.maxWithOrNull(::compareVersions)
                }
                else -> Json.parseToJsonElement(request("https://api.github.com/repos/${pin.repo}/releases/latest")).obj
                    .str("tag_name").removePrefix("v").takeIf { Regex("""\d+\.\d+\.\d+""").matches(it) }
            } ?: throw IOException("No stable release found")
            val url = when (entry.local) {
                "Skia" -> "https://skia.googlesource.com/skia/+/refs/heads/chrome/$latest/RELEASE_NOTES.md"
                "Skiko", "Compose Multiplatform" -> "$changelog/tag/v$latest"
                else -> changelog
            }
            Release(entry.local, pin.revision, url, latest, null)
        } catch (failure: IOException) {
            Release(entry.local, pin.revision, changelog, null, failure.message ?: "Request failed")
        } catch (failure: IllegalArgumentException) {
            Release(entry.local, pin.revision, changelog, null, "Invalid release response")
        }
    }

    private fun compareVersions(left: String, right: String): Int {
        fun parts(version: String) = version.removePrefix("m").substringBefore('-').split('.').map { it.toInt() }
        return parts(left).zip(parts(right)).firstNotNullOfOrNull { (a, b) -> a.compareTo(b).takeIf { it != 0 } } ?: 0
    }

    private fun releaseTable(releases: List<Release>) = buildString {
        appendLine("| Dependency | Pinned | Latest stable | Update | Changelog |")
        appendLine("|---|---|---|---|---|")
        for (release in releases) {
            val update = when {
                release.latest == null -> release.error
                compareVersions(release.latest, release.pinned) > 0 -> "Newer release available"
                else -> "Current"
            }
            appendLine("| ${release.name} | ${release.pinned} | ${release.latest ?: "—"} | $update | [Changelog](${release.url}) |")
        }
    }

    private fun printReleases(releases: List<Release>) {
        print(releaseTable(releases))
        if (releases.any { it.error != null }) fail("Some release lookups failed.")
    }
}
