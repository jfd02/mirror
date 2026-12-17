package mirror.render

import android.content.ComponentName
import android.graphics.Bitmap
import android.graphics.Rect
import android.graphics.drawable.ColorDrawable
import android.os.Handler
import android.os.HandlerThread
import android.view.PixelCopy
import android.view.View
import android.view.Window
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Composer
import androidx.compose.runtime.InternalComposeApi
import androidx.compose.runtime.currentComposer
import androidx.compose.runtime.tooling.CompositionData
import androidx.compose.runtime.tooling.LocalInspectionTables
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.platform.isDebugInspectorInfoEnabled
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.graphics.HardwareRendererCompat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner.Parameters
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.Collections
import java.util.IdentityHashMap
import java.util.TimeZone
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

/** Renders one preview per test: alone in a fresh activity, clock frozen and advanced exactly [FRAME_TIME_MS]. */
@GraphicsMode(GraphicsMode.Mode.NATIVE)
// The module's robolectric.properties selects the preview application.
@Config(sdk = [Config.NEWEST_SDK], shadows = [PreviewComponentFactory::class])
abstract class RenderPreviews(private val entry: Entry) {

    @get:Rule
    val compose: ComposeTestRule = createEmptyComposeRule()

    @Test
    fun render() {
        Renderer(compose).render(entry, checkRepeatability = true)
    }

    companion object {
        const val FRAME_TIME_MS = 1000L
    }
}

internal fun ComposeTestRule.advancePreviewClock(background: PreviewBackgroundWork? = null) {
    // Settle the initial layout so subcomposed effects can start before the clock advances.
    waitForIdle()
    val start = mainClock.currentTime
    while (mainClock.currentTime - start < RenderPreviews.FRAME_TIME_MS) {
        if (background?.used == true) {
            val nextFrame = mainClock.currentTime - start + 16L
            runOnIdle { background.advanceTo(nextFrame) }
        }
        mainClock.advanceTimeByFrame()
        // Android lays out popup anchors and starts subcomposed effects outside the Compose clock.
        waitForIdle()
    }
}

internal fun launchPreviewActivity(): ActivityScenario<ComponentActivity> {
    // Host tests can have an empty manifest, even when the library has Android resources.
    val app = RuntimeEnvironment.getApplication()
    val activity = ComponentActivity::class.java
    Shadows.shadowOf(app.packageManager).addActivityIfNotPresent(ComponentName(app, activity))
    return ActivityScenario.launch(activity)
}

internal interface PreviewHost {
    @Composable fun Render(content: @Composable () -> Unit)
}

private val navigationHost by lazy {
    try {
        Class.forName("mirror.render.ModuleNavigationHost").getDeclaredConstructor().newInstance() as PreviewHost
    } catch (_: ClassNotFoundException) {
        null
    }
}

/**
 * Renders a preview into [Settings.out]: shots (2x), thumbs, micro images and its tree. Batch tests and
 * `mirror serve` share this renderer. [content] defaults to the scanned preview; the service supplies reloaded code.
 */
class Renderer(private val compose: ComposeTestRule) {

    fun render(
        entry: Entry,
        checkRepeatability: Boolean = false,
        content: (@Composable () -> Unit)? = null,
    ): Map<String, Any?> {
        val started = System.nanoTime()
        val spec = Spec(entry.preview.previewInfo)
        val meta = previewMeta(entry, spec)
        val previousTimeZone = if (spec.watch) TimeZone.getDefault() else null
        val previousWallTime = if (spec.watch) System.getProperty("canvas.preview.watchTimeMillis") else null
        if (spec.watch) {
            TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
            System.setProperty("canvas.preview.watchTimeMillis", WATCH_PREVIEW_WALL_TIME_MS.toString())
        }
        val previousInspection = isDebugInspectorInfoEnabled
        try {
            isDebugInspectorInfoEnabled = true
            // Retry just the missing-scope failures. Wrapping working previews can
            // change their constraints and the composition tree seen by Inspect.
            var host: PreviewHost? = null
            fun renderOnce(record: Boolean) = withPreviewRandom {
                PreviewBackgroundWork.capture { background -> capture(entry, spec, content, record, background, host) }
            }
            val result = try {
                renderOnce(true)
            } catch (error: Throwable) {
                if (!rootCause(error).message.orEmpty().contains(Regex("(?i)shared (element|transition) scope"))) throw error
                host = navigationHost ?: throw error
                renderOnce(true) + ("navigationHost" to true)
            }
            val repeat = if (checkRepeatability) {
                try {
                    val repeatHash = renderOnce(false).getValue("hash")
                    mapOf("nondeterministic" to (result.getValue("hash") != repeatHash))
                } catch (e: Exception) {
                    mapOf("repeatError" to rootCause(e).toString().take(600))
                }
            } else emptyMap()
            return writePreviewTree(entry, meta + result + repeat + ("ms" to (System.nanoTime() - started) / 1_000_000))
        } catch (t: Throwable) {
            writePreviewError(entry, t, meta)
            throw t
        } finally {
            isDebugInspectorInfoEnabled = previousInspection
            if (previousTimeZone != null) TimeZone.setDefault(previousTimeZone)
            if (spec.watch) {
                if (previousWallTime == null) System.clearProperty("canvas.preview.watchTimeMillis")
                else System.setProperty("canvas.preview.watchTimeMillis", previousWallTime)
            }
        }
    }

    private fun capture(
        entry: Entry,
        spec: Spec,
        content: (@Composable () -> Unit)?,
        record: Boolean,
        background: PreviewBackgroundWork,
        host: PreviewHost?,
    ): Map<String, Any?> {
        RuntimeEnvironment.setQualifiers(spec.qualifiers)
        RuntimeEnvironment.setFontScale(spec.fontScale)
        val tables: MutableSet<CompositionData> = Collections.newSetFromMap(IdentityHashMap())
        // Some Compose snapshots require this opt-in before creating the host view.
        if (java.lang.Boolean.getBoolean("canvas.mediaQuery")) {
            Class.forName("androidx.compose.ui.ComposeUiFlags").getField("isMediaQueryIntegrationEnabled").setBoolean(null, true)
        }
        launchPreviewActivity().use { scenario ->
            compose.mainClock.autoAdvance = false
            scenario.onActivity { activity ->
                // The tooling activity normally uses a framework theme. App previews may read app style attributes.
                // An app that switches activity themes for dark mode names its night theme separately.
                val night = System.getProperty("canvas.themeNight").orEmpty().takeIf { spec.night && it.isNotEmpty() }
                (night ?: System.getProperty("canvas.theme").orEmpty()).takeIf { it.isNotEmpty() }?.let { theme ->
                    val id = activity.resources.getIdentifier(theme, "style", activity.packageName)
                    // An app's preview theme can exist in only some of its application modules, such as the phone
                    // app's theme in a project that also builds a watch app. The others keep the default theme.
                    if (id != 0) activity.setTheme(id)
                    else if (warnedThemes.add(theme)) System.err.println("Preview theme $theme is missing from the selected variant; using the default theme")
                }
                // A library's test activity can inherit the platform action bar. Keep the full preview area for Compose.
                activity.actionBar?.hide()
                activity.window.setBackgroundDrawable(ColorDrawable(android.graphics.Color.TRANSPARENT))
                val preview = content ?: previewContent(entry)
                activity.setContent {
                    if (host == null) Frame(spec, tables, preview)
                    else Frame(spec, tables) { host.Render(preview) }
                }
            }
            compose.advancePreviewClock(background)

            val rootNodes = compose.onAllNodes(isRoot(), useUnmergedTree = true)
            var roots = rootNodes.fetchSemanticsNodes()
            if (compose.runOnIdle { PreviewWindows.fitDialogs(roots) }) roots = rootNodes.fetchSemanticsNodes()
            val target = compose.onNodeWithTag(Inspector.ROOT_TAG, useUnmergedTree = true)
            val node = target.fetchSemanticsNode()
            val windows = compose.runOnIdle { PreviewWindows.find(node, roots) }
            val image = if (windows != null) compose.runOnIdle { windows.capture() }
            else if (redrawTimeouts >= 2) captureWindow(node, scenario)
            else try {
                target.captureToImage().asAndroidBitmap().copy(Bitmap.Config.ARGB_8888, false)
            } catch (e: ComposeTimeoutException) {
                // Older Compose test artifacts wait for a forced redraw that Robolectric cannot signal.
                // The preview already produced a frame on the frozen clock. Copy that window directly,
                // and after a second timeout skip the wait for the rest of this JVM's previews.
                if (e.stackTrace.none { it.className.endsWith(".WindowCapture_androidKt") && it.methodName == "forceRedraw" }) throw e
                redrawTimeouts++
                captureWindow(node, scenario)
            }

            try {
                val hash = pixelHash(image)
                if (!record) return mapOf("hash" to hash)

                lateinit var resources: android.content.res.Resources
                var packageName = ""
                scenario.onActivity { resources = it.resources; packageName = it.packageName }
                val inspector = Inspector(resources, node.boundsInRoot, Spec.DENSITY)
                val (composables, tokens) = inspector.composables(tables.toList())
                val semantics = windows?.semantics(resources, tokens) ?: inspector.semantics(node, tokens)
                if (Settings.text) TextRecorder(resources, packageName).record(entry, windows?.nodes ?: listOf(node))
                writeImages(entry, image)
                captureTransition(entry)
                return mapOf(
                    "size" to listOf(image.width / Spec.DENSITY, image.height / Spec.DENSITY),
                    "px" to listOf(image.width, image.height),
                    "dialog" to (windows != null),
                    "hash" to hash,
                    "semantics" to semantics,
                    "composables" to composables,
                    "tokens" to tokens,
                ) + if (windows != null) mapOf("windows" to windows.metadata) else emptyMap()
            } finally {
                image.recycle()
            }
        }
    }

    /** Optional diagnostic on a separate output tree. Tap coordinates are in dp. */
    private fun captureTransition(entry: Entry) {
        val request = System.getenv("MIRROR_TAP_FRAMES") ?: System.getenv("CANVAS_TAP_FRAMES") ?: return
        val (x, y, frames) = request.split(',').map(String::toInt)
        val target = compose.onNodeWithTag(Inspector.ROOT_TAG, useUnmergedTree = true)
        val output = File(Settings.out, "transition/" + entry.id)
        target.performTouchInput { click(Offset(x * Spec.DENSITY.toFloat(), y * Spec.DENSITY.toFloat())) }
        val start = compose.mainClock.currentTime
        repeat(frames) {
            compose.mainClock.advanceTimeByFrame()
            compose.waitForIdle()
            val frame = target.captureToImage().asAndroidBitmap()
            val elapsed = compose.mainClock.currentTime - start
            png(frame, File(output, "frame-" + elapsed.toString().padStart(4, '0') + ".png"))
        }
    }

    @OptIn(InternalComposeUiApi::class)
    private fun captureWindow(node: SemanticsNode, scenario: ActivityScenario<ComponentActivity>): Bitmap {
        val view = (node.root as ViewRootForTest).view
        val bounds = node.boundsInRoot
        val region = Rect(bounds.left.roundToInt(), bounds.top.roundToInt(), bounds.right.roundToInt(), bounds.bottom.roundToInt())
        lateinit var window: Window
        scenario.onActivity { activity ->
            val location = IntArray(2)
            view.getLocationInWindow(location)
            region.offset(location[0], location[1])
            val dialog = generateSequence(view) { it.parent as? View }.filterIsInstance<DialogWindowProvider>().firstOrNull()
            window = dialog?.window ?: activity.window
            check(view.rootView === window.decorView) { "Compose root does not belong to the preview window" }
        }

        val bitmap = Bitmap.createBitmap(region.width(), region.height(), Bitmap.Config.ARGB_8888)
        val completed = CountDownLatch(1)
        val drawingEnabled = HardwareRendererCompat.isDrawingEnabled()
        val callbacks = HandlerThread("mirror-pixel-copy").apply { start() }
        try {
            if (!drawingEnabled) HardwareRendererCompat.setDrawingEnabled(true)
            var result = PixelCopy.ERROR_UNKNOWN
            PixelCopy.request(window, region, bitmap, { status ->
                result = status
                completed.countDown()
            }, Handler(callbacks.looper))
            check(completed.await(5, TimeUnit.SECONDS)) { "Timed out waiting for preview PixelCopy" }
            check(result == PixelCopy.SUCCESS) { "Preview PixelCopy failed with status $result" }
            return bitmap
        } finally {
            callbacks.quitSafely()
            if (!drawingEnabled) HardwareRendererCompat.setDrawingEnabled(false)
        }
    }

    private fun pixelHash(b: Bitmap): String {
        val pixels = IntArray(b.width * b.height)
        b.getPixels(pixels, 0, b.width, 0, 0, b.width, b.height)
        val digest = MessageDigest.getInstance("SHA-256")
        digest.update("${b.width}x${b.height}".toByteArray())
        val buf = java.nio.ByteBuffer.allocate(pixels.size * 4)
        buf.asIntBuffer().put(pixels)
        digest.update(buf.array())
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    /** Writes shots (2x), thumbs (1x) and micro (1/8x, raw RGBA). */
    private fun writeImages(entry: Entry, b: Bitmap) {
        val out = Settings.out
        png(b, File(out, "shots/${entry.id}.png"))
        png(scaled(b, 0.5f), File(out, "thumbs/${entry.id}.png"))
        val micro = scaled(b, 1f / 16f)
        val mp = IntArray(micro.width * micro.height)
        micro.getPixels(mp, 0, micro.width, 0, 0, micro.width, micro.height)
        val rgba = ByteArray(mp.size * 4)
        for (i in mp.indices) {
            val c = mp[i]
            rgba[i * 4] = (c shr 16).toByte()
            rgba[i * 4 + 1] = (c shr 8).toByte()
            rgba[i * 4 + 2] = c.toByte()
            rgba[i * 4 + 3] = (c ushr 24).toByte()
        }
        File(out, "micro").mkdirs()
        File(out, "micro/${entry.id}.rgba").writeBytes(rgba)
        File(out, "micro/${entry.id}.size").writeText("${micro.width}x${micro.height}")
    }

    private fun scaled(b: Bitmap, f: Float): Bitmap =
        Bitmap.createScaledBitmap(b, maxOf(1, Math.round(b.width * f)), maxOf(1, Math.round(b.height * f)), true)

    private fun png(b: Bitmap, f: File) {
        f.parentFile?.mkdirs()
        FileOutputStream(f).use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}

// Forced-redraw timeouts seen by this JVM. Older Compose test artifacts time out on every capture.
@Volatile private var redrawTimeouts = 0
private val warnedThemes: MutableSet<String> = java.util.Collections.synchronizedSet(mutableSetOf())

private fun rootCause(t: Throwable) = generateSequence(t) { it.cause?.takeIf { c -> c !== it } }.last()

private fun previewMeta(entry: Entry, spec: Spec): Map<String, Any?> {
    val p = entry.preview
    val info = p.previewInfo
    return linkedMapOf(
        "id" to entry.id,
        "class" to p.declaringClass,
        "method" to p.methodName,
        "previewIndex" to p.previewIndex,
        "name" to info.name,
        "group" to info.group,
        "uiMode" to info.uiMode,
        "night" to spec.night,
        "fontScale" to spec.fontScale,
        "locale" to info.locale,
        "widthDp" to info.widthDp,
        "heightDp" to info.heightDp,
        "device" to info.device,
        "showBackground" to info.showBackground,
        "backgroundColor" to info.backgroundColor,
        "showSystemUi" to info.showSystemUi,
        "qualifiers" to spec.qualifiers,
    )
}

private fun writePreviewTree(entry: Entry, data: Map<String, Any?>): Map<String, Any?> {
    val f = File(Settings.out, "trees/${entry.id}.json")
    f.parentFile?.mkdirs()
    f.writeText(Json.encode(data))
    return data
}

internal fun writePreviewError(
    entry: Entry,
    failure: Throwable,
    meta: Map<String, Any?> = previewMeta(entry, Spec(entry.preview.previewInfo)),
) {
    val root = rootCause(failure)
    writePreviewTree(entry, meta + mapOf(
        "error" to root.toString().take(600),
        "trace" to root.stackTrace.take(16).map { it.toString() },
    ))
    // A failed --keep rerun can still have images or text samples from a previous capture.
    val id = entry.id
    for (path in listOf("shots/$id.png", "thumbs/$id.png", "micro/$id.rgba", "micro/$id.size")) {
        File(Settings.out, path).delete()
    }
    File(Settings.textSamples, "$id.json").delete()
}

// Compose Multiplatform uses this effect to make non-composable resource lookups work in previews.
private val configureComposeResources by lazy {
    try {
        Class.forName("org.jetbrains.compose.resources.AndroidContextProviderKt")
            .getMethod("PreviewContextConfigurationEffect", Composer::class.java, Int::class.javaPrimitiveType)
    } catch (_: ClassNotFoundException) {
        null
    } catch (_: NoSuchMethodException) {
        null
    }
}

/** Mirrors Studio's preview frame: inspection mode on, optional fixed size and background, content wraps otherwise. */
@OptIn(InternalComposeApi::class)
@Composable
internal fun Frame(spec: Spec, tables: MutableSet<CompositionData>, content: @Composable () -> Unit) {
    currentComposer.collectParameterInformation()
    tables.add(currentComposer.compositionData)
    CompositionLocalProvider(LocalInspectionMode provides true, LocalInspectionTables provides tables) {
        configureComposeResources?.invoke(null, currentComposer, 0)
        var m: Modifier = Modifier.testTag(Inspector.ROOT_TAG)
        if (spec.frameWidthDp > 0) m = m.width(spec.frameWidthDp.dp)
        if (spec.frameHeightDp > 0) m = m.height(spec.frameHeightDp.dp)
        if (spec.showBackground) {
            m = m.background(if (spec.backgroundColor != 0L) Color(spec.backgroundColor.toInt()) else Color.White)
        }
        // The hardware window can retain pixels from the previous traversal.
        // Clear it before drawing the preview so translucent edges are composited once.
        Box(Modifier.fillMaxSize().drawBehind { drawRect(Color.Black, blendMode = BlendMode.Clear) }) {
            Box(m) { content() }
        }
    }
}

@RunWith(PreviewTestRunner::class)
class RenderShard0(entry: Entry) : RenderPreviews(entry) {
    companion object {
        @JvmStatic @Parameters(name = "{0}") fun previews() = Catalog.shard(0)
    }
}

@RunWith(PreviewTestRunner::class)
class RenderShard1(entry: Entry) : RenderPreviews(entry) {
    companion object {
        @JvmStatic @Parameters(name = "{0}") fun previews() = Catalog.shard(1)
    }
}

@RunWith(PreviewTestRunner::class)
class RenderShard2(entry: Entry) : RenderPreviews(entry) {
    companion object {
        @JvmStatic @Parameters(name = "{0}") fun previews() = Catalog.shard(2)
    }
}

@RunWith(PreviewTestRunner::class)
class RenderShard3(entry: Entry) : RenderPreviews(entry) {
    companion object {
        @JvmStatic @Parameters(name = "{0}") fun previews() = Catalog.shard(3)
    }
}
