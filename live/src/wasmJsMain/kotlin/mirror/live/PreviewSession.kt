package mirror.live

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerButtons
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.platform.PlatformContext
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import kotlinx.browser.window
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.jetbrains.compose.resources.awaitPendingResourceStateLoads
import kotlin.math.ceil
import kotlin.math.roundToInt

/** A preview window with the same layout, resource settling and clock on both capture paths. */
internal class PreviewSession(
    val id: String,
    private val entry: PreviewEntry,
    screen: Screen,
    dark: Boolean,
    val density: Float,
    inspection: Boolean = true,
    clockMs: Int = 1000,
    frozen: Boolean = true,
    invalidate: () -> Unit = {},
    platform: PlatformContext = PlatformContext.Empty(),
    private val resourceTimeoutMillis: Long? = null,
    onHapticFeedback: ((Int) -> Unit)? = null,
    onUnported: ((String) -> Unit)? = null,
) : AutoCloseable {
    private var frame: IntRect? = null
    private var keyboard: PreviewIme? = null
    private val navigation = if (frozen) null else PreviewNavigation()
    private val device = androidx.compose.runtime.mutableStateOf(screen)
    private val viewport = entry.spec.viewport(screen)
    private val config = androidx.compose.runtime.mutableStateOf(entry)
    private val clockOrigin = window.performance.now()
    private val settleFrames = ceil(clockMs / 16.0).toInt()
    private var ticks = 0
    private var contentReady = AppResources.composeValues.isEmpty()
    private var resources: Job? = null
    private var resourceDeadline: Double? = null
    private var resourceLoadTimedOut = false
    val elapsedMillis: Double get() = minOf(ticks, settleFrames) * 16.0
    val time: Double get() = clockOrigin + elapsedMillis
    val images = ImageLoads(drawsWhileLoading = !frozen)
    val scene = PreviewScene(
        IntSize((viewport.widthDp * density).roundToInt(), (viewport.heightDp * density).roundToInt()),
        density, entry.module, entry.spec.androidLocale(), invalidate, platform, frozen, onUnported,
    ) {
        val current = config.value
        val resolver = androidx.compose.runtime.remember(current.spec.fontScale) {
            previewFontFamilyResolver(current.spec.fontScale)
        }
        CompositionLocalProvider(LocalFontFamilyResolver provides resolver, LocalImageLoads provides images,
            LocalNavigationEventDispatcherOwner provides (navigation ?: checkNotNull(LocalNavigationEventDispatcherOwner.current))) {
            PreviewContent(current, device.value, dark, inspection, clearFrame = false, interactive = !frozen,
                hasWindow = { hasAttachedWindow }, onKeyboard = { keyboard = it }, onContentReady = { contentReady = true },
                onHapticFeedback = onHapticFeedback) {
                frame = it.takeIf { it.width > 0 && it.height > 0 }
            }
        }
    }

    // The host may advance several virtual frames before yielding to browser input and painting.
    fun settle(scope: CoroutineScope, steps: Int, budgetMillis: Double): Boolean {
        if (resources?.isCompleted == false) return false
        check(!resourceLoadTimedOut) { "Timed out waiting for preview resources" }
        // Compose may need a recomposition to publish preloaded strings. Keep the clock
        // at zero until the preview itself has composed, so its first frame is at 16 ms.
        if (!contentReady) {
            atTime { scene.advance(time) }
            if (!contentReady) return false
        }
        val until = window.performance.now() + budgetMillis
        repeat(steps) {
            atTime {
                // Like advancePreviewClock on the JVM, lay out subcompositions before the first frame at 16 ms.
                if (ticks == 0) scene.initialLayout()
                else scene.advance(time, elapsedMillis.toLong())
            }
            if (ticks++ > settleFrames) return (images.pending == 0 || images.timedOut) && resourcesReady(scope)
            if (window.performance.now() >= until) return false
        }
        return false
    }

    suspend fun settleForRecording(scope: CoroutineScope) {
        while (!settle(scope, steps = settleFrames + 2, budgetMillis = 12.0)) {
            val load = resources
            if (load?.isCompleted == false) load.join() else kotlinx.coroutines.delay(1)
        }
    }

    private fun resourcesReady(scope: CoroutineScope): Boolean {
        val now = window.performance.now()
        val deadline = resourceDeadline ?: resourceTimeoutMillis?.let { now + it }?.also { resourceDeadline = it }
        if (images.pendingDrawables > 0) {
            check(deadline == null || now < deadline) { "Timed out waiting for preview drawables" }
            return false
        }
        // Web resource jobs include decoding and publishing the Compose state.
        val load = scope.launch(start = CoroutineStart.UNDISPATCHED) {
            if (deadline == null) awaitPendingResourceStateLoads()
            else resourceLoadTimedOut = withTimeoutOrNull((deadline - now).toLong().coerceAtLeast(1)) {
                awaitPendingResourceStateLoads()
            } == null
        }
        resources = load
        return load.isCompleted
    }

    fun configure(scale: Float, locale: String) {
        val next = entry.configured(scale, locale)
        if (next.spec == config.value.spec) return
        config.value = next
        scene.language(next.spec.androidLocale())
    }

    fun resize(screen: Screen) {
        device.value = screen
        val viewport = entry.spec.viewport(screen)
        scene.resize(IntSize((viewport.widthDp * density).roundToInt(), (viewport.heightDp * density).roundToInt()))
    }

    val keyboardVisible get() = (keyboard?.bottom ?: 0) > 0

    fun crop() = scene.crop(frame, keyboardVisible)

    fun press(point: Offset) {
        if (scene.hasAttachedWindow) keyboard?.press(point)
    }

    fun pointerInteraction(point: Offset, type: PointerType, report: (String) -> Unit, dispatch: () -> Unit) {
        var failed = false
        handleUnported({ message ->
            failed = true
            report(message)
        }, Unit, dispatch)
        if (failed) handleUnported(report, Unit) {
            scene.inModule {
                // Compose defers pointer cancellation if a callback interrupts its event passes.
                // A move with no buttons completes that cancellation before the next real gesture.
                scene.scene.cancelPointerInput()
                scene.scene.sendPointerEvent(PointerEventType.Move, point, type = type, buttons = PointerButtons())
            }
        }
    }

    fun key(event: KeyEvent): Boolean = scene.inModule {
        // Escape can also clear text selection. Let the window handle Back
        // first so it doesn't take an extra press to close a sheet.
        if (event.isBackPress && (keyboard?.dismiss() == true || navigation?.back() == true)) true
        else scene.scene.sendKeyEvent(event)
    }

    fun dismissKeyboardForInspection() = keyboard?.dismissForInspection() == true

    override fun close() {
        resources?.cancel()
        scene.close()
        navigation?.navigationEventDispatcher?.dispose()
    }
}

internal inline fun <T> PreviewSession.atTime(crossinline block: () -> T): T {
    var result: Result<T>? = null
    withPreviewTime(time, elapsedMillis) { result = runCatching { block() } }
    return checkNotNull(result).getOrThrow()
}

@PublishedApi
internal fun withPreviewTime(time: Double, elapsedMillis: Double, frame: () -> Unit): Unit = js("""{
    const previous = performance.now;
    const previousElapsed = globalThis.__canvasSessionElapsedMillis;
    performance.now = () => time;
    globalThis.__canvasSessionElapsedMillis = elapsedMillis;
    try { frame(); } finally {
        performance.now = previous;
        globalThis.__canvasSessionElapsedMillis = previousElapsed;
    }
}""")
