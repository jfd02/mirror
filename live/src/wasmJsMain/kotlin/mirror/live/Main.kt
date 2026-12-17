package mirror.live

import android.app.compat.CompatChanges
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.text.font.createFontFamilyResolver
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.ComposeViewport
import mirror.live.generated.Registry
import kotlinx.browser.document
import kotlinx.browser.window
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import org.w3c.dom.HTMLElement
import org.w3c.dom.url.URLSearchParams
import java.util.Locale

/** Device frame shared with the JVM renderer: 411×891 dp at the page's device pixel ratio. */
const val SCREEN_W = 411
const val SCREEN_H = 891

fun main() {
    CompatChanges.targetSdkVersion = Registry.targetSdk
    val params = URLSearchParams(window.location.search.toJsString())
    val id = params.get("id")
    val textCheck = params.get("textcheck") != null
    val androidText = params.get("text") != "skia"
    val theme = params.get("theme")
    val hinting = params.get("hinting")
    val subpixel = params.get("subpixel") == "1"
    // Previews run in inspection mode, as in Studio and the JVM render; 0 makes them behave like the app (real images).
    val inspection = params.get("inspection") != "0"
    val images = params.get("images")
    packagedModels = images == "packaged"
    if (!textCheck && params.get("clock") == null && params.get("check") == null && params.get("record") == null &&
        (images == "direct" || images == "proxy" || (images == null && !inspection))) {
        enableImages(images == "proxy")
    }
    val entry = id?.let { Registry.entries[it] }
    setAndroidDither(androidText && entry != null && !textCheck)
    val capturing = entry != null && !textCheck && params.get("clock") != null
    PreviewRandom.configure(capturing && !androidText)
    val capturePreview = androidText && capturing
    previewModule = entry?.module.orEmpty()
    val root = document.getElementById("root") as HTMLElement
    if (params.get("board") == "1") {
        startBoard(root, params.get("check") == "1", params.get("record") == "1")
        return
    }
    if (entry != null) {
        Locale.setDefault(entry.spec.androidLocale())
        val screen = Screen(
            params.get("w")?.toIntOrNull() ?: entry.spec.screenWidthDp,
            params.get("h")?.toIntOrNull() ?: entry.spec.screenHeightDp,
        )
        liveScreen.value = screen
        sizeRoot(root, entry.spec, screen)
        // The board resizes the phone without reloading: {type: "screen", w, h} in dp.
        window.addEventListener("message", { event ->
            val data = (event as org.w3c.dom.MessageEvent).data
            screenMessage(data, liveScreen.value)?.let {
                liveScreen.value = it
                sizeRoot(root, entry.spec, it)
            }
        })
    } else {
        root.style.width = "100vw"
        root.style.height = "100vh"
    }
    val scope = MainScope()
    scope.launch {
        AppResources.load()
        if (textCheck) AppResources.loadTextFonts()
        if (androidText) SystemFiles.load()
        if (capturePreview) {
            registerPreviewSceneImplementation()
            useAndroidTextRasterization(hinting, subpixel, androidText, entry.spec.fontScale)
            val dark = theme?.let { it == "dark" } ?: entry.spec.night
            val clockMs = params.get("clock")?.toIntOrNull()?.coerceAtLeast(0) ?: 1000
            if (params.get("__canvasVerify") == "1") {
                startVerificationWorker(root, scope, checkNotNull(id), clockMs, params.get("__canvasMarkers") == "1")
                return@launch
            }
            rasterizePreview(root, scope, entry, liveScreen.value, dark, inspection, clockMs, onReady = ::markReady)
            return@launch
        }
        val preview: @Composable (onReady: () -> Unit) -> Unit = { onReady ->
            remember { useAndroidTextRasterization(hinting, subpixel, androidText, entry?.spec?.fontScale ?: 1f) }
            val content: @Composable () -> Unit = {
                when {
                    textCheck -> when (params.get("textcheck")) {
                        "layout" -> mirror.live.check.LayoutCheck()
                        "glyphs" -> mirror.live.check.GlyphCheck()
                        "graphics" -> mirror.live.check.GraphicsCheck()
                        else -> TextCheck(androidText)
                    }
                    entry == null -> Index(missing = id, androidText)
                    else -> Live(
                        entry,
                        dark = theme?.let { it == "dark" } ?: entry.spec.night,
                        inspection = inspection,
                        androidText = androidText,
                        interactive = !capturing,
                        onReady = onReady,
                    )
                }
            }
            if (androidText) {
                val resolver = remember { createFontFamilyResolver() }
                CompositionLocalProvider(LocalFontFamilyResolver provides resolver, content = content)
            } else {
                content()
            }
        }
        ComposeViewport(root) { preview(::markReady) }
        if (entry == null && !textCheck) document.body?.setAttribute("data-ready", "true")
    }
}

/** The phone's screen in dp. It starts as the preview's device and changes when the board resizes it. */
data class Screen(val widthDp: Int, val heightDp: Int)

internal val liveScreen = mutableStateOf(Screen(SCREEN_W, SCREEN_H))

internal fun sizeRoot(root: HTMLElement, spec: PreviewSpec, screen: Screen) {
    val viewport = spec.viewport(screen)
    root.style.width = "${viewport.widthDp}px"
    root.style.height = "${viewport.heightDp}px"
}

private fun screenMessage(data: JsAny?, current: Screen): Screen? = data?.let {
    if (messageType(it) != "screen") return null
    Screen(messageInt(it, "w") ?: current.widthDp, messageInt(it, "h") ?: current.heightDp)
}

private fun messageType(data: JsAny): String? = js("(typeof data === 'object' && data !== null) ? String(data.type) : null")
private fun messageInt(data: JsAny, key: String): Int? = js("(typeof data[key] === 'number') ? Math.round(data[key]) : null")

@Composable
internal fun Live(
    entry: PreviewEntry,
    dark: Boolean,
    inspection: Boolean,
    androidText: Boolean,
    interactive: Boolean,
    onReady: () -> Unit,
) {
    val resolver = LocalFontFamilyResolver.current
    var fontsReady by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        // No system fonts in the browser: Android's default sans-serif (Roboto) becomes the fallback for every glyph.
        if (!androidText) AppResources.fallbackFonts().forEach { resolver.preload(FontFamily(it)) }
        fontsReady = true
    }
    if (!fontsReady) return
    val images = remember { ImageLoads() }
    LaunchedEffect(Unit) {
        // Two frames: the first composes and lays out, the second has drawn it.
        startClock()
        withFrameNanos { }
        while (!clockDone() || images.pendingDrawables > 0) withFrameNanos { }
        withFrameNanos { }
        onReady()
    }
    val scale = LocalDensity.current.density
    CompositionLocalProvider(LocalImageLoads provides images) {
        PreviewContent(entry, liveScreen.value, dark, inspection, clearFrame = true, interactive = interactive) { b ->
            document.body?.setAttribute("data-bounds", listOf(b.left, b.top, b.width, b.height).joinToString(",") { (it / scale).toString() })
        }
    }
}

internal fun markReady() {
    document.body?.setAttribute("data-ready", "true")
}

internal fun setAndroidDither(enabled: Boolean): Unit = js("{ globalThis.__canvasAndroidDither = enabled; }")

@Composable
private fun Index(missing: String?, androidText: Boolean) {
    Column(Modifier.fillMaxSize().background(Color.White).verticalScroll(rememberScrollState()).padding(16.dp)) {
        if (missing != null) BasicText("Not in the live build: $missing", Modifier.padding(bottom = 12.dp))
        BasicText("${Registry.entries.size} live previews", Modifier.padding(bottom = 8.dp))
        for ((id, e) in Registry.entries) {
            BasicText(
                "${e.spec.method} · ${e.spec.name.ifEmpty { "default" }}",
                Modifier.padding(vertical = 3.dp).clickable {
                    window.location.search = if (androidText) "?id=$id&text=android" else "?id=$id"
                },
            )
        }
    }
}

/** The virtual clock in index.html (only with ?clock=ms): animations start now and stop at ms, as on the JVM. */
private fun startClock(): Unit = js("{ if (window.__startClock) window.__startClock(); }")
private fun clockDone(): Boolean = js("!window.__clockDone || window.__clockDone()")
