package mirror.render

import sergio.sastre.composable.preview.scanner.android.AndroidComposablePreviewScanner
import sergio.sastre.composable.preview.scanner.android.AndroidPreviewInfo
import sergio.sastre.composable.preview.scanner.core.preview.ComposablePreview
import sergio.sastre.composable.preview.scanner.core.scanner.ComposablePreviewScanner
import sergio.sastre.composable.preview.scanner.core.preview.mappers.ComposablePreviewWithPreviewParameterMapper
import sergio.sastre.composable.preview.scanner.core.scanresult.RequiresLargeHeap
import java.io.File
import java.net.JarURLConnection
import java.nio.file.Path
import kotlin.math.absoluteValue

class Entry(val id: String, val ordinal: Int, val preview: ComposablePreview<AndroidPreviewInfo>) {
    /** The scanner stores the provider value in its preview. App code may mutate that value. */
    internal fun newPreview(): ComposablePreview<AndroidPreviewInfo> {
        val index = preview.previewIndex ?: return preview
        val owner = runCatching { Class.forName(preview.declaringClass, false, javaClass.classLoader) }.getOrNull()
            ?: return preview
        val fresh = owner.declaredMethods.asSequence().filter { it.name == preview.methodName }.flatMap { method ->
            val annotation = method.parameterAnnotations.firstOrNull()?.firstOrNull {
                it.annotationClass.java.name in parameterAnnotations
            } ?: return@flatMap emptySequence()
            method.isAccessible = true
            ComposablePreviewWithPreviewParameterMapper(
                annotation.annotationClass.java.name, method, preview.previewInfo, preview.otherAnnotationsInfo,
            ).mapToComposablePreviews()
        }
        return fresh.firstOrNull {
            it.previewIndex == index && it.methodParametersType == preview.methodParametersType
        } ?: preview
    }

    override fun toString() = id

    private companion object {
        val parameterAnnotations = setOf(
            "androidx.compose.ui.tooling.preview.PreviewParameter",
            "org.jetbrains.compose.ui.tooling.preview.PreviewParameter",
        )
    }
}

object Settings {
    val out = File(System.getProperty("canvas.out") ?: "build/mirror")
    val shards = (System.getProperty("canvas.shards") ?: "4").toInt().coerceIn(1, 4)
    val packages = (System.getProperty("canvas.packages") ?: "").split(',').map { it.trim() }.filter { it.isNotEmpty() }
    val only = (System.getProperty("canvas.only") ?: "").trim().takeIf { it.isNotEmpty() }?.let(::Regex)

    /** Also record every text layout for `mirror text` (see TextRecorder). */
    val text = System.getProperty("canvas.text") == "1"
    val textSamples = System.getProperty("canvas.textSamples")?.let(::File) ?: File(out.parentFile, "text/samples")

    /** The app's Kotlin files by file name: path relative to the app root, and declared package. */
    private val sources: Map<String, List<Pair<String, String>>> by lazy {
        val listing = System.getProperty("canvas.sources")?.takeIf { it.isNotEmpty() }?.let(::File)
        listing?.takeIf { it.exists() }?.readLines()?.filter { it.isNotBlank() }
            ?.map { it.substringBefore('\t') to it.substringAfter('\t', "") }
            ?.groupBy { it.first.substringAfterLast('/') }
            ?: emptyMap()
    }

    /**
     * The app file a call site is in, or null when it is in a library. Compose records only the file name and a hash
     * of the package (the absolute value of the package name's String hash), so the package must match too: the app's
     * glance/Theme.kt is not ui/theme/Theme.kt, and Material's Divider.kt is not the app's.
     */
    fun sourcePath(fileName: String, packageHash: Int): String? =
        sources[fileName]?.firstOrNull { (_, pkg) -> pkg.hashCode().absoluteValue == packageHash }?.first
}

@OptIn(RequiresLargeHeap::class)
object Catalog {
    private val moduleBuildDir = System.getProperty("canvas.moduleBuildDir")?.let { Path.of(it) }

    private fun belongsToModule(preview: ComposablePreview<AndroidPreviewInfo>): Boolean {
        val buildDir = moduleBuildDir ?: return true
        val location = javaClass.getResource("/${preview.declaringClass.replace('.', '/')}.class") ?: return false
        val file = when (location.protocol) {
            "file" -> location
            "jar" -> (location.openConnection() as JarURLConnection).jarFileURL
            else -> return false
        }
        return file.protocol == "file" && File(file.toURI()).canonicalFile.toPath().startsWith(buildDir)
    }

    /** Ids are `<class>.<method>`, plus `.N` for the Nth extra preview of the same function, in scan order. */
    val entries: List<Entry> by lazy {
        // Android supplies a default crash handler before Application.onCreate. Keep an existing JVM handler.
        if (Thread.getDefaultUncaughtExceptionHandler() == null) {
            Thread.setDefaultUncaughtExceptionHandler { thread, error ->
                if (error !is ThreadDeath) {
                    System.err.print("Exception in thread \"${thread.name}\" ")
                    error.printStackTrace(System.err)
                }
            }
        }
        val scanners = buildList<ComposablePreviewScanner<AndroidPreviewInfo>> {
            add(AndroidComposablePreviewScanner())
            if (MultiplatformPreviewScanner.isAvailable()) add(MultiplatformPreviewScanner())
        }
        val previews = scanners.flatMap(::scan)
            .filter(::belongsToModule)
            .withIndex()
            .sortedWith(compareBy({ it.value.declaringClass }, { it.value.methodName }, { it.index }))
            .map { it.value }
        val seen = HashMap<String, Int>()
        previews.mapIndexed { i, p ->
            val base = "${p.declaringClass}.${p.methodName}"
            val n = seen.merge(base, 1, Int::plus)!! - 1
            Entry(if (n == 0) base else "$base.$n", i, p)
        }.filter { e -> Settings.only?.containsMatchIn(e.id) ?: true }
    }

    private fun scan(scanner: ComposablePreviewScanner<AndroidPreviewInfo>): List<ComposablePreview<AndroidPreviewInfo>> {
        val result = if (Settings.packages.isEmpty()) scanner.scanAllPackages()
        else scanner.scanPackageTrees(*Settings.packages.toTypedArray())
        return result.includePrivatePreviews().getPreviews()
    }

    fun shard(index: Int): List<Array<Any>> =
        entries.filter { it.ordinal % Settings.shards == index }.map { arrayOf<Any>(it) }
}
