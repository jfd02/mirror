package mirror.cli

import java.nio.file.Path
import kotlin.io.path.*

/**
 * Library port of Google's Wear Compose source JARs. Only the verified archive
 * entries below reach adapt(). Never call it on files collected from a project.
 * See live/compat/wear/README.md for pins and platform boundaries.
 */
internal object LiveWear {
    private class Artifact(val group: String, val artifact: String, val version: String, val hash: String,
                           suffix: String = "-sources.jar") {
        val file = "$artifact-$version$suffix"
        val url = "https://dl.google.com/dl/android/maven2/$group/$artifact/$version/$file"
    }

    private val libraries = listOf(
        Artifact("androidx/wear/compose", "compose-foundation", "1.6.2",
            "8495e167cf204ba1201e427a97eceff56d987866c798fa2682fbd31e50c01634"),
        Artifact("androidx/wear/compose", "compose-material3", "1.6.2",
            "af4c2aff2802031a7b87b38829b08c7f10937c6da9f1b1ec53313fcedad68d42"),
        Artifact("androidx/wear/compose", "compose-material-core", "1.6.2",
            "099649bb1e13b6b27a0f36d973354d2341d84b04289578b814498f464a727d53"),
        Artifact("androidx/wear/compose", "compose-ui-tooling", "1.6.2",
            "3fc792c83ac831f56f80d4f26e093f17af60c60fbfc171107c88ccc3cd31ed3d"),
        Artifact("androidx/wear", "wear-tooling-preview", "1.0.0",
            "c31dc5bef2c1129a4c6ad50f68f3dd481a4cbf15e8d1b20433a0ac1cf356b41f"),
    )
    private val material = Artifact("androidx/wear/compose", "compose-material3", "1.6.2",
        "82de9642c93b04e60800c37f0db778f98e243a26ae3ad743b387c8e4a0b084e2", ".aar")
    private val libraries172 = listOf(
        Artifact("androidx/wear/compose", "compose-foundation", "1.7.2",
            "d74db0688e7d30e82ce1c6a0df8723e1472d1c30d51d38fee339533584a58459"),
        Artifact("androidx/wear/compose", "compose-material", "1.7.2",
            "5d7ca187d125e44f6cef77e65c55acbde01146e38f68215540a2c4035c0401d4"),
        Artifact("androidx/wear/compose", "compose-material3", "1.7.2",
            "9f14e236592d47bff4b5df8b337aa583212532c1e705f00d6dd892d67dbd4bf3"),
        Artifact("androidx/wear/compose", "compose-material-core", "1.7.2",
            "0501191adbead2c6e8c703daa44f427149561be1814b5198691929393a3826c2"),
        libraries.last(),
    )
    private val resources172 = listOf(
        Artifact("androidx/wear/compose", "compose-material", "1.7.2",
            "e072145e9144d5175dd2b73da642df562e224142257a9b396daf1ce23b24c38b", ".aar"),
        Artifact("androidx/wear/compose", "compose-material3", "1.7.2",
            "bb46bc540793d1fb3e6f8317010894accf01522121d6d83b6fc519a98c606362", ".aar"),
    )
    private val jvmAnnotations = Regex(
        """@(?:kotlin\.jvm\.)?Jvm(?:Inline|Field|Static|Overloads|DefaultWithCompatibility|Name\("[^"]+"\))|@SuppressWarnings\("[^"]+"\)""",
    )
    private val apiAnnotation = Regex("""@RequiresApi\([^)]*\)""")

    fun stage(dest: Path, version: String): Map<String, Path> {
        val (sources, resources) = when (version) {
            "", "1.6.2" -> libraries to listOf(material)
            "1.7.2" -> libraries172 to resources172
            else -> fail("Unsupported Wear Compose version $version")
        }
        dest.removeTree()
        dest.createDirectories()
        for (source in sources) extract(source, dest) { entry ->
            entry.startsWith("androidx/wear/") && entry.endsWith(".kt") &&
                (version != "1.7.2" || entry.substringAfterLast('/') !in setOf("DatePicker.kt", "TimePicker.kt"))
        }
        return resources.associate { artifact ->
            val module = artifact.artifact.substringAfter("compose-")
            val directory = dest / module
            extract(artifact, directory) { it.startsWith("res/") }
            "androidx.wear.compose.$module" to directory / "res"
        }
    }

    private fun extract(artifact: Artifact, dest: Path, include: (String) -> Boolean) {
        LiveSourceArtifact(artifact.url, artifact.hash, OUT / "_wear")
            .extract(dest, { it.takeIf(include) }) { file, text -> portWearSource(file) { adapt(file, text, artifact.version) } }
    }

    private fun adapt(path: String, source: String, version: String): String {
        val common = source.replace(jvmAnnotations, "").replace(apiAnnotation, "")
            .replace("import androidx.annotation.RequiresApi\n", "")
        val file = path.substringAfterLast('/')
        val material2 = path.startsWith("androidx/wear/compose/material/")
        return when (file) {
            "Dialog.kt" -> if (material2) common else common
                .replaceRequired("import androidx.compose.ui.window.DialogWindowProvider\n", "")
                .replaceRequired(Regex("""(?m)^            // Disable System dialog animations\n(?:.*\n){4}"""), "")
            "BasicCurvedText.kt" -> common
                .replaceRequired("import android.graphics.Paint.LINEAR_TEXT_FLAG", "import android.graphics.Paint.Companion.LINEAR_TEXT_FLAG")
                .replaceRequired("import android.graphics.Paint.SUBPIXEL_TEXT_FLAG", "import android.graphics.Paint.Companion.SUBPIXEL_TEXT_FLAG")
                .replaceRequired("import android.graphics.Canvas\n", "import android.graphics.Canvas\nimport android.graphics.natives.wasm.withAndroidCanvas\n")
                .replaceRequired("drawIntoCanvas { canvas ->", "drawIntoCanvas { canvas -> withAndroidCanvas(canvas.nativeCanvas) { androidCanvas ->")
                .replaceRequired("canvas.nativeCanvas.drawPath(backgroundPath, paint)", "androidCanvas.drawPath(backgroundPath, paint)")
                .replaceRequired("textRender.render(canvas.nativeCanvas, actualText, paint)", "textRender.render(androidCanvas, actualText, paint) }")
            "TimeText.kt" -> adaptTimeText(common, material2)
            // The 1.7.2 preview sources use the generic picker, without the date and time picker components.
            "ColorScheme.kt" -> if (version == "1.7.2")
                common.replaceRequired(Regex("(?m)^    internal var default(?:Time|Date)PickerColorsCached:.*\n"), "")
                else common
            // The browser does not receive Wear's low-power synthetic input device events.
            "HierarchicalFocus.kt" -> if (version != "1.7.2") common else common.replaceRequired(
                Regex("""return keyEvent\.nativeKeyEvent\.device.*"""), "return false",
            )
            "Resources.kt" -> if (!path.startsWith("androidx/wear/compose/materialcore/")) common else common.replaceRequired(
                Regex("""(?s)public fun isLeftyModeEnabled\(\): Boolean \{.*?\n}"""),
                "public fun isLeftyModeEnabled(): Boolean = false",
            )
            "Haptics.kt" -> adaptHaptics(common)
            "TouchExplorationStateProvider.kt" -> adaptTouchExploration(common, material2)
            "DynamicColorScheme.kt" -> adaptDynamicColor(common)
            "ResponsiveTransformationSpec.kt" -> common
                .replaceRequired("if (scrollProgress.isUnspecified) return\n", "if (scrollProgress.isUnspecified) return@trace\n")
            "RotaryScrollable.kt" -> common
                .replaceRequired(
                    Regex("""LocalContext.current.packageManager.hasSystemFeature\(\s*"android.hardware.rotaryencoder.lowres"\s*\)"""),
                    "false",
                )
                // Compose's web rotary events have no Android hardware device ID.
                .replaceRequired("event.inputDeviceId", "0")
            "CompositionLocals.kt" -> common
                .replaceRequired(Regex("""(?s)    return try \{\n(.*?)\n    \} catch \(e: SecurityException\) \{.*?\n    \}"""),
                    "    return \$1")
            "AnimationSpecUtils.kt" -> common
                .replaceRequired("import java.util.concurrent.TimeUnit\n", "")
                .replaceRequired("TimeUnit.MILLISECONDS.toNanos(startDelayMillis)",
                    "(startDelayMillis * 1_000_000L)")
            "Scaffold.kt" -> if (material2) common else common
                .replaceRequired("import java.util.concurrent.atomic.AtomicInteger\n", "")
                .replaceRequired("contentItems.removeIf", "contentItems.removeAll")
                .replaceRequired("AtomicInteger(0)", "0")
                .replaceRequired("registeredCount.incrementAndGet()", "(++registeredCount)")
                .replaceRequired("registeredCount.decrementAndGet()", "(--registeredCount)")
                .replaceRequired("private val registeredCount", "private var registeredCount")
            "InteractiveComponentSize.kt" -> common
                .replaceRequired("System.identityHashCode(this)", "\"MinimumInteractiveModifier\".hashCode()")
            // The measure scope forwards density and font scale but uses the browser's sp conversion.
            "CurvedLayout.kt" -> common.replaceRequired(
                "CurvedMeasureScope(subDensity = this, curvedLayoutDirection, radius",
                "CurvedMeasureScope(subDensity = mirror.live.AndroidDensity(density, fontScale), curvedLayoutDirection, radius",
            )
            else -> common
        }
    }

    private fun adaptTouchExploration(source: String, material2: Boolean): String {
        val start = source.indexOf("internal class DefaultTouchExplorationStateProvider")
        val end = if (material2) source.length else source.indexOf("/** CompositionLocal", start)
        check(start != -1) { "Missing replacement target: internal class DefaultTouchExplorationStateProvider" }
        check(end != -1) { "Missing replacement target: /** CompositionLocal" }
        return source.replaceRange(start, end, """
            |internal class DefaultTouchExplorationStateProvider : TouchExplorationStateProvider {
            |    // The browser does not expose the device's touch-exploration state.
            |    @Composable
            |    override fun touchExplorationState(): State<Boolean> = remember { mutableStateOf(false) }
            |}
            |
            |""".trimMargin())
            .replaceRequired(Regex("""(?m)^import (?:android\.content\.Context|android\.view\.accessibility\..*|androidx\.lifecycle\..*|androidx\.compose\.ui\.platform\.LocalContext)\n"""), "")
    }

    private fun adaptDynamicColor(source: String): String {
        val start = source.indexOf("public fun dynamicColorScheme(")
        val end = source.indexOf("/**\n * Set the luminance", start)
        check(start != -1) { "Missing replacement target: public fun dynamicColorScheme(" }
        check(end != -1) { "Missing replacement target: Set the luminance" }
        return source.replaceRange(start, end, """
            |// Watch-face colors come from the Wear system, which is absent in the browser.
            |public fun dynamicColorScheme(context: Context): ColorScheme? = null
            |
            |""".trimMargin())
            .replaceRequired(Regex("""(?m)^import (?:android\.os\.Build|android\.provider\.Settings|androidx\.annotation\.ColorRes)\n"""), "")
            .replaceRequired(Regex("""(?m)^private const val DYNAMIC_THEMING_SETTING_NAME = .*\n"""), "")
    }

    private fun adaptHaptics(source: String): String {
        val signature = "internal interface RotaryHapticHandler"
        val start = source.indexOf(signature)
        check(start != -1) { "Missing replacement target: $signature" }
        val end = source.indexOf("@Composable", start)
        check(end != -1) { "Missing replacement target: @Composable after $signature" }
        val header = source.substringBefore("package ")
        val handler = source.substring(start + signature.length, end).trim()
        return header + """
            |package androidx.wear.compose.foundation.rotary
            |
            |import androidx.compose.foundation.gestures.ScrollableState
            |import androidx.compose.runtime.Composable
            |import androidx.compose.runtime.remember
            |
            |internal interface RotaryHapticHandler $handler
            |
            |// A web pointer can scroll the list, but the browser does not expose Wear rotary haptics.
            |@Composable
            |internal fun rememberRotaryHapticHandler(
            |    scrollableState: ScrollableState,
            |    hapticFeedbackEnabled: Boolean,
            |): RotaryHapticHandler = remember {
            |    object : RotaryHapticHandler {
            |        override fun handleScrollHaptic(timestamp: Long, deltaInPixels: Float, inputDeviceId: Int, axis: Int) = Unit
            |        override fun handleSnapHaptic(timestamp: Long, deltaInPixels: Float, inputDeviceId: Int, axis: Int) = Unit
            |        override fun handleLimitHaptic(isStart: Boolean, inputDeviceId: Int, axis: Int) = Unit
            |    }
            |}
            |""".trimMargin()
    }

    private fun adaptTimeText(source: String, material2: Boolean): String {
        val imports = listOf("android.content.BroadcastReceiver", "android.content.Context", "android.content.Intent",
            "android.content.IntentFilter") + if (material2) emptyList() else listOf(
            "kotlinx.coroutines.channels.awaitClose", "kotlinx.coroutines.flow.callbackFlow", "kotlinx.coroutines.flow.flowOn")
        var text = source
        for (name in imports) text = text.replaceRequired("import $name\n", "")
        text = text.replaceRequired("import androidx.compose.runtime.Composable\n",
            "import androidx.compose.runtime.Composable\nimport androidx.compose.runtime.LaunchedEffect\nimport kotlinx.coroutines.delay\n")
        text = text.replaceRequired("import android.text.format.DateFormat\n", """
            |import android.text.format.DateFormat
            |import android.content.res.Configuration
            |import androidx.compose.ui.platform.LocalConfiguration
            |import androidx.compose.ui.platform.LocalInspectionMode
            |import mirror.render.WATCH_PREVIEW_WALL_TIME_MS
            |import java.time.Instant
            |import java.time.ZoneOffset
            |import java.time.format.DateTimeFormatter
            |
            |""".trimMargin())
        val signature = if (material2) "override val currentTime: String\n        @Composable get()" else "override fun currentTime(): String"
        val format = if (material2) "_timeFormat" else "timeFormat"
        text = text.replaceRequired(
            "$signature = currentTime({ currentTimeMillis() }, $format).value",
            """
            |$signature {
            |    val configuration = LocalConfiguration.current
            |    val watch = configuration.uiMode and Configuration.UI_MODE_TYPE_MASK == Configuration.UI_MODE_TYPE_WATCH
            |    if (watch && LocalInspectionMode.current) {
            |        return Instant.ofEpochMilli(WATCH_PREVIEW_WALL_TIME_MS).atOffset(ZoneOffset.UTC).toLocalTime()
            |            .format(DateTimeFormatter.ofPattern($format))
            |    }
            |    return currentTime({ currentTimeMillis() }, $format).value
            |}
            |""".trimMargin(),
        )
        // The browser has no time-tick broadcast. Update on the next minute boundary.
        val function = text.indexOf("internal fun currentTime")
        check(function != -1) { "Missing replacement target: internal fun currentTime" }
        val start = if (material2) text.indexOf("\n", function) + 1
            else text.indexOf("    val context = LocalContext.current", function)
        val end = text.indexOf("    return timeText", start)
        check(start > function) { "Missing replacement target: currentTime body" }
        check(end != -1) { "Missing replacement target: return timeText" }
        val state = if (material2)
            "    val timeText = remember(timeFormat) { mutableStateOf(formatTime(Calendar.getInstance(), time(), timeFormat)) }\n"
            else ""
        text = text.replaceRange(start, end, state + """
            |    LaunchedEffect(timeFormat) {
            |        while (true) {
            |            val now = time()
            |            timeText.value = formatTime(Calendar.getInstance(), now, timeFormat)
            |            delay(60_000 - now % 60_000)
            |        }
            |    }
            |""".trimMargin())
        return text.replaceRequired(Regex("""(?s)/\*\* A \[BroadcastReceiver].*?(?=private fun formatTime)"""), "")
    }

}

private inline fun portWearSource(path: String, patch: () -> String): String =
    try {
        patch()
    } catch (failure: RuntimeException) {
        throw IllegalStateException("Cannot adapt $path: ${failure.message}", failure)
    }

private fun String.replaceRequired(target: String, replacement: String): String {
    check(target in this) { "Missing replacement target: $target" }
    return replace(target, replacement)
}

private fun String.replaceRequired(target: Regex, replacement: String): String {
    check(target.containsMatchIn(this)) { "Missing replacement target: ${target.pattern}" }
    return replace(target, replacement)
}
