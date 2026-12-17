package mirror.cli

internal object LivePlatformTypes {
    private const val kotlinRandom = "kotlin.random.Random"
    private const val previewRandom = "mirror.live.PreviewRandom"
    private val randomImport = Regex("""(?m)^\h*import\h+kotlin\.random\.(Random(\.Default)?|\*)(?:\h+as\h+(\w+))?\h*(?=;|$)""")
    private val density = Regex("""(?<![\w.])androidx\.compose\.ui\.unit\.Density\b""")
    private val unitStar = Regex("""(?m)^\h*import\h+androidx\.compose\.ui\.unit\.\*\h*;?""")
    private const val androidDensity = "mirror.compat.compose.Density"
    private const val bitmapConfig = "android.graphics.BitmapConfig"
    private val bitmapImport = Regex("""(?m)^\h*import\h+android\.graphics\.(Bitmap|\*)(?:\h+as\h+(\w+))?\h*(?=;|$)""")
    private val configImport = Regex("""(?m)^\h*import\h+android\.graphics\.Bitmap\.Config\h*(?=;|$)""")
    private const val frameworkPaint = "mirror.compat.FrameworkPaint"
    private val graphicsImport = Regex("""(?m)^\h*import\h+androidx\.compose\.ui\.graphics\.(Paint|NativePaint|\*)(?:\h+as\h+\w+)?\h*(?=;|$)""")
    private val nativePaintType = Regex("""(?<![\w.])androidx\.compose\.ui\.graphics\.NativePaint\b""")
    private val nativePaintImport = Regex("""(?m)^\h*import\h+androidx\.compose\.ui\.graphics\.NativePaint\h*(?=;|$)""")
    private val nativePaintBinding = Regex("""(?m)^\h*import\h+(?:(?:\w+\.)*NativePaint|[\w.]+\h+as\h+NativePaint)\h*(?=;|$)""")
    private val composePaintType = Regex("""(?<![\w.])androidx\.compose\.ui\.graphics\.Paint\b""")
    private val frameworkPaintCall = Regex("""(?<![\w`])(?:\bfun\s+(?:[\w.]+\.)?)?(asFrameworkPaint)(?=\s*\(\s*\))""")
    private val jvmCharsets = Regex("""(?<![\w.])kotlin\.text\.Charsets\b""")

    fun adapt(source: String): String {
        val random = if ("Random" in source || "kotlin.random.*" in source) adaptRandom(source) else source
        val density = if ("Density" in random) adaptDensity(random) else random
        val bitmap = if ("Config" in density) adaptBitmapConfig(density) else density
        val paint = if ("NativePaint" in bitmap || "asFrameworkPaint" in bitmap) adaptPaint(bitmap) else bitmap
        if ("kotlin.text.Charsets" !in paint) return paint
        val result = StringBuilder(paint)
        val code = KotlinScan.codeMask(paint, includeTemplates = true)
        for (match in jvmCharsets.findAll(code).toList().asReversed()) {
            result.replace(match.range.first, match.range.last + 1, "mirror.compat.Charsets")
        }
        return result.toString()
    }

    private fun adaptPaint(source: String): String {
        val code = KotlinScan.codeMask(source, includeTemplates = true)
        val imports = graphicsImport.findAll(code).toList()
        val edits = mutableListOf<Pair<IntRange, String>>()
        if (imports.isNotEmpty() || composePaintType.containsMatchIn(code)) {
            for (match in frameworkPaintCall.findAll(code)) {
                val name = checkNotNull(match.groups[1])
                if (match.range == name.range) edits += name.range to "asAndroidFrameworkPaint"
            }
        }
        val bareImports = nativePaintImport.findAll(code).map { it.range }.toList()
        for (match in nativePaintType.findAll(code)) {
            val alias = if (bareImports.any { match.range.first in it }) " as NativePaint" else ""
            edits += match.range to (frameworkPaint + alias)
        }
        if (Regex("""(?<![\w.])NativePaint\b""").containsMatchIn(code) && !nativePaintBinding.containsMatchIn(code)) {
            imports.firstOrNull { it.groupValues[1] == "*" }?.let {
                val end = it.range.last + 1
                edits += (end until end) to "; import $frameworkPaint as NativePaint"
            }
        }
        val result = StringBuilder(source)
        for ((range, replacement) in edits.sortedByDescending { it.first.first }) {
            result.replace(range.first, range.last + 1, replacement)
        }
        return result.toString()
    }

    private fun adaptBitmapConfig(source: String): String {
        val code = KotlinScan.codeMask(source, includeTemplates = true)
        val owners = listOf("android.graphics.Bitmap") + bitmapImport.findAll(code).map {
            it.groupValues[2].ifEmpty { "Bitmap" }
        }.toList()
        val names = owners.distinct().joinToString("|", transform = Regex::escape)
        val config = Regex("""(?<![\w.])(?:$names)\s*\.\s*Config\b""")
        val bareImports = configImport.findAll(code).map { it.range }.toList()
        val result = StringBuilder(source)
        for (match in config.findAll(code).toList().asReversed()) {
            val alias = if (bareImports.any { match.range.first in it }) " as Config" else ""
            val padding = "\n".repeat(match.value.count { it == '\n' })
            result.replace(match.range.first, match.range.last + 1, bitmapConfig + alias + padding)
        }
        return result.toString()
    }

    private fun adaptRandom(source: String): String {
        val code = KotlinScan.codeMask(source, includeTemplates = true)
        val imports = randomImport.findAll(code).toList()
        val names = imports.filter { it.groupValues[1] != "Random.Default" }.map {
            it.groupValues[3].ifEmpty { "Random" }
        }
        val owners = (listOf(kotlinRandom) + names).distinct().joinToString("|", transform = Regex::escape)
        val random = Regex("""(?<![\w.])(?:$owners)(?:\s*\.\s*Default\b|(?=\s*\.\s*next\w+\b))""")
        val edits = mutableListOf<Pair<IntRange, String>>()
        for (match in random.findAll(code)) {
            val lineStart = code.lastIndexOf('\n', match.range.first - 1) + 1
            if (code.substring(lineStart, match.range.first).trimStart().startsWith("import ")) continue
            val padding = "\n".repeat(match.value.count { it == '\n' })
            edits += match.range to (previewRandom + padding)
        }
        for (match in imports.filter { it.groupValues[2] == ".Default" }) {
            val alias = match.groupValues[3].ifEmpty { "Default" }
            edits += match.range to "import $previewRandom as $alias"
        }
        val result = StringBuilder(source)
        for ((range, replacement) in edits.sortedByDescending { it.first.first }) {
            result.replace(range.first, range.last + 1, replacement)
        }
        return result.toString()
    }

    private fun adaptDensity(source: String): String {
        val code = KotlinScan.codeMask(source, includeTemplates = true)
        val result = StringBuilder(source)
        val qualified = density.findAll(code).toList()
        for (match in qualified.asReversed()) {
            result.replace(match.range.first, match.range.last + 1, androidDensity)
        }
        if (qualified.none { match ->
                code.substring(code.lastIndexOf('\n', match.range.first - 1) + 1, match.range.first).trim() == "import"
            }) {
            unitStar.find(code)?.let {
                result.insert(it.range.last + 1, if (it.value.endsWith(";")) " import $androidDensity;" else "; import $androidDensity")
            }
        }
        return result.toString()
    }
}
