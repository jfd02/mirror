package mirror.cli

import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlin.io.path.exists
import kotlin.io.path.isRegularFile
import kotlin.io.path.readText
import kotlin.io.path.writeText

internal object LiveCoverage {
    private val unresolved = Regex(
        """Unresolved reference '([\w.]+)'|Unresolved qualified name: ([\w.]+)|Cannot access '(?:class|interface|object) (\w+)""",
    )
    private val lineNumber = Regex("""^[^:]+\.kt:(\d+)(?::\d+)? """)
    private val location = Regex("""^(?:[^:]+\.kt:\d+(?::\d+)? |registry: )""")
    private val call = Regex("""\b([A-Za-z_]\w*(?:\.\w+)*)\s*[(\{]""")
    private val qualifiedReference = Regex("""\b\w+(?:\s*\??\.\s*\w+)+""")
    private val imported = Regex("""^import\s+([\w.]+)(\.\*)?(?:\s+as\s+(\w+))?""")
    private val declaration = Regex("""^\w+ (.+?)(?:#\d+)?$""")
    private val classLiteral = Regex("""actual type is 'KClass<(\w+)>'""")

    private data class Diagnostic(val file: String, val key: String, val message: String, val kind: String)
    private data class Cause(val group: String, val symbol: String, val chain: List<Diagnostic>)
    private data class Source(
        val pkg: String, val imports: Map<String, String>, val stars: List<String>,
        val items: List<KotlinScan.Item>, val text: String,
    ) {
        val code by lazy { KotlinScan.codeMask(text, includeTemplates = true).lines() }
        val members by lazy { KotlinMembers.scan(text).members }
    }
    private enum class Kind { MISSING, PRUNED, STUBBED, ANNOTATION }
    private class Totals {
        private val counts = IntArray(Kind.entries.size)
        val missing get() = counts[Kind.MISSING.ordinal]
        val pruned get() = counts[Kind.PRUNED.ordinal]
        val stubbed get() = counts[Kind.STUBBED.ordinal]
        fun increment(kind: Kind) { counts[kind.ordinal]++ }
        fun fields() = mapOf("jvmMissing" to missing, "pruned" to pruned, "stubbed" to stubbed,
            "annotations" to counts[Kind.ANNOTATION.ordinal])
    }
    private class Family {
        val totals = Totals()
        val roots = linkedMapOf<String, Totals>()
    }

    private class Trace(app: App, pruned: JsonObject) {
        val entries = pruned.flatMap { (file, row) ->
            buildList {
                for (kind in listOf("decls", "members", "imports", "annotations")) {
                    for ((key, message) in row.obj.obj(kind)) add(Diagnostic(file, key, message.str, kind))
                }
                if (row.obj.str("whole").isNotEmpty()) add(Diagnostic(file, "", row.obj.str("whole"), "whole"))
            }
        }
        private val sources = mutableMapOf<String, Source>()
        private val root = app.root
        private val byFile = entries.groupBy { it.file }
        private val declarations = buildMap<String, MutableList<Diagnostic>> {
            for (row in this@Trace.entries) {
                val paths = when (row.kind) {
                    "decls" -> listOf(name(row.key))
                    "members" -> memberPaths(row.key)
                    else -> continue
                }
                for (path in paths) getOrPut(qualifiedName(source(row.file).pkg, path)) { mutableListOf() }.add(row)
            }
        }

        private fun source(file: String): Source = sources.getOrPut(file) {
            val path = root / file
            val text = if (file.isNotEmpty() && path.isRegularFile()) path.readText() else ""
            val items = KotlinScan.items(text)
            val pkg = items.firstOrNull { it.kind == "package" }?.header.orEmpty().substringAfter("package ", "").trimEnd(';')
            val imports = items.mapNotNull { item -> imported.find(item.header)?.takeIf { item.kind == "import" } }
            Source(pkg, imports.filter { it.groupValues[2].isEmpty() }.associate {
                val fq = it.groupValues[1]
                it.groupValues[3].ifEmpty { fq.substringAfterLast('.') } to fq
            }, imports.filter { it.groupValues[2].isNotEmpty() }.map { it.groupValues[1] }, items, text)
        }

        private fun name(key: String) = declaration.matchEntire(key.substringAfterLast(KotlinMembers.separator)
            .removePrefix("companion "))?.groupValues?.get(1)?.substringAfterLast('.').orEmpty()

        private fun memberPaths(key: String): List<String> {
            val parts = key.split(KotlinMembers.separator)
            val explicit = parts.joinToString(".", transform = ::name)
            val implicit = parts.dropLast(1).filterNot { it.startsWith("companion object ") }
                .plus(parts.last()).joinToString(".", transform = ::name)
            return listOf(explicit, implicit).distinct()
        }

        private fun resolvePath(source: Source, path: String): List<Diagnostic> {
            val alias = path.substringBefore('.')
            val tail = path.removePrefix(alias)
            val imported = source.imports[alias]?.let { it + tail }
            return if (imported != null) declarations[imported].orEmpty() else
                declarations[path].orEmpty().ifEmpty { declarations[qualifiedName(source.pkg, path)].orEmpty() }
                    .ifEmpty { source.stars.flatMap { declarations["$it.$path"].orEmpty() } }
        }

        private fun memberReferences(row: Diagnostic, source: Source, token: String, line: Int?): List<Diagnostic> {
            val current = line?.let { source.code.getOrNull(it - 1) }.orEmpty()
            val previous = line?.let { source.code.getOrNull(it - 2) }.orEmpty()
            val code = if (current.trimStart().startsWith('.') || current.trimStart().startsWith("?.") ||
                previous.trimEnd().endsWith('.')
            ) "$previous\n$current" else current
            val references = qualifiedReference.findAll(code).flatMap { match ->
                val parts = match.value.filterNot { it.isWhitespace() || it == '?' }.split('.')
                parts.indices.drop(1).filter { parts[it] == token }.flatMap { index ->
                    resolvePath(source, parts.take(index + 1).joinToString("."))
                }
            }.filter { it.kind == "members" }.distinct().toList()
            if (references.isNotEmpty() || row.kind != "members") return references
            val scope = row.key.substringBeforeLast(KotlinMembers.separator)
            return memberPaths(scope).flatMap { resolvePath(source, "$it.$token") }
                .filter { it.kind == "members" }.distinct()
        }

        fun preview(entry: JsonObject): Diagnostic? {
            val file = entry.str("file")
            val rows = byFile[file].orEmpty()
            if (rows.isEmpty()) return null
            val line = entry.int("line")
            val method = entry.str("method")
            val item = source(file).items.firstOrNull { it.name == method && line in it.start..it.end }
            return rows.firstOrNull { it.kind == "whole" }
                ?: rows.firstOrNull { it.kind == "decls" && it.key == item?.key }
                ?: rows.singleOrNull { it.kind == "decls" && name(it.key) == method }
        }

        fun cause(first: Diagnostic): Cause {
            val chain = mutableListOf(first)
            var row = first
            while (true) {
                val source = source(row.file)
                val token = unresolved.find(row.message)?.groupValues?.drop(1)?.firstOrNull { it.isNotEmpty() }
                    ?: classLiteral.find(row.message)?.groupValues?.get(1)
                val import = imported.find(row.key)?.groupValues?.get(1).takeIf { row.kind == "imports" }
                val qualified = import ?: token?.let { source.imports[it] ?: it.takeIf { '.' in it } }
                // K2 points to the first named argument after an overload disappears.
                // The call on that line may just initialize the argument.
                val namedArgument = "No parameter with name" in row.message
                val callLine = lineNumber.find(row.message)?.groupValues?.get(1)?.toIntOrNull()?.let { line ->
                    if (namedArgument && source.code.getOrNull(line - 2)?.trimEnd()?.endsWith('(') == true) line - 1 else line
                }
                val candidates = when {
                    qualified != null -> owners(qualified)
                    token != null -> memberReferences(row, source, token, callLine).ifEmpty {
                        val local = declarations[qualifiedName(source.pkg, token)].orEmpty()
                        local.filter { it.file == row.file }.ifEmpty { local }.ifEmpty {
                            source.stars.flatMap { declarations["$it.$token"].orEmpty() }
                        }
                    }
                    row.kind in setOf("decls", "members", "stubs") -> {
                        // Inference can fail at a call to an overload that was pruned in an earlier round.
                        val line = callLine
                        val code = line?.let { source.code.getOrNull(it - 1) }.orEmpty()
                        calls(source, code).ifEmpty {
                            // An untyped argument such as emptyList() loses its expected
                            // type when the enclosing call is removed.
                            val previous = line?.let { source.code.getOrNull(it - 2) }?.trimEnd()
                            if ("Cannot infer type" in row.message && previous?.endsWith('(') == true)
                                calls(source, previous) else emptyList()
                        }
                    }
                    else -> emptyList()
                }
                val remaining = candidates.filterNot { it in chain }
                val target = if (callLine != null && (namedArgument || remaining.size > 1)) {
                    matchingOverload(source, callLine, remaining)
                } else remaining.singleOrNull()
                if (target == null) {
                    val message = location.replace(row.message, "")
                    val symbol = qualified ?: token ?: message
                    val group = when {
                        qualified != null -> library(qualified)
                        token != null -> "Unresolved symbol"
                        row.message.startsWith("registry: ") || "exposes its 'private" in message -> "Preview registry"
                        else -> "Compiler / ${source.pkg.ifEmpty { "unknown package" }}"
                    }
                    return Cause(group, symbol, chain)
                }
                chain += target
                row = target
            }
        }

        private fun owners(path: String): List<Diagnostic> {
            var fq = path
            while (fq !in declarations && '.' in fq) fq = fq.substringBeforeLast('.')
            return declarations[fq].orEmpty()
        }

        private fun calls(source: Source, code: String) = call.findAll(code).flatMap { match ->
            // Try an extension function before the owner of a nested type.
            val path = match.groupValues[1]
            val name = path.substringAfterLast('.')
            resolvePath(source, path).ifEmpty {
                owners(source.imports[name] ?: qualifiedName(source.pkg, name)).ifEmpty {
                    source.imports[path.substringBefore('.')]?.let(::owners).orEmpty()
                }
            }
        }.distinct().toList()

        // A preview may select an overload by named arguments or a trailing lambda.
        // Follow the unique compatible declaration instead of stopping at its
        // now-unresolved name. Leave ambiguous or positional calls alone.
        private fun matchingOverload(caller: Source, line: Int, choices: List<Diagnostic>): Diagnostic? {
            val called = choices.map { name(it.key) }.distinct().singleOrNull() ?: return null
            val pattern = Regex("""\b${Regex.escape(called)}\s*\(""")
            fun arguments(src: Source, start: Int, end: Int): String? {
                if (start !in 1..src.code.size) return null
                val open = pattern.find(src.code[start - 1])?.range?.last ?: return null
                val code = src.code.subList(start - 1, minOf(end, src.code.size)).joinToString("\n")
                val close = KotlinScan.closingParen(code, open)
                return if (close == code.length) null else code.substring(open + 1, close)
            }
            val trailing = caller.code.getOrNull(line - 1)?.trim() == "$called {"
            val named = KotlinScan.splitArgs(arguments(caller, line, line + 100)).mapNotNull { it.first }
            if (named.isEmpty() && !trailing) return null
            return choices.filter { choice ->
                val src = source(choice.file)
                val parameters = if (choice.kind == "members") {
                    val member = src.members.firstOrNull { it.key == choice.key } ?: return null
                    arguments(src, member.line, member.endLine)
                } else {
                    val item = src.items.firstOrNull { it.key == choice.key } ?: return null
                    arguments(src, item.declLine, item.end)
                } ?: return null
                // A class and its composable factory can have the same name.
                if (trailing) {
                    val params = KotlinScan.parameters(parameters)
                    return@filter params.lastOrNull()?.text?.contains("->") == true &&
                        params.dropLast(1).all { it.defaultValue != null }
                }
                named.all { Regex("""\b$it\s*:""").containsMatchIn(parameters) }
            }.singleOrNull()
        }

        private fun qualifiedName(pkg: String, name: String) = if (pkg.isEmpty()) name else "$pkg.$name"
    }

    private fun library(symbol: String): String {
        val parts = symbol.split('.')
        val segments = when {
            symbol.startsWith("android.") || symbol.startsWith("java.") || symbol.startsWith("javax.") -> 2
            symbol.startsWith("androidx.compose.") -> 3
            symbol.startsWith("androidx.") || symbol.startsWith("kotlinx.") -> 2
            symbol.startsWith("coil.") || symbol.startsWith("coil3.") || symbol.startsWith("timber.") -> 2
            else -> 3
        }
        return parts.dropLast(1).take(segments).joinToString(".").ifEmpty { symbol }
    }

    // These source configurations have no matching JVM entry. The caller can
    // select index zero, but cannot enumerate the rest of the provider in Wasm.
    internal fun unindexedProviders(registry: JsonObject): List<String> =
        registry.arr("standalone").map { it.obj }
            .filter { (it["previewIndex"] ?: JsonNull) != JsonNull }
            .map { it.str("id") }

    // Use the selected distribution's exclusions and revision-local source lines.
    // Another build may already have replaced the workspace's prune file.
    fun notes(app: App, pruned: JsonObject, missing: List<JsonObject>): Map<String, String> {
        if (missing.isEmpty()) return emptyMap()
        val trace = Trace(app, pruned)
        return missing.associate { preview ->
            val chain = trace.preview(preview)?.let(trace::cause)?.chain.orEmpty()
            preview.str("id") to chain.joinToString(" ← ") {
                if (it.kind == "members") "${it.key} (${it.message})" else it.message
            }
                .ifEmpty { "not in the live build (excluded by the app's live config)" }
        }
    }

    fun write(app: App, registry: JsonObject) {
        val providers = unindexedProviders(registry)
        if (providers.isNotEmpty()) {
            System.err.println("Warning: ${providers.size} parameterized preview configurations lack a JVM index entry. " +
                "Only the first provider value is available for each. Run mirror render ${app.name} before rebuilding live.")
        }
        val ids = registry.arr("ids").strings.toSet()
        val index = app.renderDir / "index.json"
        val rendered = if (index.exists()) index.readJson().obj.arr("previews").map { it.obj }.filter {
            !it.bool("error") && (app.renderDir / "shots/${it.str("id")}.png").isRegularFile()
        } else emptyList()
        val trace = Trace(app, registry.obj("pruned"))
        val sources = registry.obj("previewSources")
        val skipped = registry.obj("skippedPreviews")
        val families = linkedMapOf<String, Family>()
        fun describe(cause: Cause) = mapOf(
            "group" to cause.group, "root" to cause.symbol,
            "chain" to cause.chain.map { mapOf("file" to it.file, "entry" to it.key, "diagnostic" to it.message) },
        )
        fun count(cause: Cause, kind: Kind) {
            val family = families.getOrPut(cause.group) { Family() }
            family.totals.increment(kind)
            family.roots.getOrPut(cause.symbol) { Totals() }.increment(kind)
        }
        for (entry in trace.entries) {
            val kind = if (entry.kind == "annotations") Kind.ANNOTATION else Kind.PRUNED
            count(trace.cause(entry), kind)
        }
        val stubbed = registry.obj("stubbed").flatMap { (file, bodies) ->
            bodies.obj.map { (key, message) ->
                val cause = trace.cause(Diagnostic(file, key, message.str, "stubs"))
                count(cause, Kind.STUBBED)
                describe(cause)
            }
        }
        val missing = rendered.filter { it.str("id") !in ids }.associate { preview ->
            val file = preview.str("file")
            val method = preview.str("method")
            val cause = trace.preview(preview)?.let(trace::cause) ?: when {
                sources.isNotEmpty() && file !in sources -> Cause("Source selection",
                    "Rendered file is outside the selected live sources", emptyList())
                file in sources && !sources.bool(file) -> Cause("Source selection",
                    "Rendered file comes from a dependency or another source set", emptyList())
                else -> Cause("Preview registry", skipped.obj(file).str("fun $method",
                    "No compiled registry entry for this source and configuration"), emptyList())
            }
            count(cause, Kind.MISSING)
            preview.str("id") to describe(cause)
        }
        val groups = families.entries.sortedWith(compareByDescending<Map.Entry<String, Family>> { it.value.totals.missing }
            .thenByDescending { it.value.totals.pruned }.thenByDescending { it.value.totals.stubbed }.thenBy { it.key })
        val byRoot = compareByDescending<Map.Entry<String, Totals>> { it.value.missing }
            .thenByDescending { it.value.pruned }.thenByDescending { it.value.stubbed }.thenBy { it.key }
        val report = mapOf(
            "app" to app.name, "live" to ids.size, "jvmIndexAvailable" to index.exists(),
            "jvmRendered" to rendered.size, "liveWithJvmRender" to rendered.size - missing.size,
            "groups" to groups.map { (group, family) ->
                mapOf("group" to group, "roots" to family.roots.entries.sortedWith(byRoot).map { (root, totals) ->
                    mapOf("root" to root) + totals.fields()
                }) + family.totals.fields()
            },
            "unindexedProviders" to providers,
            "partial" to registry.arr("partial"),
            "stubbed" to stubbed,
            "missing" to missing,
        )
        (app.out / "live/coverage.json").writeText(json(report, indent = 1))
    }

    fun print(app: App) {
        val dir = app.out / "live"
        val report = dir / "coverage.json"
        val registry = dir / "dist/registry.json"
        if (!registry.exists()) fail("No live build; run: mirror live ${app.name}")
        write(app, registry.readJson().obj)
        val data = report.readJson().obj
        println("${app.title}: ${data.int("live")} registered, ${data.int("liveWithJvmRender")}/${data.int("jvmRendered")} JVM renders registered live")
        if (data.arr("partial").isNotEmpty()) println("${data.arr("partial").size} live frames with placeholders")
        if (!data.bool("jvmIndexAvailable")) println("JVM render index unavailable")
        println("JVM missing | pruned | stubbed | annotations | root family")
        for (row in data.arr("groups").map { it.obj }) {
            println("${row.int("jvmMissing").toString().padStart(11)} | ${row.int("pruned").toString().padStart(6)} | " +
                "${row.int("stubbed").toString().padStart(7)} | ${row.int("annotations").toString().padStart(11)} | ${row.str("group")}")
        }
        println(report)
    }
}
