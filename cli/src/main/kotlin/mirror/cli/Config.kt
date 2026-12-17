package mirror.cli

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import java.nio.file.StandardCopyOption.*
import java.time.Instant
import java.util.Locale
import java.util.Properties
import kotlin.io.path.*
import kotlin.math.round

internal val REPO: Path = Path(System.getenv("MIRROR_ROOT") ?: System.getenv("CANVAS_ROOT") ?: ".").toRealPath()
internal val OUT: Path = REPO / "out"
internal val HOME: Path = Path(System.getProperty("user.home"))
internal val mirrorData = System.getenv("MIRROR_DATA")
internal val mirrorCache: Path = HOME.resolve(".cache/mirror")
internal operator fun Path.div(part: String): Path = resolve(part)
internal fun Path.children(): List<Path> = if (isDirectory()) listDirectoryEntries() else emptyList()
internal fun Path.walk(): List<Path> =
    if (isDirectory()) Files.walk(this).use { it.toList() } else emptyList()
internal fun Path.real(): Path {
    val normalized = toAbsolutePath().normalize()
    return if (normalized.exists()) normalized.toRealPath()
    else normalized.parent.real() / normalized.name
}
internal fun Path.removeTree() {
    if (isSymbolicLink()) deleteExisting()
    else walk().asReversed().forEach { it.deleteExisting() }
}
internal fun Path.copyFile(to: Path) {
    Files.copy(this, to, REPLACE_EXISTING, COPY_ATTRIBUTES)
}
internal fun installProjectLicense(root: Path, directory: Path) {
    directory.createDirectories()
    for (name in listOf("LICENSE", "NOTICE")) (root / name).copyFile(directory / name)
}
internal fun Path.copyTree(to: Path) {
    check(isDirectory()) { "No such directory: $this" }
    check(!to.exists(NOFOLLOW_LINKS)) { "Destination already exists: $to" }
    walk().forEach { from ->
        val target = to.resolve(from.relativeTo(this))
        if (from.isDirectory()) target.createDirectories() else from.copyFile(target)
    }
}

internal data class App(
    val name: String,
    val title: String,
    val root: Path,
    val modules: List<String>,
    val packages: List<String>,
    val live: JsonObject,
    val fetch: JsonObject,
    val renderGradleProperties: Map<String, String>,
    val renderMaxWorkers: Int?,
    val render: JsonObject,
    val localMavenRepositories: List<JsonObject>,
    val variants: JsonObject,
    val isolatedApplication: List<String>,
    val features: Map<String, String> = emptyMap(),
    val moduleDirectories: Map<String, String> = emptyMap(),
    val renderVariant: String = "Debug",
    val previewTheme: String = "",
    val renderTestSourceExcludes: List<String> = emptyList(),
    val renderOutput: Path? = null,
    val version: BoardVersion? = null,
    val previewThemeNight: String = "",
    val discoverModules: Boolean = false,
    val scheme: Scheme? = null,
    val schemes: List<Scheme> = emptyList(),
) {
    val appOut get() = OUT / name
    val out get() = version?.directory ?: (scheme?.takeUnless { it.primary }?.let { appOut / "schemes/${it.id}" } ?: appOut)
    val renderDir get() = renderOutput ?: out / "render"
    val textSamplesDir get() = (renderOutput ?: out) / "text/samples"
    val boardDir get() = out / "board"
    // A Gradle project can map its project path to a different checkout directory.
    fun moduleDir(module: String) = root / (moduleDirectories[module] ?: module.trim(':').replace(':', '/'))
    fun renderVariant(module: String) =
        render.obj("variants").str(module).ifBlank { variants.str(module).ifBlank { renderVariant } }
    // Android KMP previews can be declared in either the Android or shared source set.
    fun sourceRoots(module: String): List<Path> {
        val sets = listOf("main", "debug", "androidMain", "commonMain") + render.obj("sourceSets").arr(module).strings
        // Modules that set java.srcDirs themselves, such as a flat 'src', name their directories here.
        val custom = render.obj("sourceRoots").arr(module).strings.map { moduleDir(module) / it }
        return (sets.distinct().flatMap { set -> listOf("java", "kotlin").map { moduleDir(module) / "src/$set/$it" } } + custom)
            .distinct().filter { it.isDirectory() }
    }
    // Use the selected test APK's manifest, which can differ from the launcher's.
    fun unitTestManifest(module: String): Path? {
        val selected = (renderDir / "variants.json").takeIf { it.exists() }?.readJson().obj
        val root = moduleDir(module)
        val variant = selected.str(module).ifEmpty { renderVariant(module) }
        val unitTest = variant.replaceFirstChar { it.lowercaseChar() } + "UnitTest"
        val configDir = root / "build/intermediates/unit_test_config_directory/$unitTest"
        val config = configDir.children().map { it / "out/com/android/tools/test_config.properties" }
            .firstOrNull { it.isRegularFile() } ?: return null
        val properties = Properties().apply { config.inputStream().use { load(it) } }
        return properties.getProperty("android_merged_manifest")?.let(root::resolve)?.takeIf { it.isRegularFile() }
    }

    // The target SDK as Robolectric sees it in the unit-test merged manifest.
    fun targetSdk(): Int? {
        val target = Regex("""android:targetSdkVersion="(\d+)"""")
        for (module in modules) {
            val sdk = unitTestManifest(module)?.readText()?.let { target.find(it) }
            if (sdk != null) return sdk.groupValues[1].toInt()
            val base = moduleDir(module) / "build/intermediates/merged_manifest"
            val manifests = base.children().filter { it.name.endsWith("UnitTest") || it.name.endsWith("HostTest") }
                .flatMap { it.children() }.map { it / "AndroidManifest.xml" }
                .filter { it.exists() }.sorted()
            for (file in manifests) {
                val match = target.find(file.readText())
                if (match != null) return match.groupValues[1].toInt()
            }
        }
        return null
    }
}

internal fun load(nameOrPath: String): App {
    val path = Path(nameOrPath)
    val raw = (if (path.extension.isEmpty()) REPO / "apps/$nameOrPath.json" else path).readJson().obj
    val root = Path(raw.str("root"))
    val render = raw.obj("render")
    val renderGradleProperties = render.obj("gradleProperties").mapValues { (key, value) ->
        (value as? JsonPrimitive)?.takeUnless { it is JsonNull }?.content
            ?: fail("Expected a scalar value for render.gradleProperties.$key")
    }
    val renderMaxWorkers = render["maxWorkers"]?.let {
        it.str.toIntOrNull()?.takeIf { workers -> workers > 0 } ?: fail("Expected a positive render.maxWorkers")
    }
    return App(
        raw.str("name"), raw.str("title", raw.str("name")),
        if (root.isAbsolute) root else (REPO / root.toString()).real(),
        raw["modules"]?.strings ?: listOf(":app"), raw.arr("packages").map { it.str },
        raw["live"].obj, raw["fetch"].obj, renderGradleProperties, renderMaxWorkers, render,
        raw.arr("localMavenRepositories").map { it.obj },
        raw.obj("variants"), raw.arr("isolatedApplication").strings,
        raw.obj("features").mapValues { (pattern, name) ->
            (name as? JsonPrimitive)?.takeIf { it.isString }?.content?.trim()?.takeIf { it.isNotEmpty() }
                ?: fail("Expected a nonempty feature name for $pattern")
        },
        raw.obj("moduleDirectories").mapValues { it.value.str },
        raw.str("renderVariant", "Debug"), raw.str("previewTheme"), raw.arr("renderTestSourceExcludes").strings,
        previewThemeNight = raw.str("previewThemeNight"),
        discoverModules = "modules" !in raw,
    )
}

internal fun javaHome(minVersion: Int = 21): Path {
    val candidates = mutableListOf<Path>()
    System.getenv("JAVA_HOME")?.takeIf { it.isNotEmpty() }?.let { candidates += listOf(Path(it)) }
    val javaHome = Path("/usr/libexec/java_home")
    if (javaHome.isExecutable()) {
        val result = captureProcess(listOf(javaHome.toString(), "-v", "$minVersion+"))
        if (result.code == 0) candidates += listOf(Path(result.stdout.trim()))
    }
    val cached = (HOME / ".gradle/jdks").children().sorted()
    candidates += cached.flatMap { parent -> parent.children().sorted().map { it / "Contents/Home" } }
    candidates += cached.filter { (it / "bin").isDirectory() }
    for (home in candidates) {
        val release = home / "release"
        if (!release.exists()) continue
        val version = release.readLines().firstOrNull { it.startsWith("JAVA_VERSION=") }
            ?.substringAfter('=').orEmpty().trim('"').substringBefore('.').toIntOrNull()
        if (version != null && version >= minVersion) return home.real()
    }
    fail("Need a JDK $minVersion+; set JAVA_HOME.")
}

internal fun androidHome(): String {
    for (key in listOf("ANDROID_HOME", "ANDROID_SDK_ROOT")) {
        System.getenv(key)?.takeIf { it.isNotEmpty() }?.let { return it }
    }
    val default = HOME / "Library/Android/sdk"
    if (default.isDirectory()) return default.toString()
    fail("Android SDK not found; set ANDROID_HOME.")
}

internal fun gradleEnv() = buildMap {
    put("JAVA_HOME", javaHome().toString())
    put("ANDROID_HOME", androidHome())
    mirrorData?.takeIf { it.isNotBlank() }?.let { data ->
        val dataDir = Path.of(data)
        // Multiplatform configuration can run the Kotlin/Native commonizer even for Android tasks.
        if (System.getenv("KONAN_DATA_DIR").isNullOrBlank()) put("KONAN_DATA_DIR", (dataDir / "konan").toString())
        if (System.getenv("YARN_CACHE_FOLDER").isNullOrBlank()) put("YARN_CACHE_FOLDER", (dataDir / "yarn-cache").toString())
    }
}
// --no-scan: some apps publish a Gradle build scan on every build, which would upload this machine's details.
internal fun gradleCmd(project: Path) =
    Regex("\\S+").findAll((System.getenv("MIRROR_GRADLE_PREFIX") ?: System.getenv("CANVAS_GRADLE_PREFIX")).orEmpty()).map { it.value }.toList() +
        listOf((project / "gradlew").toString(), "-p", project.toString(), "--console=plain", "--no-scan")

internal fun process(command: List<String>, cwd: Path? = null, env: Map<String, String> = emptyMap()) =
    ProcessBuilder(command).apply {
        if (cwd != null) directory(cwd.toFile())
        environment().putAll(env)
    }

internal fun ProcessBuilder.logged(log: Path): Process =
    redirectErrorStream(true).redirectOutput(log.toFile()).start()

internal fun runChecked(command: List<String>, cwd: Path? = null) {
    val child = process(command, cwd).inheritIO().start()
    withChild(child) {
        val code = child.waitFor()
        if (code != 0) fail("Command failed with exit status $code: ${command.joinToString(" ")}")
    }
}

internal fun <T> withChild(child: Process, block: () -> T): T {
    val hook = Thread { child.destroy() }
    Runtime.getRuntime().addShutdownHook(hook)
    return try {
        block()
    } finally {
        if (child.isAlive) child.destroy()
        Runtime.getRuntime().removeShutdownHook(hook)
    }
}

internal data class ProcessResult(val code: Int, val stdout: String, val stderr: String)
internal fun captureProcess(command: List<String>, env: Map<String, String> = emptyMap()): ProcessResult {
    val child = process(command, env = env).start()
    child.outputStream.close()
    return withChild(child) {
        val stdout = java.util.concurrent.CompletableFuture.supplyAsync {
            child.inputStream.bufferedReader().use { it.readText() }
        }
        val stderr = java.util.concurrent.CompletableFuture.supplyAsync {
            child.errorStream.bufferedReader().use { it.readText() }
        }
        ProcessResult(child.waitFor(), stdout.get(), stderr.get())
    }
}

internal fun Path.logTail(lines: Int) = readLines().takeLast(lines).joinToString("\n")
internal fun gradleFailure(log: Path): Nothing {
    System.err.println(log.logTail(40))
    fail("Gradle failed (log: $log)")
}

internal fun now() = Instant.now().epochSecond
internal fun tick() = System.nanoTime()
internal fun elapsed(start: Long) = (tick() - start) / 1e9
internal fun rounded(value: Double, digits: Int): Double =
    if (value == 0.0) value else BigDecimal(value).setScale(digits, RoundingMode.HALF_EVEN).toDouble()
internal fun seconds(start: Long) = round(elapsed(start)).toLong()
internal fun fmt(pattern: String, vararg args: Any) = String.format(Locale.ROOT, pattern, *args)
internal fun fixed(value: Double, digits: Int): String {
    val decimal = BigDecimal(value).setScale(digits, RoundingMode.HALF_EVEN).toPlainString()
    return if (decimal.startsWith('-') || value.toRawBits() >= 0) decimal else "-$decimal"
}
internal fun percent(value: Double, digits: Int) = fixed(value * 100, digits) + "%"
internal fun general(value: Double): String {
    if (value == 0.0) return if (value.toRawBits() < 0) "-0" else "0"
    val d = BigDecimal(value).round(MathContext(6, RoundingMode.HALF_EVEN)).stripTrailingZeros()
    val exponent = d.precision() - d.scale() - 1
    return if (exponent in -4..5) d.toPlainString()
    else d.movePointLeft(exponent).toPlainString() + fmt("e%+03d", exponent)
}

internal class CliFailure(message: String? = null, val status: Int = 1) : RuntimeException(message)
internal fun fail(message: String): Nothing = throw CliFailure(message)

internal fun Path.readJson() = Json.parseToJsonElement(readText())
internal val JsonElement?.obj: JsonObject get() = this as? JsonObject ?: JsonObject(emptyMap())
internal val JsonElement?.arr: JsonArray get() = this as? JsonArray ?: JsonArray(emptyList())
internal val JsonElement?.str: String get() = (this as? JsonPrimitive)?.takeUnless { it is JsonNull }?.content.orEmpty()
internal val JsonElement?.strings get() = arr.map { it.str }
internal val JsonElement?.int get() = str.toIntOrNull() ?: 0
internal val JsonElement?.double get() = str.toDoubleOrNull() ?: 0.0
internal fun JsonObject.str(key: String, default: String = "") = this[key]?.takeUnless { it is JsonNull }?.str ?: default
internal fun JsonObject.arr(key: String) = this[key].arr
internal fun JsonObject.obj(key: String) = this[key].obj
internal fun JsonObject.int(key: String, default: Int = 0) = this[key].str.toIntOrNull() ?: default
internal fun JsonObject.bool(key: String) = this[key].truth()
internal fun JsonElement?.truth(): Boolean = when (this) {
    null, JsonNull -> false
    is JsonObject -> isNotEmpty()
    is JsonArray -> isNotEmpty()
    is JsonPrimitive -> if (isString) content.isNotEmpty() else content != "false" && content.toDoubleOrNull() != 0.0
}
internal fun String.takeChars(max: Int): String = substring(0, offsetByCodePoints(0, minOf(max, codePointCount(0, length))))
internal fun String.sliceChars(start: Int, end: Int): String {
    val length = codePointCount(0, this.length)
    return substring(offsetByCodePoints(0, start.coerceIn(0, length)), offsetByCodePoints(0, end.coerceIn(start.coerceIn(0, length), length)))
}

// Match the reference JSON writer's insertion order, spacing, escaping, and float spelling.
internal fun json(value: Any?, indent: Int? = null, compact: Boolean = false, ascii: Boolean = true, sort: Boolean = false): String =
    buildString { JsonOutput(this, indent, compact, ascii, sort).write(value, 0) }

private class JsonOutput(
    val out: StringBuilder, val indent: Int?, val compact: Boolean, val ascii: Boolean, val sort: Boolean,
) {
    fun write(value: Any?, depth: Int) {
        when (value) {
            null, JsonNull -> out.append("null")
            is JsonPrimitive -> when {
                value.isString -> string(value.content)
                value.content.any { it in ".eE" } && value.content.toDoubleOrNull() != null ->
                    out.append(decimal(value.content.toDouble()))
                value.content == "-0" -> out.append('0')
                else -> out.append(value.content)
            }
            is Map<*, *> -> {
                val entries = if (sort) value.entries.sortedBy { it.key.toString() } else value.entries
                group('{', '}', entries, depth) { (key, item) ->
                    string(key?.toString() ?: "null")
                    out.append(if (compact) ":" else ": ")
                    write(item, depth + 1)
                }
            }
            is Iterable<*> -> group('[', ']', value, depth) { write(it, depth + 1) }
            is String -> string(value)
            is Double -> out.append(decimal(value))
            is Float -> out.append(decimal(value.toDouble()))
            is Number, is Boolean -> out.append(value)
            else -> error("Unsupported JSON value ${value.javaClass}")
        }
    }

    private fun <T> group(open: Char, close: Char, items: Iterable<T>, depth: Int, item: (T) -> Unit) {
        out.append(open)
        var first = true
        for (value in items) {
            if (!first) out.append(',')
            if (indent != null) newline(depth + 1) else if (!first && !compact) out.append(' ')
            item(value)
            first = false
        }
        if (!first && indent != null) newline(depth)
        out.append(close)
    }

    private fun newline(depth: Int) {
        out.append('\n')
        repeat(depth * indent!!) { out.append(' ') }
    }

    private fun string(value: String) {
        out.append('"')
        for (ch in value) {
            when (ch) {
                '"' -> out.append("\\\"")
                '\\' -> out.append("\\\\")
                '\b' -> out.append("\\b")
                '\u000c' -> out.append("\\f")
                '\n' -> out.append("\\n")
                '\r' -> out.append("\\r")
                '\t' -> out.append("\\t")
                else -> if (ch < ' ' || (ascii && ch > '~')) {
                    out.append("\\u").append(ch.code.toString(16).padStart(4, '0'))
                } else out.append(ch)
            }
        }
        out.append('"')
    }
}

internal fun decimal(value: Double): String {
    if (!value.isFinite()) return when {
        value.isNaN() -> "NaN"
        value < 0 -> "-Infinity"
        else -> "Infinity"
    }
    if (value == 0.0) return if (value.toRawBits() < 0) "-0.0" else "0.0"

    // The platform's shortest round-tripping decimal, with the reference writer's exponent cutoffs.
    var d = BigDecimal.valueOf(value).stripTrailingZeros()
    if (d.precision() >= 16 || kotlin.math.abs(value) < 1e-300) {
        val exact = BigDecimal(value)
        for (precision in 1..d.precision()) {
            val candidate = exact.round(MathContext(precision, RoundingMode.HALF_EVEN))
            if (candidate.toDouble() == value) {
                d = candidate.stripTrailingZeros()
                break
            }
        }
    }
    val exponent = d.precision() - d.scale() - 1
    if (exponent in -4..15) return d.toPlainString().let { if ('.' in it) it else "$it.0" }
    return d.movePointLeft(exponent).toPlainString() + fmt("e%+03d", exponent)
}

internal fun display(value: JsonElement?): String = when (value) {
    null, JsonNull -> "None"
    is JsonPrimitive -> when {
        value.isString -> value.content
        value.content == "true" -> "True"
        value.content == "false" -> "False"
        else -> json(value)
    }
    is JsonArray -> value.joinToString(", ", "[", "]") { repr(it) }
    is JsonObject -> value.entries.joinToString(", ", "{", "}") { "${repr(it.key)}: ${repr(it.value)}" }
}
internal fun repr(value: JsonElement?): String =
    if (value is JsonPrimitive && value.isString) repr(value.content) else display(value)
internal fun repr(value: String): String = buildString {
    val quote = if ('\'' in value && '"' !in value) '"' else '\''
    append(quote)
    value.codePoints().forEach { cp ->
        when (cp) {
            quote.code, '\\'.code -> append('\\').appendCodePoint(cp)
            9 -> append("\\t")
            10 -> append("\\n")
            13 -> append("\\r")
            else -> {
                val type = Character.getType(cp)
                if (cp != 32 && (type in 12..16 || type == 18 || type == 19 || !Character.isDefined(cp))) {
                    val (prefix, width) = when {
                        cp <= 0xff -> "x" to 2
                        cp <= 0xffff -> "u" to 4
                        else -> "U" to 8
                    }
                    append('\\').append(prefix).append(cp.toString(16).padStart(width, '0'))
                } else appendCodePoint(cp)
            }
        }
    }
    append(quote)
}
