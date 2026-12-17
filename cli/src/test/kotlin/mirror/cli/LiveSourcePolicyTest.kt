package mirror.cli

import java.nio.file.Path
import kotlin.io.path.*
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Run without demo checkouts. Each new app manifest expands the forbidden keys. */
class LiveSourcePolicyTest {
    private val root = Path("..").toRealPath()
    private val keys = (root / "apps").listDirectoryEntries("*.json").flatMap { path ->
        val config = path.readJson().obj
        check("kotlinPackagePrefixes" !in config.obj("live")) { "Per-module source renaming in $path" }
        val names = listOf(path.nameWithoutExtension, config.str("name"), config.str("title"))
        val packages = config.arr("packages").strings
        names + names.map { it.replace(Regex("[- ]"), "") } + packages + config.str("root").replace('/', '.')
    }.filter(String::isNotBlank).distinct().sortedByDescending(String::length)

    private val appKey = Regex(keys.joinToString("|", transform = Regex::escape), RegexOption.IGNORE_CASE)
    private val sourceFile = Regex("""[\w$-]+(?:\.wasm)?\.kt\b""")

    // Filenames used in code generation and in the separately pinned Wear library.
    private val generated = mapOf(
        "Live.kt" to setOf("Preview.kt", "ExpectResourceCollectors.kt", "ActualResourceCollectors.kt",
            "ComposeStrings.kt", "Registry.kt"),
        "NavigationHost.kt" to setOf("ModuleNavigationHost.kt"),
        "LiveLayoutLibraries.kt" to setOf("Scrollbar.wasm.kt"),
        "LiveProtoEnums.kt" to setOf("\$relative.kt"),
        "AndroidRes.kt" to setOf("R.kt", "R\$suffix.kt", "BuildConfig\$suffix.kt"),
    )
    private val wear = setOf("DatePicker", "TimePicker", "Dialog", "BasicCurvedText", "TimeText", "ColorScheme",
        "HierarchicalFocus", "Resources", "Haptics", "TouchExplorationStateProvider", "DynamicColorScheme",
        "ResponsiveTransformationSpec", "RotaryScrollable", "CompositionLocals", "AnimationSpecUtils", "Scaffold",
        "InteractiveComponentSize", "CurvedLayout").map { "$it.kt" }

    private fun violation(file: String, line: String): String? {
        // Normalize slash paths and escaped package names in regular expressions.
        val text = line.replace("\\", "").replace('/', '.').replace(Regex("""\bsealed\b"""), "")
        appKey.find(text)?.let { return it.value }
        return sourceFile.findAll(line).map { it.value }.firstOrNull { name ->
            name !in generated[file].orEmpty() && (file != "LiveWear.kt" || name !in wear)
        }
    }

    @Test fun liveBuildHasNoApplicationSelectors() {
        val files = (root / "cli/src/main").walk().filter { it.extension in setOf("kt", "java", "kts") } +
            listOf(root / "live/build.gradle.kts", root / "render/modules.gradle")
        val failures = mutableListOf<String>()
        for (file in files) {
            var dependencies = false
            file.readLines().forEachIndexed { index, line ->
                // A published library can share a package prefix with a demo. Only allow
                // literal import-to-dependency rows inside these two dependency tables.
                if (file.name == "Live.kt") {
                    if (line.trim() in setOf("private val optionalDeps = listOf(", "private val compatByPrefix = listOf("))
                        dependencies = true
                    if (line == "    )") dependencies = false
                    if (dependencies && dependencyRow.matches(line.trim())) return@forEachIndexed
                }
                violation(file.name, line)?.let { failures += "${file.name}:${index + 1} selects $it" }
            }
        }
        assertEquals(emptyList(), failures, "Supply the missing platform API or report the preview unsupported")
    }

    @Test fun catchesSelectorsOutsideTheOriginalAdapters() {
        for (source in listOf("path.endsWith(\"/screens/SomeScreen.kt\")", "package io.element.android.foo",
            "demo/compose-samples/Jetchat", "org\\.wikipedia\\.ui", "if (app.name == \"home-assistant\")", "LiveBitwarden.adapt(it)")) {
            assertTrue(violation("Unrelated.kt", source) != null, source)
        }
    }

    private val dependencyRow = Regex(""""[\w.]+" to (?:"[\w-]+"|listOf\("[\w.:-]+"\)),""")
}
