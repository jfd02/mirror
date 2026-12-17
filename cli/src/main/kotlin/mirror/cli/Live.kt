package mirror.cli

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.math.BigInteger
import java.nio.file.Files
import java.nio.file.Path
import java.util.zip.ZipFile
import kotlin.io.path.*
import kotlin.math.abs

internal object Live {
    private val LIVE = REPO / "live"
    private val SHIM_PREVIEW = LIVE / "third_party/runtime/compose-ui-tooling-preview/Preview.kt"
    private const val PREVIEW_PKG = "androidx.compose.ui.tooling.preview"
    private const val MULTIPLATFORM_PREVIEW_PKG = "org.jetbrains.compose.ui.tooling.preview"
    private val previewDefaults = linkedMapOf<String, Any>(
        "name" to "", "group" to "", "apiLevel" to -1, "widthDp" to -1, "heightDp" to -1,
        "locale" to "", "fontScale" to 1.0, "showSystemUi" to false, "showBackground" to false,
        "backgroundColor" to 0, "uiMode" to 0, "device" to "", "wallpaper" to -1,
    )
    private val previewFields = previewDefaults.keys.toList()
    private val multiplatformPreviewFields = listOf("name", "group", "widthDp", "heightDp", "locale", "showBackground", "backgroundColor")
    private val matchFields = listOf("name", "group", "widthDp", "heightDp", "locale", "fontScale", "showSystemUi",
        "showBackground", "backgroundColor", "uiMode", "device")

    // Libraries are included only when their imports appear in the app's sources.
    private val optionalDeps = listOf(
        "androidx.compose.material.icons" to listOf("org.jetbrains.compose.material:material-icons-extended:1.7.3"),
        "androidx.compose.material." to listOf("org.jetbrains.compose.material:material:1.13.0"),
        "androidx.compose.material3.adaptive.navigationsuite" to listOf("org.jetbrains.compose.material3:material3-adaptive-navigation-suite:1.13.0"),
        "androidx.compose.material3.windowsizeclass" to listOf("org.jetbrains.compose.material3:material3-window-size-class:1.13.0"),
        "androidx.compose.material3.adaptive.layout" to listOf("org.jetbrains.compose.material3.adaptive:adaptive-layout:1.3.0"),
        "androidx.compose.material3.adaptive.navigation" to listOf("org.jetbrains.compose.material3.adaptive:adaptive-navigation:1.3.0"),
        "androidx.compose.material3.adaptive" to listOf("org.jetbrains.compose.material3.adaptive:adaptive:1.3.0"),
        "androidx.navigation3" to listOf("org.jetbrains.androidx.navigation3:navigation3-ui:1.2.0"),
        "androidx.navigationevent" to listOf("org.jetbrains.androidx.navigationevent:navigationevent-compose:1.1.0"),
        "androidx.window" to listOf("androidx.window:window-core:1.5.1"),
        "androidx.navigation" to listOf("org.jetbrains.androidx.navigation:navigation-compose:2.10.0"),
        "androidx.room." to listOf("androidx.room:room-common:2.8.4"),
        "androidx.room3." to listOf("androidx.room3:room3-common:3.0.3"),
        "androidx.graphics.shapes" to listOf("androidx.graphics:graphics-shapes:1.1.0"),
        "androidx.lifecycle" to listOf("org.jetbrains.androidx.lifecycle:lifecycle-viewmodel-compose:2.11.0",
            "org.jetbrains.androidx.lifecycle:lifecycle-runtime-compose:2.11.0"),
        "kotlinx.collections.immutable" to listOf("org.jetbrains.kotlinx:kotlinx-collections-immutable:0.4.0"),
        "arrow.core." to listOf("io.arrow-kt:arrow-core:2.2.3"),
        "androidx.datastore.core." to listOf("androidx.datastore:datastore-core:1.3.0",
            "androidx.datastore:datastore-core-okio:1.3.0"),
        "androidx.datastore.preferences.core." to listOf("androidx.datastore:datastore-preferences-core:1.3.0"),
        "kotlinx.datetime" to listOf("org.jetbrains.kotlinx:kotlinx-datetime:0.7.1"),
        "java.time" to listOf("org.jetbrains.kotlinx:kotlinx-datetime:0.7.1"),
        "com.kizitonwose.calendar." to listOf("org.jetbrains.kotlinx:kotlinx-datetime:0.7.1"),
        "com.bitwarden.vault.PasswordHistoryView" to listOf("org.jetbrains.kotlinx:kotlinx-datetime:0.7.1"),
        "android.text.format.DateFormat" to listOf("org.jetbrains.kotlinx:kotlinx-datetime:0.7.1"),
        "java.security.cert." to listOf("at.asitplus.signum:indispensable:3.26.0"),
        "okio." to listOf("com.squareup.okio:okio:3.18.2"),
        "com.materialkolor." to listOf("com.materialkolor:material-kolor:5.0.1"),
        "com.google.android.material.color." to listOf("com.materialkolor:material-color-utilities:5.0.1"),
        "coil3.svg." to listOf("io.coil-kt.coil3:coil-svg:3.7.0"),
        "coil3.network.ktor3." to listOf("io.coil-kt.coil3:coil-network-ktor3:3.7.0", "io.ktor:ktor-client-js:3.6.2"),
        "coil3.network.okhttp." to listOf("io.coil-kt.coil3:coil-network-ktor3:3.7.0", "io.ktor:ktor-client-js:3.6.2"),
        "com.fleeksoft.ksoup." to listOf("com.fleeksoft.ksoup:ksoup-kotlinx:0.2.6"),
        "kotlinx.io.okio." to listOf("org.jetbrains.kotlinx:kotlinx-io-okio:0.9.3"),
        "com.russhwolf.settings." to listOf("com.russhwolf:multiplatform-settings:1.3.0"),
        "com.skydoves.landscapist.zoomable." to listOf("com.github.skydoves:landscapist-zoomable:2.13.2",
            "com.github.skydoves:landscapist-coil3:2.13.2"),
        "com.skydoves.landscapist" to listOf("com.github.skydoves:landscapist-coil3:2.9.8"),
        "com.eygraber.uri." to listOf("com.eygraber:uri-kmp:0.0.21"),
        "io.github.timoptr.mdiicons." to listOf("io.github.timoptr:mdi-icons:0.2.0"),
        "com.mikepenz.markdown" to listOf(
            "com.mikepenz:multiplatform-markdown-renderer-m3:0.46.0",
            "com.mikepenz:multiplatform-markdown-renderer-coil3:0.46.0",
            "com.mikepenz:multiplatform-markdown-renderer-code:0.46.0",
        ),
        "io.github.alexzhirkevich.qrose" to listOf("io.github.alexzhirkevich:qrose:1.3.1"),
        "io.ktor.http." to listOf("io.ktor:ktor-http:3.6.2"),
        "sh.calvin.reorderable." to listOf("sh.calvin.reorderable:reorderable:3.1.0"),
        "org.koin." to listOf("io.insert-koin:koin-compose-viewmodel:4.2.2"),
        "org.kodein.di." to listOf("org.kodein.di:kodein-di:7.33.0"),
        "my.nanihadesuka.compose." to listOf("com.github.nanihadesuka.LazyColumnScrollbar:lazycolumnscrollbar:3.0.0"),
        "com.aallam.openai." to listOf("com.aallam.openai:openai-client:4.2.0"),
        "com.mikepenz.aboutlibraries" to listOf("com.mikepenz:aboutlibraries-compose-m3:12.1.1"),
        "dev.chrisbanes.haze." to listOf("dev.chrisbanes.haze:haze:1.6.9"),
        "io.github.takahirom.rin." to listOf("io.github.takahirom.rin:rin:0.3.0"),
        "io.github.vinceglb.filekit.coil." to listOf("io.github.vinceglb:filekit-coil:0.10.0"),
        "io.github.vinceglb.filekit." to listOf("io.github.vinceglb:filekit-dialogs-compose:0.10.0"),
        "qrcode." to listOf("io.github.g0dkar:qrcode-kotlin:4.5.0"),
        "com.airbnb.lottie." to listOf("io.github.alexzhirkevich:compottie-lite:2.3.3"),
        "soil.form." to listOf("com.soil-kt.soil:form:1.0.0-alpha12"),
        "soil.plant.compose.reacty." to listOf("com.soil-kt.soil:reacty:1.0.0-alpha12"),
        "soil.query." to listOf("com.soil-kt.soil:query-compose:1.0.0-alpha12"),
        "net.thunderbird.components.core.logging" to listOf("net.thunderbird.components.core.logging:core:0.1.0"),
        "net.thunderbird.components.core.outcome" to listOf("net.thunderbird.components.core:outcome:0.1.0"),
    )

    private val compatByPrefix = listOf(
        "dev.icerock.moko.resources." to "moko-resources",
        "androidx.navigation" to "navigation",
        "org.koin.androidx.compose" to "koin",
        "java.time" to "java-time",
        "java.time" to "time-zone",
        "com.kizitonwose.calendar." to "calendar",
        "com.kizitonwose.calendar." to "java-time",
        "com.kizitonwose.calendar." to "time-zone",
        "com.google.zxing." to "zxing",
        "com.journeyapps.barcodescanner" to "zxing",
        "com.airbnb.lottie." to "lottie",
        "nl.dionsegijn.konfetti." to "konfetti",
        "android.text.format.DateFormat" to "java-time",
        "android.icu.text." to "icu-format",
        "java.security.cert." to "x509",
        "androidx.graphics.shapes.toPath" to "graphics-shapes",
        "androidx.compose.animation.graphics." to "animation-graphics",
        "androidx.datastore.core." to "datastore",
        "androidx.wear.compose." to "wear",
        "com.google.android.material.color." to "material-colors",
        "dev.patrickgold.jetpref.material.ui." to "jetpref-material-ui",
        "com.vanniktech.blurhash." to "blurhash",
        "com.wifi.improv." to "improv-wifi",
        "okhttp3" to "okhttp-url",
        "org.apache.commons.text.similarity.LevenshteinDistance" to "commons-text",
        "im.vector.app.features.analytics." to "matrix-analytics",
        "com.bitwarden.generators." to "bitwarden-vault",
        "com.bitwarden.policies.PolicyType" to "bitwarden-vault",
        "com.bitwarden.send.SendType" to "bitwarden-vault",
        "com.bitwarden.vault.CipherType" to "bitwarden-vault",
        "com.bitwarden.vault.PasswordHistoryView" to "bitwarden-vault",
        "com.bitwarden.vault.PasswordHistoryView" to "java-time",
    )
    private const val COMPAT_IMPORT = "mirror.compat.*"
    private const val COMPOSE_BLUR = "androidx.compose.ui.draw.blur"
    private const val ANDROID_BLUR = "mirror.compat.blur"
    private val imageDecodeImports = setOf(
        "androidx.compose.ui.graphics.decodeToImageBitmap",
        "org.jetbrains.compose.resources.decodeToImageBitmap",
    )
    private val platformImports = mapOf(
        "androidx.compose.foundation.onFocusedBoundsChanged" to "mirror.compat.onFocusedBoundsChanged",
        "arrow.core.computations.option" to "arrow.core.raise.option",
        "kotlin.collections.sortedSetOf" to "mirror.compat.sortedSetOf",
        "kotlin.collections.toSortedSet" to "mirror.compat.toSortedSet",
        "kotlin.jvm.optionals.getOrDefault" to "mirror.compat.getOrDefault",
        "kotlinx.datetime.Clock" to "kotlin.time.Clock",
        "kotlinx.datetime.Instant" to "kotlin.time.Instant",
        "kotlin.time.toJavaInstant" to "mirror.compat.toJavaInstant",
        "kotlinx.datetime.toJavaInstant" to "mirror.compat.toJavaInstant",
        "kotlinx.datetime.toJavaLocalDate" to "mirror.compat.toJavaLocalDate",
        "kotlinx.datetime.toJavaLocalDateTime" to "mirror.compat.toJavaLocalDateTime",
        "kotlinx.datetime.toJavaLocalTime" to "mirror.compat.toJavaLocalTime",
        "kotlinx.datetime.toJavaZoneId" to "mirror.compat.toJavaZoneId",
        "kotlinx.datetime.toJavaYearMonth" to "mirror.compat.toJavaYearMonth",
        "kotlin.time.toKotlinDuration" to "mirror.compat.toKotlinDuration",
        "org.jetbrains.compose.resources.Font" to "mirror.compat.compose.Font",
    )
    // Coil's browser decoder produces a single bitmap, including for animated inputs.
    private val coilDecoders = setOf("coil3.decode.BitmapFactoryDecoder", "coil3.decode.StaticImageDecoder")
    private val factoryCreate = Regex("""(override\s+fun\s+<\s*(\w+)\s*:\s*ViewModel\s*>\s+create\s*\(\s*(\w+)\s*:\s*)Class<\s*\2\s*>(\s*\))""")
    private val compilerError = Regex("""^e: file://(.+?\.kt):(\d+):(\d+) (.*)$""")
    private val unresolvedReference = Regex("""Unresolved reference '(\w+)'""")
    private val jvmFileAnnotation = Regex("""^@(file:(?:kotlin\.jvm\.)?(?:JvmName|JvmMultifileClass|JvmSynthetic))\b""")
    private val platformThrows = Regex("""@(?:(?:kotlin\.)?(?:jvm\.)?)Throws\s*\(""")
    private val privateImeRequest = Regex(
        """\bval\s+(?<modified>\w+)\s*=\s*PlatformTextInputMethodRequest\s*\{\s*(?<attrs>\w+)\s*->\s*""" +
            """(?<request>\w+)\.createInputConnection\(\k<attrs>\)\s*\.also\s*\{\s*""" +
            """\k<attrs>\.imeOptions\s*=\s*\k<attrs>\.imeOptions\s+or\s+EditorInfo\.IME_FLAG_NO_PERSONALIZED_LEARNING\s*\}\s*\}\s*""" +
            """(?<session>\w+)\.startInputMethod\(\k<modified>\)""",
    )
    private val emojiPattern = Regex("""[\x{1F000}-\x{1FAFF}\u2600-\u27BF]|\\u[dD]83[cdeCDE]""")

    private class Workspace(app: App) {
        val localMaven = LocalMaven.gradleArgs(app)
        val dir = (app.out / "live").real()
        val src = dir / "src"
        val kotlin = src / "kotlin"
        val res = dir / "res"
        val build = dir / "build"
        val dist = dir / "dist"
        val pruneFile = dir / "prune.json"
        val depsFile = dir / "deps.txt"
        val optsFile = dir / "opt-ins.txt"
    }

    private class SourceFile(
        root: Path, path: Path, appRoot: Path = root,
        val module: String = "", val destination: String = path.name,
        val flattenCollector: Boolean = false,
        val androidAliases: Map<String, String> = emptyMap(),
        val previewSource: Boolean = false,
        val packagePrefix: String = "",
    ) {
        val rel = path.relativeTo(root).toString()
        val appRel = path.relativeTo(appRoot).toString()
        val text = path.readText().let(::adaptPrivateIme).let(::stripPlatformThrows)
            .let(::stripJvmInline).let(::adaptLimitedIo).let(::adaptConfigurationLocale).let {
                if (flattenCollector) it.replace(" actual val ", " val ") else it
            }.let(::adaptPathEffects).let(::adaptRoundedPathContours).let(LivePlatformTypes::adapt)
        val lineCount = text.count { it == '\n' } + 1
        val items = KotlinScan.items(text)
        val pkg = items.firstOrNull { it.kind == "package" }?.header.orEmpty().substringAfter(' ', "").trim().trimEnd(';')
        val generatedPackage get() = if (packagePrefix.isEmpty()) pkg else "$packagePrefix.$pkg"
        val imports = linkedMapOf<String, String>()
        val starImports = mutableListOf<String>()
        val jvmClass: String

        init {
            val import = Regex("""import\s+([\w`]+(?:\.[\w`]+)*)(\.\*)?(?:\s+as\s+(\w+))?""")
            for (item in items.filter { it.kind == "import" }) {
                val m = import.matchAt(item.header, 0) ?: continue
                val fq = m.groupValues[1].replace("`", "")
                if (m.groupValues[2].isNotEmpty()) starImports += fq
                else imports[m.groupValues[3].ifEmpty { fq.substringAfterLast('.') }] = fq
            }
            val jvm = items.firstOrNull { it.kind == "file-annotation" && "JvmName" in it.header }
            val jvmName = jvm?.let { Regex("""JvmName\("([^"]+)"\)""").find(it.header)?.groupValues?.get(1) }
                ?: (path.nameWithoutExtension + "Kt")
            jvmClass = qualify(jvmName)
        }

        fun qualify(name: String) = if (pkg.isEmpty()) name else "$pkg.$name"

        fun qualifyGenerated(name: String) = if (generatedPackage.isEmpty()) name else "$generatedPackage.$name"

        fun resolve(simple: String): String {
            if ('.' in simple) return simple
            imports[simple]?.let { return it }
            if (PREVIEW_PKG in starImports && simple.startsWith("Preview")) return "$PREVIEW_PKG.$simple"
            if (MULTIPLATFORM_PREVIEW_PKG in starImports && simple in setOf("Preview", "PreviewParameter")) {
                return "$MULTIPLATFORM_PREVIEW_PKG.$simple"
            }
            return qualify(simple)
        }
    }

    // Some image wrappers return a placeholder before calling Coil. Only switch the
    // image wrapper's inspection check, leaving the rest of the composition in preview mode.
    private fun adaptImagePreviews(file: SourceFile, lines: MutableList<String>) {
        if (file.imports.values.none { it.startsWith("coil.compose.") || it.startsWith("coil3.compose.") }) return
        if ("LocalInspectionMode" !in file.text && "LocalAsyncImagePreviewHandler" !in file.text) return
        val code = KotlinScan.codeMask(lines.joinToString("\n")).split('\n')
        fun replace(line: Int, pattern: Regex, replacement: String) {
            for (match in pattern.findAll(code[line]).toList().asReversed()) {
                lines[line] = lines[line].replaceRange(match.range, replacement)
            }
        }
        val imageCall = Regex("""\b(?:AsyncImage|SubcomposeAsyncImage|rememberAsyncImagePainter)\s*\(""")
        val inspection = Regex("""(?<![\w.])LocalInspectionMode\.current\b""")
        val handler = Regex("""\bLocalAsyncImagePreviewHandler\s+provides\b""")
        for (item in file.items.filter { it.kind == "decl" }) {
            val range = item.start - 1 until item.end
            val wrapper = range.any { imageCall.containsMatchIn(code[it]) }
            for (i in range) {
                if ("coil3.compose.LocalAsyncImagePreviewHandler" in file.imports.values) {
                    replace(i, handler, "LocalAsyncImagePreviewHandler providesImagePreview")
                }
                if (wrapper && file.imports.values.any { it.startsWith("coil.compose.") }) {
                    replace(i, inspection, "(LocalInspectionMode.current && !mirror.live.realImages)")
                }
            }
        }
    }

    private fun adaptPrivateIme(text: String): String {
        if ("IME_FLAG_NO_PERSONALIZED_LEARNING" !in text) return text
        var result = text
        for (match in privateImeRequest.findAll(KotlinScan.codeMask(text)).toList().asReversed()) {
            val session = match.groups["session"]!!.value
            val request = match.groups["request"]!!.value
            val padding = "\n".repeat(match.value.count { it == '\n' })
            result = result.replaceRange(match.range, "$session.startInputWithoutPersonalizedLearning($request)$padding")
        }
        return result
    }

    private fun adaptPathEffects(text: String): String {
        if ("cornerPathEffect" !in text) return text
        val code = KotlinScan.codeMask(text)
        val imported = Regex("""(?m)^\s*import androidx\.compose\.ui\.graphics\.PathEffect(?:\s+as\s+(\w+))?\s*$""")
            .find(code)?.groupValues?.get(1)?.ifEmpty { "PathEffect" }
        val owner = if (imported == null) "androidx.compose.ui.graphics.PathEffect" else imported
        // Stroke takes a nullable effect, so a null native handle can be represented directly there.
        val call = Regex("""[(,]\s*pathEffect\s*=\s*(${Regex.escape(owner)}\.cornerPathEffect)(?=\s*\()""")
        val result = StringBuilder(text)
        for (match in call.findAll(code).toList().asReversed()) {
            val factory = checkNotNull(match.groups[1]).range
            result.replace(factory.first, factory.last + 1, "mirror.compat.androidCornerPathEffect")
        }
        return result.toString()
    }

    private fun adaptRoundedPathContours(text: String): String {
        if ("addRoundRect" !in text) return text
        val code = KotlinScan.codeMask(text)
        val imported = Regex("""(?m)^\h*import\h+androidx\.compose\.ui\.graphics\.(?:Path|\*)(?:\h+as\h+(\w+))?\h*;?\h*$""")
            .find(code)?.groupValues?.get(1)?.ifEmpty { "Path" }
        val names = listOfNotNull("androidx.compose.ui.graphics.Path", imported).joinToString("|", transform = Regex::escape)
        val builder = Regex("""(?<![\w.])(?:$names)\s*\(\s*\)\s*\.\s*apply\s*\{""")
        val tokens = Regex("""[{}]|(?<![\w.])addRoundRect(?=\s*\()""")
        val calls = mutableSetOf<IntRange>()
        // An unqualified member at the top of a Path builder has the Compose Path receiver.
        for (scope in builder.findAll(code)) {
            var depth = 1
            for (token in tokens.findAll(code, scope.range.last + 1)) {
                when (token.value) {
                    "{" -> depth++
                    "}" -> if (--depth == 0) break
                    else -> if (depth == 1) calls += token.range
                }
            }
        }
        val result = StringBuilder(text)
        for (range in calls.sortedByDescending { it.first }) {
            result.replace(range.first, range.last + 1, "addAndroidRoundRect")
        }
        return result.toString()
    }

    private fun stripPlatformThrows(text: String): String {
        if ("Throws" !in text) return text
        val mask = KotlinScan.codeMask(text)
        val shadowed = Regex("""(?m)^import\s+(?!kotlin\.)(?:[\w.]+\.Throws\b|[\w.]+\s+as\s+Throws\b)|\bannotation class Throws\b""")
            .containsMatchIn(mask)
        val result = StringBuilder(text)
        for (annotation in platformThrows.findAll(mask)) {
            if (shadowed && annotation.value.startsWith("@Throws")) continue
            val end = KotlinScan.closingParen(mask, annotation.range.last)
            if (end == mask.length) continue
            for (i in annotation.range.first..end) {
                if (mask[i] != '\n') result.setCharAt(i, ' ')
            }
        }
        return result.toString()
    }

    private fun adaptConfigurationLocale(text: String): String {
        val access = "LocalConfiguration.current.locales[0]"
        if (access !in text) return text
        val result = StringBuilder(text)
        val matches = Regex(Regex.escape(access)).findAll(KotlinScan.codeMask(text)).toList()
        for (match in matches.asReversed()) {
            result.replace(match.range.first, match.range.last + 1, "LocalConfiguration.current.locale")
        }
        return result.toString()
    }

    private fun adaptLimitedIo(text: String): String {
        if ("limitedParallelism" !in text) return text
        val mask = KotlinScan.codeMask(text)
        val imports = Regex("""(?m)^import[ \t]+kotlinx\.coroutines\.Dispatchers(?:[ \t]+as[ \t]+(\w+))?[ \t]*$""")
        val names = imports.findAll(mask).map { it.groupValues[1].ifEmpty { "Dispatchers" } }.toMutableSet()
        if (Regex("""(?m)^import[ \t]+kotlinx\.coroutines\.\*[ \t]*$""").containsMatchIn(mask)) names += "Dispatchers"
        names += "kotlinx.coroutines.Dispatchers"
        val receiver = names.joinToString("|", transform = Regex::escape)
        val limitedIo = Regex("""(?<![\w.])(?:$receiver)\s*\.\s*(IO)(?=\s*\.\s*limitedParallelism\s*\()""")
        val result = StringBuilder(text)
        // Plain IO keeps the existing synchronous preview semantics. A bounded dispatcher uses the browser event loop.
        for (match in limitedIo.findAll(mask).toList().asReversed()) {
            val io = checkNotNull(match.groups[1]).range
            result.replace(io.first, io.last + 1, "Default")
        }
        return result.toString()
    }

    private class Multipreviews(files: List<SourceFile>, val evaluator: KotlinScan.Evaluator) {
        private val definitions = linkedMapOf<String, Pair<SourceFile, List<Pair<String, String?>>>>()
        private val cache = mutableMapOf<String, List<Map<String, Any>>>()

        init {
            for (file in listOf(SourceFile(SHIM_PREVIEW.parent, SHIM_PREVIEW)) + files) for (item in file.items) {
                if (item.kind == "decl" && item.keyword == "class" && Regex("""\bannotation\s+class\b""").containsMatchIn(item.header)) {
                    definitions["${file.pkg}.${item.name}"] = file to item.annotations
                }
            }
        }

        fun configs(file: SourceFile, annotations: List<Pair<String, String?>>, depth: Int = 0): List<Map<String, Any>> =
            annotations.flatMap { (name, args) ->
                when (val fq = file.resolve(name)) {
                    "$PREVIEW_PKG.Preview" -> listOf(previewConfig(args, evaluator, previewFields))
                    "$MULTIPLATFORM_PREVIEW_PKG.Preview" -> listOf(previewConfig(args, evaluator, multiplatformPreviewFields))
                    else -> expand(fq, depth)
                }
            }

        private fun expand(fq: String, depth: Int): List<Map<String, Any>> {
            cache[fq]?.let { return it }
            val (file, annotations) = definitions[fq] ?: return emptyList()
            if (depth > 6) return emptyList()
            return configs(file, annotations, depth + 1).also { cache[fq] = it }
        }
    }

    private fun previewConfig(args: String?, evaluator: KotlinScan.Evaluator, fields: List<String>): Map<String, Any> {
        val cfg = previewDefaults.toMutableMap()
        for ((i, pair) in KotlinScan.splitArgs(args).withIndex()) {
            val (name, expression) = pair
            val key = name ?: fields.getOrNull(i) ?: continue
            cfg[key] = try { evaluator.eval(expression) }
            catch (_: IllegalArgumentException) { "?$expression" }
            catch (_: IndexOutOfBoundsException) { "?$expression" }
        }
        cfg["fontScale"] = KotlinScan.number(cfg["fontScale"])
        return cfg
    }

    private fun constants(files: List<SourceFile>): Map<String, Any> {
        val table = linkedMapOf<String, Any>()
        // Configuration constants can appear in integer preview arguments even without a render index.
        for ((name, value) in mapOf(
            "ORIENTATION_UNDEFINED" to 0, "ORIENTATION_PORTRAIT" to 1,
            "ORIENTATION_LANDSCAPE" to 2, "ORIENTATION_SQUARE" to 3,
        )) {
            table[name] = value.toBigInteger()
            table["Configuration.$name"] = value.toBigInteger()
        }
        val shim = SHIM_PREVIEW.readText()
        for (obj in listOf("AndroidUiModes", "Wallpapers", "Devices")) {
            val body = shim.substringAfter("object $obj {").substringBefore("\n}")
            for (match in Regex("""const val (\w+) = (".*?"|-?\d+)""").findAll(body)) {
                val (name, raw) = match.destructured
                val value = if (raw.startsWith('"')) Json.parseToJsonElement(raw).str else raw.toBigInteger()
                table["$obj.$name"] = value
                if (obj == "AndroidUiModes") {
                    table[name] = value
                    table["Configuration.$name"] = value
                }
            }
        }
        files.firstOrNull { it.pkg == "androidx.wear.tooling.preview.devices" }?.let { file ->
            for (match in Regex("""const val (\w+) = "(.*?)"""").findAll(file.text)) {
                table["WearDevices.${match.groupValues[1]}"] = match.groupValues[2]
            }
        }
        val declaration = Regex("""(?:\w+\s+)*const\s+val\s+(\w+)\s*(?::\s*\w+\s*)?=\s*(.+)$""")
        val evaluator = KotlinScan.Evaluator(table)
        for (f in files) for (item in f.items) {
            val match = declaration.matchAt(item.header, 0)
            if (match != null && item.kind == "decl") {
                val (name, expr) = match.destructured
                try { table.putIfAbsent(name, evaluator.eval(expr)) }
                catch (_: IllegalArgumentException) {}
                catch (_: IndexOutOfBoundsException) {}
            }
        }
        return table
    }

    // fnmatch-style patterns also match directory separators.
    private fun glob(pattern: String): Regex = Regex(buildString {
        var i = 0
        while (i < pattern.length) {
            when (val ch = pattern[i++]) {
                '*' -> append(".*")
                '?' -> append('.')
                '[' -> {
                    val contentStart = i + if (pattern.getOrNull(i) == '!') 1 else 0
                    val firstEnd = contentStart + if (pattern.getOrNull(contentStart) == ']') 1 else 0
                    val end = pattern.indexOf(']', firstEnd)
                    if (end < 0) append("\\[") else {
                        val content = pattern.substring(contentStart, end)
                        append('[')
                        if (contentStart > i) append('^')
                        for ((index, item) in content.withIndex()) {
                            if (item in "\\[]&" || index == 0 && item == '^') append('\\')
                            append(item)
                        }
                        append(']')
                        i = end + 1
                    }
                }
                else -> append(Regex.escape(ch.toString()))
            }
        }
    }, RegexOption.DOT_MATCHES_ALL)

    private fun collect(app: App, graph: LiveModules): List<SourceFile> {
        val inc = app.live.arr("include").strings.ifEmpty { listOf("**") }.map(::glob)
        val exc = app.live.arr("exclude").strings.map(::glob)
        // Independent Android targets can own the same namespace. The Wasm compilation
        // flattens the module graph, so give each further owner its own Kotlin namespace.
        val owners = mutableSetOf<String>()
        val seen = mutableSetOf<Path>()
        // Common sources of a library the app resolves as a binary without a Wasm variant, relative to the app root.
        val libraries = app.live.arr("sources").strings.mapIndexed { index, source ->
            val root = app.root.resolve(source).normalize()
            if (!root.isDirectory()) fail("live.sources: no such directory $root")
            root.walk().sorted().mapNotNull { path ->
                val rel = path.relativeTo(root).toString()
                if (!path.isRegularFile() || path.extension != "kt" || inc.none { it.matches(rel) } ||
                    exc.any { it.matches(rel) } || !seen.add(path.real())) return@mapNotNull null
                SourceFile(root, path, app.root, destination = "lib/$index/$rel")
            }.toList()
        }.flatten()
        return libraries + graph.modules.flatMapIndexed { moduleIndex, module ->
            val prefix = if (module.path in graph.sharedNamespaces && !owners.add(module.namespace))
                "mirror.module$moduleIndex" else ""
            val aliases = graph.sharedNamespaces[module.path]?.let { index ->
                (listOf("R") + listOf("BuildConfig").filter { module.buildConfig.isNotEmpty() })
                    .associate { name -> "${module.namespace}.$name" to "${module.namespace}.${name}_$index" }
            }.orEmpty()
            val generated = module.buildDirectory / "generated/compose/resourceGenerator/kotlin"
            val roots = (module.sources + generated.children().filter { dir ->
                dir.name == "commonResClass" || dir.name.endsWith("ResourceAccessors") ||
                    dir.name == "androidMainResourceCollectors" || dir.name == "${module.variant}MainResourceCollectors"
            }).distinct()
            roots.flatMapIndexed { rootIndex, root ->
                root.walk().sorted().mapNotNull { path ->
                    val rel = path.relativeTo(root).toString()
                    if (!path.isRegularFile() || path.extension != "kt" || (path.startsWith(generated) && path.name == "ExpectResourceCollectors.kt") ||
                        inc.none { it.matches(rel) } || exc.any { it.matches(rel) } || !seen.add(path.real())) return@mapNotNull null
                    SourceFile(root, path, app.root, module.path, "app/$moduleIndex/$rootIndex/$rel",
                        path.startsWith(generated) && path.name == "ActualResourceCollectors.kt", aliases,
                        root in module.previewSources, prefix)
                }
            }
        }
    }

    private const val pruneSchema = 3

    private class Prunes(val files: MutableMap<String, MutableMap<String, Any>> = linkedMapOf(), var rounds: Int = 0,
                         val inputs: Map<String, Changes.Code> = emptyMap(), val support: String = "") {
        fun write(ws: Workspace, current: Map<String, Changes.Code>, supportHash: String) = Board.publish(ws.pruneFile,
            mapOf("schema" to pruneSchema, "files" to files, "rounds" to rounds,
                "inputs" to current.mapValues { it.value.json() }, "support" to supportHash))

        fun retry(path: String, declarations: List<Changes.Declaration>): Boolean {
            val prior = files[path] ?: return false
            if ("whole" in prior || declarations.any { it.key.isEmpty() }) return files.remove(path) != null
            val keys = declarations.mapTo(hashSetOf()) { it.key }
            val keep = mapOf(
                "decls" to prior.section("decls").filterKeys { it !in keys },
                "members" to prior.section("members").filterKeys { it.substringBefore(KotlinMembers.separator) !in keys },
                "stubs" to prior.section("stubs").filterKeys { it.substringBefore(KotlinMembers.separator) !in keys },
                "throwingStubs" to prior.section("throwingStubs").filterKeys { it.substringBefore(KotlinMembers.separator) !in keys },
                "annotations" to prior.section("annotations").filterKeys { marker ->
                    val line = marker.substringBefore(":@").toInt()
                    declarations.none { line in it.lines }
                },
            )
            var removed = false
            for ((section, decisions) in keep) {
                if (decisions.size < prior.section(section).size) removed = true
                if (decisions.isEmpty()) prior.remove(section) else prior[section] = decisions.toMutableMap()
            }
            if (prior.isEmpty()) files.remove(path)
            return removed
        }
    }

    private fun loadPrunes(ws: Workspace): Prunes {
        if (!ws.pruneFile.exists()) return Prunes()
        val data = ws.pruneFile.readJson().obj
        // Older decisions may have removed declarations whose bodies can now be stubbed.
        if (data.int("schema") != pruneSchema) return Prunes()
        val files = data.obj("files").mapValues { (_, value) ->
            value.obj.mapValues { (_, entry) ->
                if (entry is JsonObject) entry.mapValues { it.value.str }.toMutableMap() else entry.str
            }.toMutableMap<String, Any>()
        }.toMutableMap()
        return Prunes(files, data.int("rounds"), Changes.code(data.obj("inputs")), data.str("support"))
    }

    @Suppress("UNCHECKED_CAST")
    private fun Map<String, Any>.section(key: String): Map<String, String> =
        this[key] as? Map<String, String> ?: emptyMap()

    private data class Preview(val file: SourceFile, val item: KotlinScan.Item, val cfgs: List<Map<String, Any>>) {
        val location get() = file.appRel to item.declLine
    }
    private data class Wrapper(val preview: Preview, val name: String, val provider: Provider?) {
        fun source() = buildString {
            append("@androidx.compose.runtime.Composable internal fun $name(")
            if (provider != null) append("index: Int")
            val target = "`${preview.item.name}`"
            // An explicit import can shadow a same-file function, as @Preview does for fun Preview().
            val call = if (preview.item.name in preview.file.imports) preview.file.qualifyGenerated(target) else target
            append(") { ")
            if (provider != null) {
                append("val parameter = androidx.compose.runtime.remember(index) { ${provider.type}().values.elementAt(index) }; ")
                append("$call(${provider.parameter} = parameter)")
            } else {
                append("$call()")
            }
            append(" }")
        }
    }
    private data class Registry(
        val path: Path,
        val owners: Map<Int, Preview>,
        val ids: List<String>,
        val standalone: List<Map<String, Any?>>,
        val wrappers: List<Wrapper>,
        val skipped: Map<Pair<String, String>, String>,
    )
    private data class Facts(val registry: Registry, val previews: Int, val members: Map<String, KotlinMembers.Scan>,
                             val stubbed: Map<String, Map<String, String>>, val previewLines: Map<String, Set<Int>>,
                             val placeholders: Map<String, Set<String>>, val preloadBitmaps: Boolean)

    // A surviving import alone doesn't justify fetching every image at startup.
    // Track references across files, after both declaration and member pruning.
    internal class BitmapUsage {
        private var factory = false
        private var resource = false
        val preload get() = factory && resource

        fun observe(source: String) {
            if (preload || ("BitmapFactory" !in source && "decodeResource" !in source && "openRawResource" !in source)) return
            val code = KotlinScan.codeMask(source, includeTemplates = true)
            factory = factory || "BitmapFactory" in code
            resource = resource || "decodeResource" in code || "openRawResource" in code
        }
    }

    private fun stubBodies(file: SourceFile, source: String, previewLines: Set<Int>): BodyStubs.Scan {
        val previews = file.items.filter { it.declLine in previewLines }
        return BodyStubs.scan(source, isPreview = { line -> previews.any { line in it.start..it.end } }) { line ->
            file.items.firstOrNull { it.kind == "decl" && line in it.start..it.end }?.key
        }
    }

    private val platformModifier = Regex("""\b(expect|actual)\s+""")
    private val actualModifier = Regex("""\bactual(?=\s+(?:public|private|internal|protected|override|inline|fun|class|interface|object|typealias|val|var|constructor)\b)""")
    private val primaryConstructor = Regex("""(?m)^(?:\w+[ \t]+)*class[ \t]+\w+(?:[ \t]+(?:actual|public|private|protected|internal|constructor))*\s*\(""")

    private data class PlatformDeclaration(val file: SourceFile, val item: KotlinScan.Item, val modifier: String)

    private fun stripJvmInline(text: String): String {
        val import = "import kotlin.jvm.JvmInline"
        if ("JvmInline" !in text) return text
        val mask = KotlinScan.codeMask(text)
        val result = StringBuilder(text)
        val annotations = if (Regex("""(?m)^${Regex.escape(import)}[ \t]*$""").containsMatchIn(mask)) {
            Regex("""@(?:kotlin\.jvm\.)?JvmInline\b""")
        } else Regex("""@kotlin\.jvm\.JvmInline\b""")
        for (match in annotations.findAll(mask).toList().asReversed()) {
            var end = match.range.last + 1
            while (text.getOrNull(end) == ' ' || text.getOrNull(end) == '\t') end++
            result.delete(match.range.first, end)
        }
        return result.toString()
    }

    private fun constructorRange(declaration: String): IntRange? {
        val mask = KotlinScan.codeMask(declaration)
        val start = primaryConstructor.find(mask)?.range?.last ?: return null
        val end = KotlinScan.closingParen(mask, start)
        return if (end < mask.length) start + 1 until end else null
    }

    private fun parameterName(parameter: String): String = parameter.substringBefore(':').trim().substringAfterLast(' ')

    private fun constructorDefaults(declaration: String): Map<String, String> {
        val range = constructorRange(declaration) ?: return emptyMap()
        return KotlinScan.parameters(declaration.substring(range)).mapNotNull { parameter ->
            if (!parameter.defaulted) return@mapNotNull null
            val value = parameter.text.substringAfter('=').trim()
            if ('\n' in value) null else parameterName(parameter.text) to value
        }.toMap()
    }

    private fun copyConstructorDefaults(declaration: String, defaults: Map<String, String>): String {
        if (defaults.isEmpty()) return declaration
        val range = constructorRange(declaration) ?: return declaration
        val parameters = declaration.substring(range)
        val result = StringBuilder()
        var offset = 0
        for (parameter in KotlinScan.parameters(parameters)) {
            val start = parameters.indexOf(parameter.text, offset)
            if (start < 0) return declaration
            val end = start + parameter.text.length
            result.append(parameters, offset, end)
            val value = defaults[parameterName(parameter.text)]
            if (!parameter.defaulted && value != null) result.append(" = ").append(value)
            offset = end
        }
        result.append(parameters, offset, parameters.length)
        return declaration.replaceRange(range, result.toString())
    }

    private fun platformPairs(files: List<SourceFile>): Map<Pair<String, String>, PlatformDeclaration> {
        val candidates = files.flatMap { file ->
            file.items.mapNotNull { item ->
                val modifier = platformModifier.find(KotlinScan.codeMask(item.header))?.groupValues?.get(1)
                if (item.kind == "decl" && item.name.isNotEmpty() && modifier != null) PlatformDeclaration(file, item, modifier) else null
            }
        }.groupBy { (file, item, _) -> listOf(file.module, file.pkg, item.receiver, item.name) }
        return buildMap {
            for (group in candidates.values.filter { it.size == 2 && it[0].modifier != it[1].modifier }) {
                val expected = group.first { it.modifier == "expect" }
                for ((file, item) in group) put(file.appRel to item.key, expected)
            }
        }
    }

    private fun inheritPlatformDefaults(
        source: StringBuilder, expected: PlatformDeclaration, actual: KotlinScan.Item,
    ): Map<String, String> {
        if (actual.keyword != "fun") return emptyMap()
        val parameterRange = funParameterRange(source.toString(), actual) ?: return emptyMap()
        val params = KotlinScan.parameters(source.substring(parameterRange.first, parameterRange.last + 1))
        val defaults = KotlinScan.parameters(funParams(expected.file, expected.item))
        if (params.size != defaults.size) return emptyMap()
        val imports = linkedMapOf<String, String>()
        for ((parameter, donor) in params.zip(defaults).asReversed()) {
            if (parameter.defaulted) continue
            val value = donor.defaultValue?.let(::inlinePlatformDefault) ?: continue
            source.insert(parameterRange.first + parameter.end, " = $value")
            for ((alias, fq) in expected.file.imports) {
                if (Regex("""\b${Regex.escape(alias)}\b""").containsMatchIn(KotlinScan.codeMask(value))) imports[alias] = fq
            }
        }
        return imports
    }

    // Keep the compiler's line numbers aligned with Android source. A lambda with a single-line
    // body can be folded without changing the body or introducing statement separators.
    private fun inlinePlatformDefault(value: String): String? {
        if ('\n' !in value) return value
        val lines = value.lines()
        if (lines.size != 3 || !lines[0].trimStart().startsWith('{') || !lines[0].trimEnd().endsWith("->") ||
            lines[2].trim() != "}" || "\"\"\"" in value || KotlinScan.hasLineComment(value)
        ) return null
        return lines.joinToString(" ", transform = String::trim)
    }

    private fun prepare(app: App, ws: Workspace, graph: LiveModules, files: List<SourceFile>,
                        multi: Multipreviews, prunes: Prunes, platformPairs: Map<Pair<String, String>, PlatformDeclaration>,
                        parcelizedTypes: Set<String>, companionImports: CompanionImports): Facts {
        val previews = files.flatMap { file ->
            val prune = prunes.files[file.appRel].orEmpty()
            if ("whole" in prune || !file.previewSource) emptyList() else file.items.mapNotNull { item ->
                if (item.kind != "decl" || item.keyword != "fun" || item.key in prune.section("decls")) return@mapNotNull null
                val annotations = item.annotations.filterNot { file.resolve(it.first).startsWith("androidx.glance.") }
                multi.configs(file, annotations).takeIf { it.isNotEmpty() }?.let { Preview(file, item, it) }
            }
        }.associateBy { it.location }
        val registry = writeRegistry(app, ws, previews.values.toList(), files, prunes,
            (ws.kotlin / "_compat/lottie").isDirectory() ||
                graph.modules.any { it.buildConfigByRoot.values.distinct().size > 1 })
        writeComposeStrings(ws, files, prunes)
        val wrappers = registry.wrappers.groupBy { it.preview.file.appRel }
        val members = mutableMapOf<String, KotlinMembers.Scan>()
        val stubbed = mutableMapOf<String, Map<String, String>>()
        val placeholderBodies = mutableMapOf<String, Set<String>>()
        val previewLines = previews.values.groupBy { it.file.appRel }.mapValues { (_, entries) ->
            entries.mapTo(mutableSetOf()) { it.item.declLine }
        }
        val bitmaps = BitmapUsage()
        val renamedSymbols = files.filter { it.packagePrefix.isNotEmpty() }.groupBy { it.module }.mapValues { (_, sources) ->
            sources.flatMap { file ->
                file.items.filter { it.kind == "decl" && it.name.isNotEmpty() }.map { declaration ->
                    file.qualify(declaration.name) to file.qualifyGenerated(declaration.name)
                }
            }.toMap()
        }
        for (file in files) {
            val prune = prunes.files[file.appRel].orEmpty()
            val dest = ws.kotlin / file.destination
            if ("whole" in prune) {
                dest.deleteIfExists()
                continue
            }
            val lines = file.text.split('\n').toMutableList()
            val inheritedImports = linkedMapOf<String, String>()
            val aliases = file.androidAliases + renamedSymbols[file.module].orEmpty()
            if (aliases.isNotEmpty()) {
                val pattern = aliases.keys.joinToString("|", """\b(?:""", """)\b""", transform = Regex::escape).toRegex()
                for ((i, line) in KotlinScan.codeMask(file.text).split('\n').withIndex()) {
                    for (match in pattern.findAll(line).toList().asReversed()) {
                        val original = match.value
                        val replacement = aliases.getValue(original)
                        val alias = if (original in file.androidAliases && line.trim().trimEnd(';') == "import $original")
                            " as ${original.substringAfterLast('.')}" else ""
                        lines[i] = lines[i].replaceRange(match.range, replacement + alias)
                    }
                }
            }
            for (spot in prune.section("annotations").keys) {
                val i = spot.substringBefore(":@").toInt() - 1
                lines[i] = stripAnnotation(lines[i], spot.substringAfter(":@"))
            }
            if (file.imports.values.any { it.startsWith("androidx.lifecycle") }) for (i in lines.indices) {
                if ("Class<" in lines[i]) lines[i] = factoryCreate.replace(lines[i]) { m ->
                    "${m.groupValues[1]}kotlin.reflect.KClass<${m.groupValues[2]}>, extras: androidx.lifecycle.viewmodel.CreationExtras${m.groupValues[4]}"
                }
            }
            for (i in lines.indices) if (".platformLocale" in lines[i]) {
                lines[i] = Regex("""\.platformLocale\b""").replace(lines[i], ".javaLocale")
            }
            val composeLocale = file.imports.entries.firstOrNull { it.value == "androidx.compose.ui.text.intl.Locale" }?.key
            if (composeLocale != null) {
                val implicit = Regex("""(?<![\w.])platformLocale\b""")
                for (item in file.items.filter { it.receiver == composeLocale }) {
                    val code = KotlinScan.codeMask(lines.subList(item.start - 1, item.end).joinToString("\n")).split('\n')
                    for ((offset, line) in code.withIndex()) {
                        val index = item.start - 1 + offset
                        for (match in implicit.findAll(line).toList().asReversed()) {
                            lines[index] = lines[index].replaceRange(match.range, "javaLocale")
                        }
                    }
                }
            }
            if (file.imports.values.any { it.startsWith("androidx.compose.ui.input.key.") }) {
                for (i in lines.indices) if ("nativeKeyEvent.unicodeChar" in lines[i]) {
                    lines[i] = Regex("""\bnativeKeyEvent\.unicodeChar\b""").replace(lines[i], "androidUnicodeChar")
                }
            }
            adaptImagePreviews(file, lines)
            val coilRequestName = file.imports.entries.firstOrNull { it.value == "coil3.request.ImageRequest" }?.key
            if (coilRequestName != null) {
                val builder = Regex("""\b${Regex.escape(coilRequestName)}\s*\.\s*Builder\s*\(""")
                val source = lines.joinToString("\n")
                val rewritten = StringBuilder(source)
                // Keep the source lines even when the receiver and Builder are on different lines.
                for (match in builder.findAll(KotlinScan.codeMask(source)).toList().asReversed()) {
                    val padding = "\n".repeat(match.value.count { it == '\n' })
                    rewritten.replace(match.range.first, match.range.last + 1, "mirror.compat.coilImageRequestBuilder($padding")
                }
                lines.clear()
                lines.addAll(rewritten.toString().split('\n'))
            }
            for (item in file.items) {
                val i = item.start - 1
                when (item.kind) {
                    "package" -> {
                        val line = item.declLine - 1
                        if (file.packagePrefix.isNotEmpty()) {
                            lines[line] = lines[line].replaceFirst(file.pkg, file.generatedPackage)
                        }
                        lines[line] = lines[line].trimEnd().trimEnd(';') + "; import $COMPAT_IMPORT"
                        // Kotlin/JVM imports java.lang by default. Wasm needs the shim explicitly.
                        if ("Character" !in file.imports && "Character." in file.text && file.items.none { it.name == "Character" } &&
                            Regex("""(?<![\w.])Character\.""").containsMatchIn(KotlinScan.codeMask(file.text))) {
                            lines[line] += "; import java.lang.Character"
                        }
                        for ((original, replacement) in file.androidAliases) {
                            val simple = original.substringAfterLast('.')
                            val namespace = original.substringBeforeLast('.')
                            if ((file.pkg == namespace || namespace in file.starImports) && simple !in file.imports) {
                                lines[line] += "; import $replacement as $simple"
                            }
                        }
                    }
                    "file-annotation" -> jvmFileAnnotation.find(item.header)?.let { match ->
                        lines[i] = stripAnnotation(lines[i], match.groupValues[1])
                    }
                    "decl" -> {
                        val expected = platformPairs[file.appRel to item.key]
                        if (item.key in prune.section("decls") || expected?.file == file) {
                            for (j in i until item.end) lines[j] = ""
                        } else if (expected != null) {
                            val declaration = StringBuilder(lines.subList(i, item.end).joinToString("\n"))
                            for (match in actualModifier.findAll(KotlinScan.codeMask(declaration.toString())).toList().asReversed()) {
                                declaration.replace(match.range.first, match.range.last + 1, " ".repeat(match.value.length))
                            }
                            if (item.keyword == "class") {
                                val defaults = constructorDefaults(body(expected.file, expected.item))
                                val updated = copyConstructorDefaults(declaration.toString(), defaults)
                                declaration.clear().append(updated)
                            }
                            inheritedImports += inheritPlatformDefaults(declaration, expected, item)
                            for ((offset, line) in declaration.toString().split('\n').withIndex()) lines[i + offset] = line
                        }
                    }
                    "import" -> when {
                        item.header in prune.section("imports") -> lines[i] = ""
                        item.header.substringBefore(" as ").trim() == "import $COMPOSE_BLUR" ->
                            lines[i] = lines[i].replaceFirst(COMPOSE_BLUR, ANDROID_BLUR)
                        item.header == "import androidx.compose.ui.draw.*" &&
                            "blur" !in file.imports && COMPOSE_BLUR !in file.imports.values ->
                            lines[i] = lines[i].trimEnd().trimEnd(';') + "; import $ANDROID_BLUR"
                        else -> {
                            val imported = item.header.removePrefix("import ").substringBefore(" as ").trim().trimEnd(';')
                            platformImports[imported]?.let { lines[i] = lines[i].replace(imported, it) }
                            if (imported in imageDecodeImports) {
                                lines[i] = lines[i].replace(imported, "mirror.compat.decodeToImageBitmap")
                            }
                            if (imported == "androidx.compose.material3.ExposedDropdownMenuBox" &&
                                "ExposedDropdownMenu" !in file.imports && "androidx.compose.material3" !in file.starImports
                            ) {
                                // Material3 moved this member to a top-level extension on the same scope.
                                lines[i] = lines[i].trimEnd().trimEnd(';') + "; import androidx.compose.material3.ExposedDropdownMenu"
                            }
                            if (imported in coilDecoders) {
                                val name = item.header.substringAfter(" as ", imported.substringAfterLast('.')).trim().trimEnd(';')
                                lines[i] = "import coil3.decode.SkiaImageDecoder as $name"
                            }
                            lines[i] = companionImports.rewrite(lines[i])
                        }
                    }
                }
            }
            file.items.firstOrNull { it.kind == "package" }?.let { statement ->
                val imports = inheritedImports.filterKeys { it !in file.imports }
                for ((alias, fq) in imports) {
                    val suffix = if (alias == fq.substringAfterLast('.')) "" else " as $alias"
                    lines[statement.declLine - 1] += "; import $fq$suffix"
                }
            }
            for (wrapper in wrappers[file.appRel].orEmpty()) lines += wrapper.source()
            dest.parent.createDirectories()
            val unpruned = lines.joinToString("\n")
            val cuts = prune.section("members").keys
            val stubs = prune.section("stubs")
            val applied = linkedMapOf<String, String>()
            val placeholders = mutableSetOf<String>()
            val filePreviews = previewLines[file.appRel].orEmpty()
            val rewritten = if (stubs.isEmpty()) unpruned else
                stubBodies(file, unpruned, filePreviews).rewrite(stubs, applied, placeholders, prune.section("throwingStubs").keys)
            val text = if (cuts.isEmpty()) rewritten else {
                val scan = KotlinMembers.scan(rewritten)
                members[file.appRel] = scan
                val platformKeys = file.items.mapNotNull { item ->
                    item.key.takeIf { (file.appRel to it) in platformPairs }
                }.toSet()
                val cut = scan.blank(rewritten, cuts.filterNot { it.substringBefore(KotlinMembers.separator) in platformKeys }.toSet())
                if (applied.isNotEmpty()) applied.keys.retainAll(stubBodies(file, cut, filePreviews).bodies.map { it.key }.toSet())
                cut
            }
            if (applied.isNotEmpty()) stubbed[file.appRel] = applied
            placeholders.retainAll(applied.keys)
            if (placeholders.isNotEmpty()) placeholderBodies[file.appRel] = placeholders
            val parcelized = ParcelizeSource.expand(text, parcelizedTypes)
            bitmaps.observe(parcelized)
            if (!dest.exists() || dest.readText() != parcelized) dest.writeText(parcelized)
        }
        return Facts(registry, previews.size, members, stubbed, previewLines, placeholderBodies, bitmaps.preload)
    }

    private fun writeComposeStrings(ws: Workspace, files: List<SourceFile>, prunes: Prunes) {
        val collectors = files.filter { it.flattenCollector }.mapNotNull { file ->
            val removed = prunes.files[file.appRel].orEmpty()
            if ("whole" in removed) return@mapNotNull null
            val property = file.items.firstOrNull {
                it.name == "allStringResources" && it.key !in removed.section("decls")
            } ?: return@mapNotNull null
            // Compose allows each module to configure its resource class name.
            file.generatedPackage to property.receiver
        }.distinct().sortedBy { it.first }
        val path = ws.kotlin / "_generated/ComposeStrings.kt"
        val text = buildString {
            appendLine("package mirror.live.generated")
            appendLine("import org.jetbrains.compose.resources.StringResource")
            collectors.forEachIndexed { index, (pkg, receiver) ->
                appendLine("import $pkg.$receiver as Res$index")
                appendLine("import $pkg.allStringResources as strings$index")
            }
            appendLine("internal fun composeStrings(): List<StringResource> = buildList {")
            collectors.indices.forEach { index -> appendLine("    addAll(Res$index.strings$index.values)") }
            appendLine("}")
        }
        if (!path.exists() || path.readText() != text) path.writeText(text)
    }

    private fun prepareBuild(app: App, ws: Workspace, graph: LiveModules, files: List<SourceFile>,
                             libraryResources: Map<String, Path>) {
        val support = ws.dir / "support-sources"
        support.removeTree()
        val generated = support / "_generated"
        generated.createDirectories()
        val resRoots = graph.modules.flatMap { it.res }
        val emoji = files.any { emojiPattern.containsMatchIn(it.text) } || resRoots.any { root ->
            root.children().filter { it.name.startsWith("values") }.map { it / "strings.xml" }.any {
                it.isRegularFile() && emojiPattern.containsMatchIn(it.readText())
            }
        }
        AndroidRes.export(graph, generated, ws.res, fallbackFonts(emoji), libraryResources, app.previewTheme,
            app.previewThemeNight)
        val imports = files.flatMap { file -> file.imports.values + file.starImports.map { "$it.*" } }.toSet()
        LiveProtoEnums.copy(graph.modules, imports, generated)
        val deps = sortedSetOf<String>()
        val compat = sortedSetOf<String>()
        // The older Compose Multiplatform annotations are a separate API from Android previews.
        if (files.any { MULTIPLATFORM_PREVIEW_PKG in it.text }) {
            deps += "org.jetbrains.compose.components:components-ui-tooling-preview:1.13.0"
        }
        for (file in files) for (fq in file.imports.values + file.starImports) {
            optionalDeps.firstOrNull { fq.startsWith(it.first) }?.let { deps += it.second }
            compatByPrefix.filter { fq.startsWith(it.first) }.forEach { compat += it.second }
            if (fq == "kotlinx.datetime.TimeZone" || fq == "kotlinx.datetime") compat += "time-zone"
            if ((fq.startsWith("kotlinx.datetime.") || fq.startsWith("kotlin.time.")) &&
                platformImports[fq]?.startsWith("mirror.compat.") == true) {
                compat += "java-time"
                deps += "org.jetbrains.kotlinx:kotlinx-datetime:0.7.1"
            }
        }
        ws.depsFile.writeChanged(deps.joinToString("\n") + "\n")
        ws.optsFile.writeChanged(graph.modules.flatMap { it.optIns }.distinct().sorted().joinToString("\n"))
        if ("java-time" in compat) compat += "android-date-format"
        if ("wear" in compat) compat += "androidx-core"
        for (name in compat) {
            val library = LIVE / "third_party/optional" / name
            if (library.isDirectory()) library.copyTree(support / "_third_party" / name)
            else (LIVE / "compat" / name).copyTree(support / "_compat" / name)
        }
        val staged = support.walk().filter { it.isRegularFile() }.associateBy { it.relativeTo(support).toString() }
        val appSources = files.mapTo(mutableSetOf()) { it.destination }
        val keep = staged.keys + appSources + setOf("_generated/Registry.kt", "_generated/ComposeStrings.kt")
        for (file in ws.kotlin.walk().filter { it.isRegularFile() }) {
            if (file.relativeTo(ws.kotlin).toString() !in keep) file.deleteExisting()
        }
        for ((relative, file) in staged) {
            val target = ws.kotlin / relative
            if (!target.isRegularFile() || Files.mismatch(file, target) != -1L) {
                target.parent.createDirectories()
                file.copyFile(target)
            }
        }
        support.removeTree()
        val compose = ws.dir / "composeResources"
        compose.removeTree()
        for (module in graph.modules) {
            val generator = module.buildDirectory / "generated/compose/resourceGenerator"
            val sourceSets = module.sources.map { it.parent.name }.toSet() + module.variant
            val androidAssets = (module.buildDirectory / "generated/assets").children().filter { dir ->
                sourceSets.any { dir.name.equals("copy${it}ComposeResourcesToAndroidAssets", ignoreCase = true) }
            }
            val assets = (generator / "assembledResources").children() + androidAssets + module.assets
            for (root in assets.map { it / "composeResources" }) {
                copyComposeResources(root, compose)
            }
        }
    }

    private fun Path.writeChanged(text: String) {
        if (!isRegularFile() || readText() != text) writeText(text)
    }

    private fun copyComposeResources(from: Path, to: Path) {
        for (file in from.walk().filter { it.isRegularFile() }) {
            val dest = to.resolve(file.relativeTo(from))
            dest.parent.createDirectories()
            file.copyFile(dest)
        }
    }

    private fun stripAnnotation(line: String, name: String): String {
        val out = StringBuilder(line)
        for (match in Regex("""@${Regex.escape(name)}\b""").findAll(line).toList().asReversed()) {
            var end = match.range.last + 1
            if (line.getOrNull(end) == '(') {
                val close = KotlinScan.closingParen(line, end)
                if (close < line.length) end = close + 1
            }
            val start = match.range.first
            out.replace(start, end, " ".repeat(end - start))
        }
        return out.toString()
    }

    /**
     * Android's system fonts (Robolectric's, 166 MB) are extracted once into a cache shared by every checkout and
     * linked into the dist at system/fonts, where the page fetches them on demand. Static servers follow the link.
     */
    private fun linkSystemFonts(dist: Path) {
        if (!(dist / "system/font-files.txt").exists()) return
        val jar = robolectricJars().firstOrNull { it.name == "nativeruntime-dist-compat-1.0.20.jar" }
            ?: fail("Robolectric's font jar is missing from the Gradle caches: ${gradleHomes()}")
        val cache = mirrorCache / "system-fonts-1.0.20"
        val done = cache / ".complete"
        if (!done.exists()) {
            cache.createDirectories()
            cache.toFile().setWritable(true, true)
            ZipFile(jar.toFile()).use { zip ->
                for (item in zip.entries().asSequence().filter { !it.isDirectory && it.name.startsWith("fonts/") }) {
                    val target = cache / item.name.removePrefix("fonts/")
                    if (target.exists() && target.fileSize() == item.size) continue
                    val temp = createTempFile(cache, target.name)
                    zip.getInputStream(item).use { input -> temp.outputStream().use { input.copyTo(it) } }
                    temp.moveTo(target, overwrite = true)
                }
            }
            done.writeText("")
            // Read-only, so nothing that deletes through a dist's system/fonts link can empty the shared copy.
            cache.toFile().setWritable(false, false)
        }
        val link = dist / "system/fonts"
        if (link.isSymbolicLink() || link.exists()) link.removeTree()
        link.createSymbolicLinkPointingTo(cache)
    }

    /** Gradle homes that may hold Robolectric's runtime: GRADLE_USER_HOME when set, then ~/.gradle. */
    private fun gradleHomes(): List<Path> =
        listOfNotNull(System.getenv("GRADLE_USER_HOME")?.takeIf { it.isNotBlank() }?.let { Path(it) }, HOME / ".gradle").distinct()

    private fun robolectricJars(): List<Path> = gradleHomes()
        .map { it / "caches/modules-2/files-2.1/org.robolectric/nativeruntime-dist-compat" }
        .flatMap { base -> base.children().flatMap { it.children() }.flatMap { it.children() } }

    private fun fallbackFonts(emoji: Boolean): List<Path> {
        val jar = robolectricJars().filter { it.name.startsWith("nativeruntime-dist-compat-") && it.extension == "jar" }
            .maxOrNull() ?: return emptyList()
        val cache = OUT / "_fonts"
        val wanted = listOf("Roboto-Regular.ttf", "Roboto-Medium.ttf", "Roboto-Bold.ttf", "Roboto-Light.ttf", "Roboto-Italic.ttf") +
            if (emoji) listOf("NotoColorEmoji.ttf") else emptyList()
        if (wanted.any { !(cache / it).exists() }) {
            cache.createDirectories()
            ZipFile(jar.toFile()).use { zip ->
                for (name in wanted) {
                    val target = cache / name
                    if (target.exists()) continue
                    val item = zip.getEntry("fonts/$name") ?: continue
                    val temp = createTempFile(cache, name)
                    try {
                        zip.getInputStream(item).use { input -> temp.outputStream().use { input.copyTo(it) } }
                        temp.moveTo(target, overwrite = true)
                    } finally {
                        temp.deleteIfExists()
                    }
                }
            }
        }
        return wanted.map { cache / it }.filter { it.exists() }
    }

    private fun kotlinString(s: String) = "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"")
        .replace("$", "\\$").replace("\n", "\\n") + "\""

    private data class Variant(val id: String, val cfg: Map<String, Any>, val index: Int?)

    private fun navigationHost(files: List<SourceFile>, prunes: Prunes, module: String): NavigationHost {
        val host = NavigationHost()
        for (file in files) {
            if (file.module != module) continue
            val prune = prunes.files[file.appRel].orEmpty()
            if ("whole" !in prune) host.scan(file.text, file.generatedPackage, file.items, prune.section("decls").keys)
        }
        return host
    }

    private fun writeRegistry(app: App, ws: Workspace, previews: List<Preview>, files: List<SourceFile>, prunes: Prunes,
                              needsModule: Boolean): Registry {
        val index = app.renderDir / "index.json"
        val data = if (index.exists()) index.readJson().obj else JsonObject(emptyMap())
        val entries = data.arr("previews").map { it.obj }
        val rendered = entries.groupBy { it.str("class") to it.str("method") }
        val sources = previews.groupingBy { it.file.jvmClass to it.item.name }.eachCount()
        val hosts = mutableMapOf<String, NavigationHost>()
        val renderedById = entries.associateBy { it.str("id") }
        val rtlSupport = mutableMapOf<String, Boolean>()
        val target = data.int("targetSdk").takeIf { it != 0 } ?: app.targetSdk() ?: 37
        val lines = mutableListOf(
            "package mirror.live.generated", "", "import mirror.live.PreviewEntry", "import mirror.live.PreviewSpec", "",
            "// Generated by mirror live.", "@OptIn(androidx.compose.animation.ExperimentalSharedTransitionApi::class)", "object Registry {",
            "    /** The app's targetSdkVersion, as the JVM render ran it: Android gates some behaviour on it. */",
            "    const val targetSdk = $target", "", "    val entries: Map<String, PreviewEntry> = linkedMapOf(",
        )
        if ((ws.kotlin / "_compat/time-zone").exists()) {
            lines.add(lines.lastIndex, "    init { mirror.compat.loadTimeZoneData() }")
        }
        val owners = linkedMapOf<Int, Preview>()
        val ids = linkedSetOf<String>()
        val standalone = mutableListOf<Map<String, Any?>>()
        val wrappers = mutableListOf<Wrapper>()
        val skipped = linkedMapOf<Pair<String, String>, String>()
        for (preview in previews.sortedWith(compareBy({ it.file.appRel }, { it.item.declLine }))) {
            val (file, item, cfgs) = preview
            val parameters = KotlinScan.parameters(funParams(file, item)).map {
                it to previewProvider(file, it.text)
            }
            val providers = parameters.mapNotNull { it.second }
            val provider = providers.singleOrNull()
            if (providers.size > 1 || parameters.any { (parameter, source) -> !parameter.defaulted && source == null }) {
                skipped[file.appRel to item.key] = "Preview has parameters without defaults or a single preview provider"
                continue
            }
            val wrapper = Wrapper(preview, "__canvasPreview${wrappers.size}", provider)
            val callTarget = file.qualifyGenerated(wrapper.name)
            val target = file.jvmClass to item.name
            val matches = rendered[target].orEmpty().filter {
                sources[target] == 1 || it.str("file") == file.appRel && it.int("line") in item.start..item.end
            }
            val variants = matches.mapNotNull { p ->
                val index = p["previewIndex"]?.takeUnless { it == JsonNull }?.int
                if (provider == null && index != null) return@mapNotNull null
                val cfg = previewDefaults.mapValues { (key, default) ->
                    val value = p[key] as? JsonPrimitive
                    when {
                        value == null || value == JsonNull -> default
                        value.isString -> value.content
                        value.content == "true" || value.content == "false" -> value.content.toBoolean()
                        key == "fontScale" -> value.double
                        else -> value.content.toBigIntegerOrNull() ?: default
                    }
                }
                Variant(p.str("id"), cfg, index ?: 0.takeIf { provider != null })
            }.toMutableList()
            // Keep source-only variants (including failed JVM previews from older render indexes).
            for ((i, cfg) in cfgs.withIndex()) {
                if (variants.any { variant -> matchFields.all { same(cfg[it], variant.cfg[it]) } }) continue
                val base = "${file.jvmClass}.${item.name}"
                val id = if (i == 0) base else "$base.$i"
                if (matches.none { p -> matchFields.all { same(cfg[it], p[it]) } } && id !in renderedById) {
                    variants += Variant(id, cfg, 0.takeIf { provider != null })
                }
            }
            if (variants.isEmpty()) continue
            wrappers += wrapper
            for ((id, cfg, parameterIndex) in variants) {
                if (!ids.add(id)) continue
                val reference = renderedById[id]
                val (width, height) = screenOf(reference, cfg)
                if (reference == null) {
                    // Give previews missing a JVM render a position and source location on the board.
                    standalone += cfg + mapOf(
                        "id" to id, "class" to file.jvmClass, "method" to item.name,
                        "file" to file.appRel, "line" to item.declLine, "previewIndex" to parameterIndex,
                        "night" to (KotlinScan.number(cfg["uiMode"]).toInt() and 0x30 == 0x20),
                        "size" to listOf(
                            KotlinScan.number(cfg["widthDp"]).toInt().takeIf { it > 0 } ?: width,
                            KotlinScan.number(cfg["heightDp"]).toInt().takeIf { it > 0 } ?: height,
                        ),
                        "liveOnly" to true,
                    )
                }
                fun string(key: String) = kotlinString(KotlinScan.spelling(cfg[key]))
                fun int(key: String, default: Int): String = when (val v = cfg[key]) {
                    is Int, is Long, is BigInteger -> v.toString()
                    is Boolean -> if (v) "1" else "0"
                    else -> default.toString()
                }
                val supportsRtl = rtlSupport.getOrPut(file.module) {
                    app.unitTestManifest(file.module)?.let(AndroidRes::supportsRtl) ?: true
                }
                val spec = listOf(
                    "method = ${kotlinString(item.name)}",
                    "name = ${string("name")}",
                    "group = ${string("group")}",
                    "uiMode = ${int("uiMode", 0)}",
                    "fontScale = ${decimal(KotlinScan.number(cfg["fontScale"]))}f",
                    "widthDp = ${int("widthDp", -1)}",
                    "heightDp = ${int("heightDp", -1)}",
                    "locale = ${string("locale")}",
                    "supportsRtl = $supportsRtl",
                    "showBackground = ${cfg["showBackground"] == true}",
                    "backgroundColor = ${int("backgroundColor", 0)}L",
                    "showSystemUi = ${cfg["showSystemUi"] == true}",
                    "device = ${string("device")}",
                    "captureDensity = ${decimal(Verify.density(reference))}f",
                    "screenWidthDp = $width",
                    "screenHeightDp = $height",
                ).joinToString(", ")
                var call = "$callTarget(${parameterIndex?.toString().orEmpty()})"
                if (reference?.bool("navigationHost") == true ||
                    reference?.str("error")?.contains(Regex("(?i)shared (element|transition) scope")) == true) {
                    call = hosts.getOrPut(file.module) { navigationHost(files, prunes, file.module) }.wrap(call) ?: call
                }
                val module = if (needsModule) ", module = ${kotlinString(file.module)}" else ""
                owners[lines.size + 1] = preview
                lines += "        ${kotlinString(id)} to PreviewEntry(PreviewSpec($spec)$module) { $call },"
            }
        }
        lines += listOf("    )", "}", "")
        val path = ws.kotlin / "_generated/Registry.kt"
        path.parent.createDirectories()
        path.writeChanged(lines.joinToString("\n"))
        return Registry(path, owners, ids.toList(), standalone, wrappers, skipped)
    }

    private fun body(file: SourceFile, item: KotlinScan.Item) =
        file.text.split('\n').subList(item.declLine - 1, item.end).joinToString("\n")

    private fun funParams(file: SourceFile, item: KotlinScan.Item): String {
        val body = body(file, item)
        return funParameterRange(body, item)?.let { body.substring(it) }.orEmpty()
    }

    private fun funParameterRange(body: String, item: KotlinScan.Item): IntRange? {
        val mask = KotlinScan.codeMask(body)
        val pattern = Regex("""\bfun\s+(?:<[^>]*>\s*)?(?:[\w.]+\.)?`?${Regex.escape(item.name)}`?\s*\(""")
        val start = pattern.find(mask)?.range?.last ?: return null
        val end = KotlinScan.closingParen(mask, start)
        return if (end == mask.length) null else (start + 1) until end
    }

    private fun screenOf(rendered: JsonObject?, cfg: Map<String, Any>): Pair<Int, Int> {
        val device = Regex("""width=([\d.]+)dp,height=([\d.]+)dp""")
        val match = Verify.screen.find(rendered?.str("qualifiers").orEmpty()) ?: device.find(cfg["device"].toString())
        return if (match == null) 411 to 891 else match.groupValues[1].toDouble().toInt() to match.groupValues[2].toDouble().toInt()
    }

    private data class Provider(val type: String, val parameter: String)

    private fun previewProvider(file: SourceFile, parameter: String): Provider? {
        val (_, args) = KotlinScan.parseAnnotations(parameter).firstOrNull {
            val annotation = file.resolve(it.first)
            annotation == "$PREVIEW_PKG.PreviewParameter" || annotation == "$MULTIPLATFORM_PREVIEW_PKG.PreviewParameter"
        } ?: return null
        val provider = KotlinScan.splitArgs(args).firstOrNull { it.first == null || it.first == "provider" }
            ?.second?.substringBefore("::class")?.trim() ?: return null
        val name = Regex("""(`[^`]+`|\w+)\s*:""").find(KotlinScan.stripLeadingAnnotations(KotlinScan.codeMask(parameter).trim()))
            ?.groupValues?.get(1) ?: return null
        return Provider(provider, name)
    }

    private fun same(a: Any?, b: Any?): Boolean {
        fun unpack(value: Any?): Any? = when {
            value == JsonNull -> null
            value !is JsonPrimitive -> value
            value.isString -> value.content
            value.content == "true" -> true
            value.content == "false" -> false
            else -> value.content.toBigIntegerOrNull() ?: value.content.toDoubleOrNull()
        }
        val left = unpack(a)
        val right = unpack(b)
        if (left is Double || right is Double) {
            return try { abs(KotlinScan.number(left) - KotlinScan.number(right)) < 1e-4 }
            catch (_: IllegalArgumentException) { false }
        }
        if ((left == null || left == "") && (right == null || right == "")) return true
        if ((left is Number || left is Boolean) && (right is Number || right is Boolean)) {
            fun integer(value: Any) = when (value) {
                is Boolean -> if (value) BigInteger.ONE else BigInteger.ZERO
                else -> value.toString().toBigInteger()
            }
            return integer(left) == integer(right)
        }
        return left == right
    }

    private fun gradle(ws: Workspace, task: String, log: Path): Int {
        val cmd = gradleCmd(LIVE) + listOf(
            "--project-cache-dir", (ws.dir / "gradle-cache").toString(),
            "-Pcanvas.generated=${ws.src}", "-Pcanvas.deps=${ws.depsFile}",
            "-Pcanvas.optIns=${ws.optsFile}", "-Pcanvas.buildDir=${ws.build}", task,
        ) + ws.localMaven
        val child = process(cmd, env = gradleEnv()).logged(log)
        return withChild(child) { child.waitFor() }
    }

    private data class CompilerError(val path: Path, val line: Int, val column: Int, val message: String)

    private fun errorsFrom(log: Path) = log.readLines().mapNotNull { line ->
        val m = compilerError.matchEntire(line) ?: return@mapNotNull null
        CompilerError(Path(m.groupValues[1]), m.groupValues[2].toInt(), m.groupValues[3].toInt(), m.groupValues[4])
    }

    private fun attribute(ws: Workspace, sources: List<SourceFile>, errors: List<CompilerError>,
                          facts: Facts, platforms: Map<Pair<String, String>, PlatformDeclaration>,
                          prunes: Prunes): Pair<Int, List<String>> {
        val registry = facts.registry
        val files = sources.associateBy { ws.kotlin / it.destination }
        // Use the ranges from before blanking so overloaded members keep their original keys across rounds.
        val members = facts.members.toMutableMap()
        val bodies = mutableMapOf<String, BodyStubs.Scan>()
        val previousCuts = facts.members.keys.associateWith { prunes.files[it].orEmpty().section("members").keys.toSet() }
        val previousStubs = prunes.files.mapValues { (_, row) -> row.section("stubs").keys.toSet() }
        val registryPath = registry.path.real()
        val fatal = mutableListOf<String>()
        var added = 0

        @Suppress("UNCHECKED_CAST")
        fun record(rel: String, section: String, key: String, why: String) {
            val file = prunes.files.getOrPut(rel) { linkedMapOf() }
            val previous = if (section.isEmpty()) file.putIfAbsent(key, why) else {
                val entries = file.getOrPut(section) { linkedMapOf<String, String>() } as MutableMap<String, String>
                entries.putIfAbsent(key, why)
            }
            if (previous == null) added++
        }

        val wrapperOwners = registry.wrappers.groupBy { ws.kotlin / it.preview.file.destination }
            .mapValues { (_, wrappers) ->
                val start = wrappers.first().preview.file.lineCount + 1
                wrappers.mapIndexed { index, wrapper -> start + index to wrapper.preview }.toMap()
            }
        // Prefer the missing name to secondary inference errors on the same declaration.
        for ((path, line, column, message) in errors.sortedBy { !unresolvedReference.containsMatchIn(it.message) }) {
            val real = path.normalize()
            if (real == registryPath) {
                registry.owners[line]?.let { record(it.file.appRel, "decls", it.item.key, "registry: $message") }
                continue
            }
            val file = files[real]
            if (file == null) {
                fatal += "$path:$line: $message"
                continue
            }
            val wrapper = wrapperOwners[real]?.get(line)
            if (wrapper != null) {
                record(file.appRel, "decls", wrapper.item.key, "registry: $message")
                continue
            }
            // Keep an empty record too when the compiler reports another error in an already pruned file.
            prunes.files.getOrPut(file.appRel) { linkedMapOf() }
            val item = file.items.firstOrNull { line in it.start..it.end }
            val why = "${Path(file.rel).name}:$line $message"
            if (item == null || item.kind in setOf("package", "file-annotation")) {
                record(file.appRel, "", "whole", why)
            } else if (item.kind == "import") {
                record(file.appRel, "imports", item.header, why)
            } else {
                val annotation = unresolvedAnnotation(real, line, message)
                if (annotation != null) {
                    record(file.appRel, "annotations", "$line:@$annotation", why)
                    continue
                }
                val body = bodies.getOrPut(file.appRel) {
                    stubBodies(file, real.readText(), facts.previewLines[file.appRel].orEmpty())
                }.at(line, column)
                if (body != null) {
                    if (body.key !in previousStubs[file.appRel].orEmpty()) {
                        record(file.appRel, "stubs", body.key, why)
                        continue
                    }
                    // A short type or annotation name can resolve to an application declaration.
                    // If the generated composable call fails validation, try the general throwing stub.
                    if (body.key in facts.placeholders[file.appRel].orEmpty() &&
                        item.declLine !in facts.previewLines[file.appRel].orEmpty()) {
                        record(file.appRel, "throwingStubs", body.key, why)
                        continue
                    }
                }
                val member = if ((item.keyword == "class" || item.keyword == "object") && !file.flattenCollector &&
                    (file.appRel to item.key) !in platforms
                ) {
                    members.getOrPut(file.appRel) { KotlinMembers.scan(real.readText()) }.at(line, column)
                        ?.takeUnless { it.key in previousCuts[file.appRel].orEmpty() }
                } else null
                if (member != null) record(file.appRel, "members", member.key, why)
                else record(file.appRel, "decls", item.key, why)
            }
        }
        return added to fatal
    }

    private fun unresolvedAnnotation(path: Path, line: Int, msg: String): String? {
        val unresolved = unresolvedReference.matchAt(msg, 0)?.groupValues?.get(1)
        if (unresolved == null && !msg.startsWith("Declaration annotated with '@OptionalExpectation'")) return null
        val text = path.readText().split('\n').getOrNull(line - 1) ?: return null
        val name = unresolved ?: run {
            // Flattened common sources can still carry optional platform annotations such as Volatile.
            val annotation = Regex("""^\s*@([\w.]+)\b""").find(text) ?: return null
            if ('@' in text.substring(annotation.range.last + 1)) return null
            annotation.groupValues[1]
        }
        return name.takeIf { Regex("""@${Regex.escape(it)}\b""").containsMatchIn(text) }
    }

    fun build(app: App, fresh: Boolean = false, release: Boolean = false, maxRounds: Int = 20) = buildLock(app, "live") {
        BoardPublication(app).protectLegacy()
        buildLocked(app, fresh, release, maxRounds)
    }

    fun buildLocked(app: App, fresh: Boolean = false, release: Boolean = false, maxRounds: Int = 20,
                    boardSourceHash: String? = null): String {
        val ws = Workspace(app)
        ws.dir.createDirectories()
        val started = tick()
        val graph = LiveModules.load(app, ws.dir, fresh)
        if (graph.refreshed) ws.pruneFile.deleteIfExists()
        val prunes = loadPrunes(ws)
        val appFiles = collect(app, graph)
        val imports = appFiles.flatMap { it.imports.values + it.starImports }.toSet()
        val usesWear = imports.any { it.startsWith("androidx.wear.compose.") }
        val wear = ws.dir / "wear-sources"
        val libraryResources = if (usesWear) LiveWear.stage(wear, app.live.str("wearComposeVersion")) else emptyMap()
        val layoutLibraries = ws.dir / "layout-library-sources"
        val layoutFiles = LiveLayoutLibraries.stage(layoutLibraries, imports).map { path ->
            SourceFile(layoutLibraries, path, ws.dir, destination = "layout/${path.relativeTo(layoutLibraries)}")
        }
        val files = appFiles + layoutFiles + if (usesWear) {
            wear.walk().filter { it.extension == "kt" }.sorted().map { path ->
                SourceFile(wear, path, ws.dir, destination = "wear/${path.relativeTo(wear)}")
            }
        } else emptyList()
        val multi = Multipreviews(files, KotlinScan.Evaluator(constants(files)))
        val parcelizedTypes = files.flatMapTo(linkedSetOf()) { ParcelizeSource.types(it.text) }
        val platforms = platformPairs(files)
        prepareBuild(app, ws, graph, files, libraryResources)
        val companionImports = CompanionImports.fromDirectories(LIVE / "src/wasmJsMain/kotlin",
            LIVE / "android/framework", ws.kotlin / "_compat")
        val source = files.associate { it.appRel to it.text }
        val inputs = source.mapValues { (path, text) ->
            val hash = digest(text)
            prunes.inputs[path]?.takeIf { it.hash == hash } ?: Changes.code(text, hash)
        }
        val support = digest(json(listOf(LIVE / "android/framework", LIVE / "src", ws.kotlin / "_generated", ws.kotlin / "_compat")
            .flatMap { dir -> dir.walk().filter { it.isRegularFile() && it.name !in setOf("Registry.kt", "ComposeStrings.kt") }
                .sorted().map { digest(it) } } + listOf(digest(ws.depsFile), digest(ws.optsFile))))
        val changed = Changes.between(prunes.inputs.mapValues { it.value.hash }, inputs.mapValues { it.value.hash })
        if (prunes.support != support) prunes.files.clear()
        else if (changed.isNotEmpty()) {
            val bodies = changed.all { path -> inputs[path] != null && inputs[path]?.catalog == prunes.inputs[path]?.catalog &&
                inputs.getValue(path).declarations.none { (key, hash) ->
                    key.substringBefore(' ') in setOf("class", "object", "interface") && prunes.inputs[path]?.declarations?.get(key) != hash
                }
            }
            val declarations = if (bodies) Changes.previewReach(source, changed, prunes.inputs, inputs, emptySet()) else null
            val affected = if (declarations != null) changed + declarations.map { it.path } else {
                val names = (prunes.inputs.keys + inputs.keys).associateWith { path ->
                    prunes.inputs[path]?.names.orEmpty() + inputs[path]?.names.orEmpty()
                }
                Changes.reachable(source, changed, names)
            }
            val dependents = declarations.orEmpty().groupBy { it.path }
            val retried = affected.count { path ->
                if (declarations == null || path in changed) prunes.files.remove(path) != null
                else prunes.retry(path, dependents.getValue(path))
            }
            println("prune cache: ${changed.size} changed files, ${affected.size} affected, $retried with decisions to retry")
        }
        println("Compiling ${files.size} Kotlin files from ${graph.modules.size} Gradle modules")
        var facts: Facts? = null
        val compileLog = ws.dir / "compile.log"
        var compileRounds = 0
        for (round in 1..maxRounds) {
            compileRounds = round
            val prepared = prepare(app, ws, graph, files, multi, prunes, platforms, parcelizedTypes, companionImports)
            if (gradle(ws, "compileKotlinWasmJs", compileLog) == 0) {
                facts = prepared
                break
            }
            val errors = errorsFrom(compileLog)
            if (errors.isEmpty()) fail("Live build failed outside the compiler:\n${compileLog.logTail(30)}")
            val (added, fatal) = attribute(ws, files, errors, prepared, platforms, prunes)
            prunes.rounds++
            println("round $round: ${errors.size} errors → $added new prune or stub decisions")
            if (fatal.isNotEmpty()) fail("Shim or generated code does not compile:\n${fatal.take(20).joinToString("\n")}")
            if (added == 0) fail("Live source recovery made no progress; see $compileLog")
        }
        if (facts == null) fail("Still failing after $maxRounds rounds; see $compileLog")

        val task = if (release) "wasmJsBrowserDistribution" else "wasmJsBrowserDevelopmentExecutableDistribution"
        val log = ws.dir / "dist.log"
        if (gradle(ws, task, log) != 0) fail("Distribution failed:\n${log.logTail(30)}")
        val out = ws.build / "dist/wasmJs" / if (release) "productionExecutable" else "developmentExecutable"
        val dist = if (boardSourceHash != null) ws.dir / "production" else ws.dist
        val previous = (dist / "registry.json").takeIf { it.isRegularFile() }?.readJson()?.obj
        dist.removeTree()
        out.copyTree(dist)
        installReplayRuntime(ws, dist)
        installSourceNotices(REPO, ws.kotlin / "_third_party", dist)
        ws.res.copyTree(dist / "res")
        if (facts.preloadBitmaps) {
            val values = dist / "res/values.json"
            values.writeText(json(values.readJson().obj + ("preloadBitmapResources" to true), compact = true, ascii = false))
        }
        val compose = dist / "composeResources"
        copyComposeResources(ws.dir / "composeResources", compose)
        val composeFiles = compose.walk().filter { it.isRegularFile() }
        val valueFiles = composeFiles.filter { it.extension == "cvr" }
            .map { it.relativeTo(dist).invariantSeparatorsPathString }.sorted()
        (dist / "res/compose-values.json").writeText(json(valueFiles))
        val composeFonts = composeFiles.filter {
            it.extension.lowercase() in setOf("ttf", "otf") &&
                it.parent.name.substringBefore('-') == "font"
        }.map { it.relativeTo(dist).invariantSeparatorsPathString }.sorted()
        // The runtime always requests this manifest, even for apps without Compose fonts.
        (dist / "compose-fonts.json").writeText(json(composeFonts))
        linkSystemFonts(dist)
        val skipped = facts.registry.skipped.entries.groupBy { it.key.first }.mapValues { (_, entries) ->
            entries.associate { it.key.second to it.value }
        }
        val buildHash = liveBuildHash(dist)
        Board.prepareReplay(dist)
        val placeholders = when {
            facts.placeholders.isEmpty() -> emptyMap()
            previous?.str("buildHash") == buildHash && previous["placeholders"] is JsonObject -> previous.obj("placeholders").toMap()
            else -> Verify.placeholders(app, dist, facts.registry.ids)
        }
        for ((file, decisions) in prunes.files) {
            val applied = facts.stubbed[file]
            if (applied == null) decisions.remove("stubs") else decisions["stubs"] = applied
            val throwing = decisions.section("throwingStubs").filterKeys { it in applied.orEmpty() }
            if (throwing.isEmpty()) decisions.remove("throwingStubs") else decisions["throwingStubs"] = throwing
        }
        prunes.files.values.removeIf { it.isEmpty() }
        val removed = prunes.files.mapValues { (_, row) -> row - listOf("stubs", "throwingStubs") }.filterValues { it.isNotEmpty() }
        val summary = linkedMapOf("ids" to facts.registry.ids, "pruned" to removed, "stubbed" to facts.stubbed, "built" to now(),
            "partial" to placeholders?.keys.orEmpty(), "placeholders" to placeholders,
            "buildHash" to buildHash,
            "release" to release, "boardSourceHash" to boardSourceHash, "previewSources" to files.associate { it.appRel to it.previewSource },
            "skippedPreviews" to skipped, "standalone" to facts.registry.standalone)
        val registry = Json.parseToJsonElement(json(summary)).obj
        (dist / "registry.json").writeText(json(registry, indent = 1))
        prunes.write(ws, inputs, support)
        if (boardSourceHash == null) LiveCoverage.write(app, registry)
        val pruned = prunes.files.values.sumOf { file ->
            file.section("decls").size + file.section("members").size + file.section("imports").size +
                if ("whole" in file) 1 else 0
        }
        println(json(linkedMapOf("live" to facts.registry.ids.size, "functions" to facts.previews, "compileRounds" to compileRounds,
            "pruned" to pruned, "stubbed" to facts.stubbed.values.sumOf { it.size }, "partial" to placeholders?.size,
            "seconds" to seconds(started), "dist" to dist.toString())))
        return buildHash
    }

    private fun installReplayRuntime(ws: Workspace, dist: Path) {
        val runtime = ws.build / "compose/skiko-wasmJs-runtime"
        val wasm = dist.children().firstOrNull {
            it.extension == "wasm" && java.nio.file.Files.mismatch(it, runtime / "skiko.wasm") == -1L
        } ?: fail("Cannot find the Skiko binary in the live distribution")
        val loader = (runtime / "skiko.mjs").readText().replace("skiko.wasm", wasm.name)
        fun sha256(bytes: ByteArray) = java.util.HexFormat.of().formatHex(
            java.security.MessageDigest.getInstance("SHA-256").digest(bytes))
        val hash = sha256(loader.encodeToByteArray())
        val name = "skiko-$hash.mjs"
        (dist / name).writeText(loader)
        val script = dist / "live.js"
        val scriptName = "live-${sha256(script.readBytes())}.js"
        script.moveTo(dist / scriptName)
        val html = dist / "index.html"
        html.writeText(html.readText().replace("live.js", scriptName))
        (dist / "replay-runtime.json").writeText(json(mapOf("loader" to name, "wasm" to wasm.name)))
    }

    // Use the staged libraries, so an app never inherits notices from unrelated optional ports.
    internal fun installSourceNotices(root: Path, staged: Path, dist: Path) {
        val licenses = dist / "licenses"
        installProjectLicense(root, licenses)
        (root / "LICENSES/Apache-2.0.txt").copyFile(licenses / "Apache-2.0.txt")
        (root / "live/android/NOTICE").copyFile(licenses / "android-NOTICE.txt")
        val runtime = root / "live/third_party/runtime"
        for (library in (runtime.children() + staged.children()).filter { it.isDirectory() }) {
            val target = (licenses / library.name).createDirectory()
            (library / "NOTICE").copyFile(target / "NOTICE")
            for (license in library.listDirectoryEntries("LICENSE*")) license.copyFile(target / license.name)
        }
    }

    private fun liveBuildHash(dist: Path): String {
        val digest = java.security.MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(64 * 1024)
        // The shared fonts symlink points to the pinned Robolectric runtime. Hash the packaged files.
        for (file in dist.walk().filter { it.isRegularFile() }.sorted()) {
            digest.update((file.relativeTo(dist).toString() + "\u0000" + file.fileSize() + "\u0000").encodeToByteArray())
            file.inputStream().use { input ->
                while (true) {
                    val n = input.read(buffer)
                    if (n < 0) break
                    digest.update(buffer, 0, n)
                }
            }
        }
        return java.util.HexFormat.of().formatHex(digest.digest())
    }
}
