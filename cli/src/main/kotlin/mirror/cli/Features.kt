package mirror.cli

import kotlinx.serialization.json.JsonObject
import java.security.MessageDigest

/** Only source metadata participates. No dependency on render output, timing or iteration order. */
internal object Features {
    private const val LIMIT = 300
    private const val DESIGN = "Design system"
    private val generic = setOf("app", "feature", "features", "impl", "api", "internal", "ui", "core",
        "common", "shared", "libraries", "libs", "modules", "services", "presentation")
    private val design = setOf("designsystem", "theme", "theming")
    private val boundary = Regex("(?<=[a-z0-9])(?=[A-Z])|(?<=[A-Z])(?=[A-Z][a-z])|[-_ ]+")

    data class Group(val name: String, val slug: String, val ids: List<String>)
    private data class Source(val id: String, val module: String, val pkg: String, val klass: String)

    private fun module(p: JsonObject, modules: List<String>, pkg: String): String {
        p.str("module").takeIf { it.isNotBlank() }?.let { return it }
        val file = p.str("file")
        if ("/src/" in file) return ":" + file.substringBefore("/src/").replace('/', ':')
        // Older indexes lack file links for some generated and multiplatform sources.
        if (modules.size == 1) return modules.single()
        return modules.firstOrNull { path ->
            val parts = path.trim(':').split(':').dropLastWhile { it in generic }
            parts.isNotEmpty() && ".$pkg.".contains("." + parts.joinToString(".") + ".")
        } ?: ":app"
    }

    private fun glob(pattern: String) = Regex(pattern.map {
        when (it) {
            '*' -> ".*"
            '?' -> "."
            else -> Regex.escape(it.toString())
        }
    }.joinToString(""))

    private fun slug(name: String): String {
        val simple = name.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-').take(80)
        if (simple.isNotEmpty() && simple != "all") return simple
        return "group"
    }

    fun group(previews: List<JsonObject>, modules: List<String>, overrides: Map<String, String> = emptyMap(),
              roots: List<String> = emptyList()): List<Group> {
        val paths = modules.sortedWith(compareByDescending<String> { it.count { c -> c == ':' } }.thenBy { it })
        val sources = previews.map { p ->
            val pkg = p.str("class").substringBeforeLast('.', "")
            Source(p.str("id"), module(p, paths, pkg), pkg, p.str("class").substringAfterLast('.').removeSuffix("Kt"))
        }
        val rules = overrides.map { (key, value) -> glob(key) to value }
        // Recover word boundaries for lowercase packages from matching class prefixes.
        val spellings = sources.flatMap { s ->
            val words = s.klass.split(boundary)
            words.indices.map { i -> words.take(i + 1).joinToString(" ") }
        }.distinct().sorted().associateBy { it.replace(" ", "").lowercase() }
        fun title(segment: String): String {
            val words = spellings[segment] ?: segment.replace(boundary, " ")
            return words.replaceFirstChar { it.uppercase() }
        }
        val assigned = mutableMapOf<String, MutableList<Source>>()
        fun add(name: String, items: List<Source>) { assigned.getOrPut(name) { mutableListOf() }.addAll(items) }
        fun split(items: List<Source>, prefix: String, fallback: String, minimum: Int = 2) {
            // A module can span unrelated namespaces. Strip the configured scan roots
            // before finding the common package, e.g. avoid "com" and "org" features.
            val packages = items.map { source ->
                val root = roots.filter { source.pkg == it || source.pkg.startsWith("$it.") }.maxByOrNull { it.length }
                source.pkg.removePrefix(root.orEmpty()).split('.').filterNot { it.isEmpty() || it.lowercase() in generic }
            }
            val first = packages.first()
            val depth = first.indices.firstOrNull { i -> packages.any { it.getOrNull(i) != first[i] } } ?: first.size
            val parts = items.indices.groupBy { packages[it].getOrNull(depth) }
            if (parts.size < minimum) {
                add(fallback, items)
                return
            }
            for ((part, indices) in parts) {
                val subset = indices.map { items[it] }
                val name = if (part == null) fallback else prefix + title(part)
                if (subset.size > LIMIT && part != null) split(subset, "$name · ", name)
                else add(name, subset)
            }
        }
        val byModule = sources.groupBy { it.module }
        val named = mutableMapOf<String, MutableList<Source>>()
        for ((path, items) in byModule) {
            val parts = path.split(':').filter { it.isNotEmpty() }
            val meaningful = parts.flatMap { it.split('-', '_') }.filterNot { it.lowercase() in generic }.distinct()
            val isDesign = parts.any {
                val key = it.lowercase().replace("-", "").replace("_", "")
                key in design || key.endsWith("designsystem") || key.startsWith("designsystem")
            }
            val name = when {
                isDesign -> DESIGN
                meaningful.isNotEmpty() -> meaningful.joinToString(" ") { title(it) }
                parts.lastOrNull() == "ui" -> "Shared UI"
                else -> title(parts.lastOrNull() ?: "App")
            }
            if (!isDesign && (byModule.size == 1 || path == ":app")) split(items, "", name)
            else if (!isDesign && meaningful.isEmpty()) split(items, "", name, if (items.size > LIMIT) 2 else 3)
            else named.getOrPut(name) { mutableListOf() }.addAll(items)
        }
        for ((name, items) in named) {
            if (items.size > LIMIT) split(items, "$name · ", name) else add(name, items)
        }
        // Apply overrides after inferring roots so a partial override cannot move unrelated previews.
        val groups = mutableMapOf<String, MutableList<String>>()
        for ((name, items) in assigned) for (s in items) {
            val label = rules.firstOrNull { (re, _) -> re.matches(s.module) || re.matches(s.pkg) }?.second ?: name
            groups.getOrPut(label) { mutableListOf() }.add(s.id)
        }
        val collisions = groups.keys.groupingBy(::slug).eachCount()
        return groups.keys.sortedWith(compareBy<String> { it != DESIGN && !it.startsWith("$DESIGN · ") }
            .thenBy { it.lowercase() }.thenBy { it }).map { name ->
            val base = slug(name)
            val suffix = if (collisions.getValue(base) > 1 || base == "group")
                "-" + MessageDigest.getInstance("SHA-256").digest(name.toByteArray()).take(6).joinToString("") { "%02x".format(it) }
            else ""
            Group(name, base + suffix, groups.getValue(name).sorted())
        }
    }
}
