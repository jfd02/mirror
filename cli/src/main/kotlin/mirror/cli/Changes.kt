package mirror.cli

import kotlinx.serialization.json.JsonObject
import java.nio.file.FileVisitResult
import java.nio.file.Files
import java.nio.file.FileVisitOption.FOLLOW_LINKS
import java.nio.file.NoSuchFileException
import java.nio.file.Path
import java.nio.file.SimpleFileVisitor
import java.nio.file.attribute.BasicFileAttributes
import java.io.IOException
import java.security.MessageDigest
import java.util.HexFormat
import kotlin.io.path.*

internal fun digest(text: String): String = HexFormat.of().formatHex(
    MessageDigest.getInstance("SHA-256").digest(text.encodeToByteArray()),
)

internal fun digest(file: Path): String = digest(file, ByteArray(64 * 1024))

private fun digest(file: Path, buffer: ByteArray): String {
    val hash = MessageDigest.getInstance("SHA-256")
    file.inputStream().use { input ->
        while (true) {
            val size = input.read(buffer)
            if (size < 0) break
            hash.update(buffer, 0, size)
        }
    }
    return HexFormat.of().formatHex(hash.digest())
}

internal object Changes {
    private val ignored = setOf(".git", ".gradle", ".kotlin", ".idea", "node_modules")
    private val identifier = Regex("""[\p{L}_$][\p{L}\p{N}_$]*""")
    private val memberName = Regex("""\b(?:fun|class|interface|object|typealias)\s+(?:[\w.]+\.)?([\p{L}_][\p{L}\p{N}_]*)""")
    private val propertyName = Regex("""\b(?:val|var)\s+([\p{L}_][\p{L}\p{N}_]*)""")
    private val stringEntry = Regex("""<string\s+[^>]*?\bname\s*=\s*(["'])([\w.]+)\1[^>]*>.*?</string\s*>""", RegexOption.DOT_MATCHES_ALL)

    fun inputs(root: Path): Map<String, String> = sortedMapOf<String, String>().apply {
        val buffer = ByteArray(64 * 1024)
        Files.walkFileTree(root, setOf(FOLLOW_LINKS), Int.MAX_VALUE, object : SimpleFileVisitor<Path>() {
            override fun preVisitDirectory(dir: Path, attrs: BasicFileAttributes): FileVisitResult =
                if (dir != root && (dir.name in ignored || dir.name in setOf("build", "out") &&
                    dir.parent.relativeTo(root).none { it.toString() == "src" })) FileVisitResult.SKIP_SUBTREE
                else FileVisitResult.CONTINUE

            override fun visitFile(file: Path, attrs: BasicFileAttributes): FileVisitResult {
                if (file.name !in setOf(".git", ".DS_Store") && file.isRegularFile()) {
                    try {
                        put(file.relativeTo(root).invariantSeparatorsPathString, digest(file, buffer))
                    } catch (_: NoSuchFileException) {
                        // An editor or rsync can replace a file during the walk.
                    }
                }
                return FileVisitResult.CONTINUE
            }

            override fun visitFileFailed(file: Path, error: IOException): FileVisitResult =
                if (error is NoSuchFileException) FileVisitResult.CONTINUE else throw error
        })
    }

    fun between(old: Map<String, String>, new: Map<String, String>): Set<String> =
        (old.keys + new.keys).filterTo(linkedSetOf()) { old[it] != new[it] }

    fun metadata(root: Path, inputs: Set<String>): Map<String, String> = inputs.mapNotNull { path ->
        val file = root / path
        try {
            path to "${file.fileSize()}:${file.getLastModifiedTime().toMillis()}"
        } catch (_: NoSuchFileException) {
            null
        }
    }.toMap()

    data class Code(val hash: String, val names: Set<String>, val catalog: String, val declarations: Map<String, String>) {
        fun json() = mapOf("hash" to hash, "names" to names, "catalog" to catalog, "declarations" to declarations)
    }

    fun code(text: String, hash: String = digest(text)): Code {
        val items = KotlinScan.items(text)
        val names = items.mapNotNullTo(linkedSetOf()) { it.name.takeIf(String::isNotEmpty) }
        items.flatMap { identifier.findAll(it.receiver).map { token -> token.value }.toList() }.forEach(names::add)
        val mask = KotlinScan.codeMask(text)
        memberName.findAll(mask).forEach { names += it.groupValues[1] }
        // Member properties can be reached through a receiver whose type was inferred.
        if (items.any { it.keyword in setOf("class", "object", "interface") }) {
            propertyName.findAll(mask).forEach { names += it.groupValues[1] }
        }
        val catalog = items.map { item ->
            listOf(item.kind, item.key, item.annotations.map { (name, argument) -> listOf(name, argument) },
                item.header.substringBefore('{').substringBefore('='))
        }
        val lines = text.lines()
        val declarations = items.filter { it.kind == "decl" }.associate { it.key to digest(lines.span(it)) }
        return Code(hash, names, digest(json(catalog)), declarations)
    }

    fun code(data: JsonObject) = data.mapValues { (_, entry) ->
        entry.obj.let { Code(it.str("hash"), it.arr("names").strings.toSet(), it.str("catalog"),
            it.obj("declarations").mapValues { (_, value) -> value.str }) }
    }

    data class Strings(val structure: String, val values: Map<String, String>) {
        fun json() = mapOf("structure" to structure, "values" to values)
    }

    fun strings(text: String): Strings? {
        val entries = stringEntry.findAll(text).toList()
        if (entries.isEmpty()) return null
        val values = entries.associate { it.groupValues[2].replace('.', '_') to digest(it.value) }
        if (values.size != entries.size) return null
        // Keep the opening tag and all non-string XML. Styles, aliases, additions and removals are broad edits.
        val structure = stringEntry.replace(text) { it.value.substringBefore('>') }
        return Strings(digest(structure), values)
    }

    fun strings(data: JsonObject) = data.mapValues { (_, entry) ->
        entry.obj.let { Strings(it.str("structure"), it.obj("values").mapValues { value -> value.value.str }) }
    }

    private fun List<String>.span(item: KotlinScan.Item) = subList(item.start - 1, item.end).joinToString("\n")

    data class Declaration(val path: String, val key: String, val lines: IntRange, val names: Set<String>, val provider: Boolean)

    /** A source may contain unrelated previews, helpers and calls. Propagate through declaration bodies. */
    fun previewReach(source: Map<String, String>, changed: Set<String>, before: Map<String, Code>,
                     after: Map<String, Code>, resources: Set<String>): List<Declaration>? {
        data class Use(val decl: Declaration, val tokens: Set<String>, val changed: Boolean)

        val declarations = mutableListOf<Use>()
        val classChange = changed.any { path ->
            val old = before[path]?.declarations.orEmpty()
            after[path]?.declarations.orEmpty().any { (key, hash) ->
                key.substringBefore(' ') in setOf("class", "interface", "object") && old[key] != hash
            }
        }
        for ((path, text) in source) {
            if (path.endsWith(".java")) {
                val names = Regex("""\b(?:class|interface|enum|record)\s+(\w+)""").findAll(text)
                    .map { it.groupValues[1] }.toSet()
                declarations += Use(Declaration(path, "", 1..text.count { it == '\n' } + 1, names, false),
                    identifier.findAll(text).map { it.value }.toSet(), false)
                continue
            }
            val items = KotlinScan.items(text)
            val lines = text.lines()
            val aliases = items.filter { it.kind == "import" && " as " in it.header }.associate {
                it.header.substringAfterLast(" as ").trim('`', ' ') to it.header.substringBefore(" as ").substringAfterLast('.').trim('`', ' ')
            }
            val previous = before[path]?.declarations.orEmpty()
            val current = after[path]?.declarations.orEmpty()
            for (item in items.filter { it.kind == "decl" }) {
                val body = lines.span(item)
                val edited = path in changed && (previous.isEmpty() || current[item.key] != previous[item.key])
                if (edited && item.name.isEmpty()) return null
                if (edited && Regex("""\boperator\s+fun\b""").containsMatchIn(KotlinScan.codeMask(body))) return null
                val names = setOf(item.name) + identifier.findAll(item.receiver).map { it.value }.toSet()
                val owner = item.keyword in setOf("class", "object", "interface")
                val visible = if (owner) names + memberName.findAll(body).map { it.groupValues[1] }.toSet() +
                    propertyName.findAll(body).map { it.groupValues[1] }.toSet() else names
                val tokens = identifier.findAll(body).flatMap { token ->
                    listOfNotNull(token.value, aliases[token.value])
                }.toSet()
                val dynamic = (resources.isNotEmpty() && "getIdentifier" in tokens) ||
                    (classChange && "forName" in tokens)
                declarations += Use(Declaration(path, item.key, item.start..item.end, visible - "",
                    "PreviewParameterProvider" in tokens), tokens, edited || dynamic)
            }
        }
        val known = declarations.flatMapTo(resources.toMutableSet()) { it.decl.names }
        val reverse = mutableMapOf<String, MutableList<Int>>()
        val reached = linkedSetOf<Int>()
        for ((index, use) in declarations.withIndex()) {
            if (use.changed) reached += index
            for (token in use.tokens) if (token in known) reverse.getOrPut(token) { mutableListOf() } += index
        }
        val queue = ArrayDeque(resources + reached.flatMap { declarations[it].decl.names })
        val visited = mutableSetOf<String>()
        while (queue.isNotEmpty()) {
            val symbol = queue.removeFirst()
            if (!visited.add(symbol)) continue
            for (index in reverse[symbol].orEmpty()) {
                if (reached.add(index)) queue.addAll(declarations[index].decl.names)
            }
        }
        return reached.map { declarations[it].decl }
    }

    /** Follow both old and new names, conservatively keeping ambiguous receivers and imports. */
    fun reachable(text: Map<String, String>, changed: Set<String>, names: Map<String, Set<String>>,
                  extraNames: Set<String> = emptySet()): Set<String> {
        val known = names.values.flatten().toHashSet().apply { addAll(extraNames) }
        val uses = mutableMapOf<String, MutableSet<String>>()
        for ((path, source) in text) {
            // String literals also cover names used by reflective or name-based lookups.
            identifier.findAll(source).map { it.value }.filter { it in known }.distinct().forEach {
                uses.getOrPut(it) { linkedSetOf() } += path
            }
        }
        val affected = changed.toMutableSet()
        val visited = mutableSetOf<String>()
        val queue = ArrayDeque(extraNames + changed.flatMap { names[it].orEmpty() })
        while (queue.isNotEmpty()) {
            val name = queue.removeFirst()
            if (!visited.add(name)) continue
            for (path in uses[name].orEmpty()) {
                if (affected.add(path)) queue.addAll(names[path].orEmpty())
            }
        }
        return affected
    }
}
